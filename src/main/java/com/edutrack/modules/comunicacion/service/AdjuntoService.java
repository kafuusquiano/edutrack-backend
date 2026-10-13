package com.edutrack.modules.comunicacion.service;
// Archivos adjuntos de avisos y mensajes: privados en Cloudinary y servidos por el backend
import com.edutrack.shared.exception.BadRequestException;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.shared.exception.UnauthorizedException;
import com.edutrack.shared.response.ArchivoDescargable;
import com.edutrack.shared.service.AlmacenamientoArchivos;
import com.edutrack.shared.service.AlmacenamientoArchivos.TipoArchivo;
import com.edutrack.modules.comunicacion.entity.Adjunto;
import com.edutrack.modules.comunicacion.entity.Aviso;
import com.edutrack.modules.comunicacion.entity.Mensaje;
import com.edutrack.modules.comunicacion.repository.AdjuntoRepository;
import com.edutrack.modules.comunicacion.repository.AvisoDestinatarioRepository;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdjuntoService {

    public static final int  MAX_ADJUNTOS = 5;
    private static final long MAX_BYTES   = 10 * 1024 * 1024;
    private static final long MAX_BYTES_VIDEO = 50 * 1024 * 1024;
    private static final Set<TipoArchivo> FORMATOS = Set.of(
            TipoArchivo.PDF, TipoArchivo.JPG, TipoArchivo.PNG, TipoArchivo.WEBP, TipoArchivo.DOCX, TipoArchivo.XLSX);
    // Los avisos aceptan además video (MP4, MOV, WebM); el chat no
    private static final Set<TipoArchivo> FORMATOS_AVISO = Set.of(
            TipoArchivo.PDF, TipoArchivo.JPG, TipoArchivo.PNG, TipoArchivo.WEBP, TipoArchivo.DOCX, TipoArchivo.XLSX,
            TipoArchivo.MP4, TipoArchivo.MOV, TipoArchivo.WEBM);

    private final AdjuntoRepository           adjuntoRepository;
    private final AvisoDestinatarioRepository destinatarioRepository;
    private final AlmacenamientoArchivos      almacenamiento;
    private final ReglasConversacion          reglas;
    private final ControlAcceso               controlAcceso;

    /** Quita los vacíos y valida la cantidad antes de subir nada. */
    public static List<MultipartFile> normalizar(List<MultipartFile> archivos) {
        if (archivos == null) return List.of();
        List<MultipartFile> validos = archivos.stream().filter(a -> a != null && !a.isEmpty()).toList();
        if (validos.size() > MAX_ADJUNTOS) {
            throw new BadRequestException("Puedes adjuntar como máximo " + MAX_ADJUNTOS + " archivos");
        }
        return validos;
    }

    public List<Adjunto> guardarDeAviso(List<MultipartFile> archivos, Aviso aviso, Usuario autor) {
        return guardar(archivos, autor, "avisos/aviso_" + aviso.getId(), aviso, null, FORMATOS_AVISO);
    }

    public List<Adjunto> guardarDeMensaje(List<MultipartFile> archivos, Mensaje mensaje, Usuario autor) {
        return guardar(archivos, autor, "mensajes/msg_" + mensaje.getId(), null, mensaje, FORMATOS);
    }

    /**
     * Sube todos o ninguno: si un archivo falla, o la transacción se deshace después,
     * se borran de Cloudinary los que ya se habían subido (no quedan archivos huérfanos).
     */
    private List<Adjunto> guardar(List<MultipartFile> archivos, Usuario autor, String prefijo, Aviso aviso, Mensaje mensaje,
                                  Set<TipoArchivo> formatos) {
        List<Adjunto> subidos = new ArrayList<>();
        alDeshacer(() -> subidos.forEach(this::borrarDeCloudinary));
        long marca = System.currentTimeMillis();
        try {
            for (int i = 0; i < archivos.size(); i++) {
                MultipartFile archivo = archivos.get(i);
                // Carpeta por institución: los archivos de cada cliente quedan separados
                String publicId = "edutrack/inst-" + autor.getInstitucionId() + "/" + prefijo + "_" + marca + "_" + i;
                var guardado = almacenamiento.subirPrivado(archivo, publicId, formatos, MAX_BYTES, MAX_BYTES_VIDEO);
                subidos.add(Adjunto.builder()
                        .aviso(aviso)
                        .mensaje(mensaje)
                        .subidoPor(autor)
                        .nombre(nombreSeguro(archivo.getOriginalFilename(), guardado.formato()))
                        .publicId(guardado.publicId())
                        .formato(guardado.formato())
                        .tamanoBytes(archivo.getSize())
                        .build());
            }
        } catch (RuntimeException e) {
            subidos.forEach(this::borrarDeCloudinary);
            subidos.clear();
            throw e;
        }
        return adjuntoRepository.saveAll(subidos);
    }

    /** Contenido del adjunto, solo para el autor y los destinatarios del aviso o los participantes del chat. */
    public ArchivoDescargable descargar(Long id) {
        Adjunto a = adjuntoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Archivo no encontrado"));
        Usuario yo = controlAcceso.actual();
        if (a.getAviso() != null) {
            boolean autor = a.getAviso().getAutor().getId().equals(yo.getId());
            if (!autor && !destinatarioRepository.existsByAvisoIdAndUsuarioId(a.getAviso().getId(), yo.getId())) {
                throw new UnauthorizedException("No tienes acceso a este archivo");
            }
        } else if (a.getMensaje() != null) {
            if (a.getMensaje().getEliminadoEn() != null) throw new ResourceNotFoundException("Archivo no encontrado");
            var conv = a.getMensaje().getConversacion();
            reglas.verificarAcceso(yo, conv.getSolicitud(), conv.getCanal());
        } else {
            throw new ResourceNotFoundException("Archivo no encontrado");
        }
        var contenido = almacenamiento.descargarPrivado(a.getPublicId(), a.getFormato());
        return new ArchivoDescargable(a.getNombre(), contenido.bytes(), contenido.mime());
    }

    /** Borra las filas y, cuando la transacción se confirma, los archivos de Cloudinary. */
    public void eliminar(List<Adjunto> adjuntos) {
        if (adjuntos.isEmpty()) return;
        List<Adjunto> copia = List.copyOf(adjuntos);
        adjuntoRepository.deleteAll(copia);
        alConfirmar(() -> copia.forEach(this::borrarDeCloudinary));
    }

    private void borrarDeCloudinary(Adjunto a) {
        almacenamiento.eliminarPrivado(a.getPublicId(), a.getFormato());
    }

    // Sin ruta, sin caracteres de control y con la extensión real (no la que dice el nombre)
    private static String nombreSeguro(String original, String formato) {
        String nombre = original == null ? "" : original.replaceAll("^.*[\\\\/]", "").replaceAll("\\p{Cntrl}", "").trim();
        String base = nombre.contains(".") ? nombre.substring(0, nombre.lastIndexOf('.')) : nombre;
        if (base.isBlank()) base = "archivo";
        if (base.length() > 200) base = base.substring(0, 200);
        return base + "." + formato;
    }

    private static void alConfirmar(Runnable accion) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { accion.run(); }
            });
        } else {
            accion.run();
        }
    }

    private static void alDeshacer(Runnable accion) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int estado) {
                    if (estado == STATUS_ROLLED_BACK) accion.run();
                }
            });
        }
    }
}
