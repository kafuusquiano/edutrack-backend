# Scripts de mantenimiento de EduTrack

Scripts Bash para respaldar, restaurar y vigilar producción. Corren en GitHub Actions (Ubuntu) y en Windows con
Git Bash. En Windows, agrega antes el cliente de MySQL al PATH:

```bash
export PATH="/c/Program Files/MySQL/MySQL Server 9.4/bin:$PATH"
```

Todos escriben líneas con el formato `fecha [NIVEL] tarea: mensaje` (niveles INFO, WARN y ERROR) y salen con un
código distinto de 0 si algo falla, para que el cron lo marque como fallido.

| Script | Qué hace | Lo ejecuta |
|---|---|---|
| `backup_bd.sh` | `mysqldump` consistente (`--single-transaction`), gzip, cifrado GPG AES-256 opcional, suma SHA-256 y comprobación de que el volcado terminó | `respaldo-bd.yml`, todos los días a las 03:00 (Lima) |
| `restaurar_bd.sh` | Comprueba la suma SHA-256, descifra, restaura e informa tablas, versión de Flyway y usuarios. Exige `CONFIRMAR=si` | `respaldo-bd.yml` (prueba en un MySQL desechable), o a mano |
| `verificar_salud.sh` | `/actuator/health`, `/actuator/info` y la web, con tiempo de respuesta. WARN si supera `UMBRAL_MS` y ERROR si está caído | `salud-produccion.yml`, cada hora |
| `limpiar_respaldos.sh` | Conserva los `CONSERVAR` respaldos locales más recientes (7 por defecto) | A mano o desde el Programador de tareas de Windows |

## Tareas programadas (cron)

| Tarea | Dónde | Horario (Lima) |
|---|---|---|
| Respaldo de la BD + prueba de restauración | GitHub Actions `respaldo-bd.yml` | Diario 03:00 |
| Chequeo de salud de producción | GitHub Actions `salud-produccion.yml` | Cada hora (minuto 17) |
| Monitoreo externo | UptimeRobot (API y web) | Cada 5 min |
| Borrar cuentas pendientes antiguas | Backend `CuentasPendientes` | Diario 03:30 (*) |
| Retención de mensajes y archivos | Backend `TareasComunicacion` | Diario 04:15 (*) |
| Borrar incidencias de más de 6 meses | Backend `RegistroIncidencias` | Diario 04:45 (*) |
| Recordatorios del calendario y de convenios por vencer | Backend `RecordatoriosDiarios`, `ConvenioVencimientoScheduler` | Diario 08:00 (*) |
| Recordatorios de evaluación | Backend `RecordatoriosEvaluacion` | Diario 10:00 (*) |
| Recordatorio de revisión de seguimiento | Backend `RecordatoriosSeguimiento` | Lunes 09:00 (*) |
| Resumen de mensajes sin leer | Backend `TareasComunicacion` | Cada 10 min |
| Limpieza del limitador de intentos | Backend `LimitadorIntentos` | Cada 10 min |

(*) Las tareas `@Scheduled` usan la zona horaria del servidor. Render trabaja en UTC, así que en producción corren
5 horas antes de la hora de Lima indicada (por ejemplo, 08:00 UTC son las 03:00 en Lima).

Si una tarea del backend falla, `SchedulingConfig` la registra como incidencia `TAREA_PROGRAMADA_FALLIDA`: queda en
el log con nivel ERROR y se avisa por correo al administrador. Si falla un workflow, GitHub avisa por correo al
dueño del repositorio.

## Configuración única

**Secretos del repositorio** (GitHub → Settings → Secrets and variables → Actions):

| Secreto | Valor |
|---|---|
| `AIVEN_DB_HOST`, `AIVEN_DB_PORT` | Host y puerto del servicio MySQL en Aiven |
| `AIVEN_DB_NAME` | `edutrack` |
| `AIVEN_DB_USER`, `AIVEN_DB_PASSWORD` | Usuario de Aiven (`avnadmin`) y su contraseña |
| `BACKUP_PASSPHRASE` | Frase para cifrar los respaldos. Guárdala fuera de GitHub: sin ella no se pueden restaurar |

**Variables de entorno en Render**, para leer las métricas:

| Variable | Uso |
|---|---|
| `MONITOREO_USUARIO`, `MONITOREO_PASSWORD` | HTTP Basic para `/actuator/metrics` y `/actuator/prometheus`. Si no se definen, esos endpoints quedan cerrados |

## Procedimientos

### Respaldo manual (antes de una migración o de un cambio riesgoso)
1. En GitHub, abre Actions → `respaldo-bd` → **Run workflow**.
2. Espera a que terminen los dos jobs en verde. El resumen muestra tablas, versión del esquema y usuarios.
3. Descarga el artefacto `respaldo-N` si lo quieres guardar fuera de GitHub.

### Restaurar producción desde un respaldo
1. Descarga el artefacto `respaldo-N` del día elegido y descomprímelo en `respaldos/`.
2. Suspende el backend en Render para que nadie escriba mientras se restaura.
3. Ejecuta:
   ```bash
   CONFIRMAR=si DB_SSL=REQUIRED DB_HOST=<host Aiven> DB_PORT=<puerto> DB_NAME=edutrack \
   DB_USER=avnadmin DB_PASSWORD=<clave> BACKUP_PASSPHRASE=<frase> \
     ./scripts/restaurar_bd.sh respaldos/edutrack_edutrack_AAAAMMDD_HHMMSS.sql.gz.gpg
   ```
4. Comprueba que la versión del esquema que informa el script coincida con la última migración de `db/migration`.
5. Reanuda el backend en Render y corre `./scripts/verificar_salud.sh`.

### Chequeo de salud manual
```bash
./scripts/verificar_salud.sh                    # producción
API_URL=http://localhost:8080 WEB_URL=http://localhost:5173 ./scripts/verificar_salud.sh
```

### Leer las métricas
```bash
curl -u "$MONITOREO_USUARIO:$MONITOREO_PASSWORD" https://edutrack-backend-4iqu.onrender.com/actuator/metrics/http.server.requests
curl -u "$MONITOREO_USUARIO:$MONITOREO_PASSWORD" https://edutrack-backend-4iqu.onrender.com/actuator/prometheus
```

Métricas clave: `http.server.requests` (latencia p95 y errores 5xx), `edutrack.gemini.llamadas` (tiempo y
resultado de EduBot), `hikaricp.connections.active` (conexiones a la BD), `jvm.memory.used` (memoria; el límite en
Render es de 512 MB) y `tasks.scheduled.execution` (tareas programadas).
