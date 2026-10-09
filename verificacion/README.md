# Verificación de EduTrack

Suites que comprueban, contra la **API real**, el aislamiento entre instituciones, la matriz de
permisos por rol, la forma de las respuestas JSON y los flujos de supervisores y administradores.
Solo usan la librería estándar de Python 3.10+.

> No son tests unitarios: necesitan el backend corriendo y la BD local con los datos del seeder.
> Cada suite modifica datos y **los restaura al terminar**, aunque falle.

| Suite | Qué verifica |
|---|---|
| `aislamiento` | Una institución nunca ve ni modifica datos de otra |
| `permisos` | Qué puede hacer cada rol y sobre qué recursos (incluye fuga de contraseñas) |
| `dtos` | Campos que usa el frontend presentes y ningún dato sensible en las respuestas |
| `supervisor` | Invitación, activación, asignación y desactivación de supervisores |
| `admin` | Panel del administrador de institución, invitaciones, configuración y auditoría |
| `archivos` | Documentos privados en Cloudinary: formato real, acceso por permisos y borrado efectivo. **Usa la cuenta de Cloudinary del `.env`** (sube un PDF mínimo y lo elimina) |
| `cv` | CV del estudiante: formato, quién puede verlo, directorio de talento, consentimiento, aviso de visita y borrado real. **Usa Cloudinary**. Si `estudiante1` tiene un CV real, la prueba usa `estudiante2` (nunca borra un CV subido a mano) |
| `contacto` | Formulario público: validaciones, consentimiento, honeypot y límite de 5 mensajes por hora por IP |
| `seguridad` | Política de contraseña, máximo 5 intentos por código, límites de login/registro/códigos, respuestas neutras, reemplazo de cuentas sin verificar y cierre de sesiones al cambiar la contraseña |
| `comunicacion` | Avisos y chat por práctica: destinatarios, canales, adjuntos, edición, documentos pedidos desde el chat y tiempo real (WebSocket) |
| `ciclo` | Ciclo de la práctica: validación de horas, plan, bitácora semanal, finalización, constancia verificable y su anulación |
| `plataforma` | Panel del dueño del servicio: instituciones, suspensión (corta sesiones) y aislamiento de datos personales |
| `ofertas` | Ofertas de prácticas, postulación, cierre automático de otras postulaciones, calendario y reportes |
| `modulos` | Interruptores `app.modulos.*`: el estado público coincide con lo que responde cada módulo (vale con cualquier configuración) |

Además: [navegador/](navegador/README.md) recorre las 76 pantallas en Chrome real y compara antes/después.

## Cómo ejecutarlas

1. **Arranca el backend en el puerto 8081 con el correo desactivado** (las suites crean invitaciones
   y cambian estados; así no se envían correos reales). Desde `edutrack-backend/`:
   ```bash
   mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081 --spring.mail.host=127.0.0.1 --spring.mail.port=1"
   ```
2. En otra terminal, desde `edutrack-backend/`:
   ```bash
   python verificacion/verificar.py              # todas
   python verificacion/verificar.py permisos     # solo una o varias
   ```

Devuelve código de salida `0` si todo pasa, `1` si alguna comprobación falla y `2` si no se cumplen
las precondiciones (backend caído, BD sin migrar o sin los datos del seeder).

## Configuración

- La conexión a MySQL se lee de `edutrack-backend/.env` (`DB_URL`, `DB_USER`, `DB_PASSWORD`).
- `MYSQL_BIN`: ruta del cliente `mysql` si no está en el PATH, por ejemplo
  `MYSQL_BIN="C:/Program Files/MySQL/MySQL Server 9.4/bin/mysql.exe"`.
- `EDUTRACK_API`: URL base de la API (por defecto `http://localhost:8081/api`).

## Precondiciones

- BD en la migración V4 o superior.
- Datos del seeder intactos: los usuarios de prueba (incluido `admin@edutrack.com`) y las
  solicitudes 1 a 4 en estado PENDIENTE, EN_CURSO, FINALIZADA y RECHAZADA.
  Si los modificaste a mano, reinicia la BD local (ver README del backend).
