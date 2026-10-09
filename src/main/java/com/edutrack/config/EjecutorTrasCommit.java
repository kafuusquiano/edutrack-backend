package com.edutrack.config;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;

/**
 * Ejecutor de correos que respeta la transacción de quien los pide: si hay una transacción en curso, el correo se
 * encola solo cuando se confirma (commit) y se descarta si se deshace (rollback). Sin transacción, se encola al
 * momento, como antes.
 *
 * Evita correos de cosas que no ocurrieron: p. ej. "tu práctica finalizó" cuando la finalización falló al emitir
 * la constancia, o una invitación con código para una cuenta que no llegó a crearse.
 */
class EjecutorTrasCommit implements AsyncTaskExecutor, DisposableBean {

    private final AsyncTaskExecutor destino;

    EjecutorTrasCommit(AsyncTaskExecutor destino) {
        this.destino = destino;
    }

    @Override
    public void execute(Runnable tarea) {
        cuandoConfirme(new FutureTask<>(tarea, null));
    }

    @Override
    public Future<?> submit(Runnable tarea) {
        return cuandoConfirme(new FutureTask<>(tarea, null));
    }

    @Override
    public <T> Future<T> submit(Callable<T> tarea) {
        return cuandoConfirme(new FutureTask<>(tarea));
    }

    /** Al cerrar la aplicación se cierra también el pool interno (antes lo cerraba Spring como bean) */
    @Override
    public void destroy() {
        if (destino instanceof ThreadPoolTaskExecutor pool) pool.shutdown();
    }

    private <T> FutureTask<T> cuandoConfirme(FutureTask<T> tarea) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    destino.execute(tarea);
                }

                @Override
                public void afterCompletion(int estado) {
                    if (estado != STATUS_COMMITTED) tarea.cancel(false);
                }
            });
        } else {
            destino.execute(tarea);
        }
        return tarea;
    }
}
