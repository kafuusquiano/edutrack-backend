# EduTrack — Backend

API REST para el Sistema de Gestión de Prácticas Preprofesionales.

## Stack
- Java 21 + Spring Boot 4.1
- Spring Security + JWT · WebSocket/STOMP (chat y avisos en tiempo real)
- Spring Data JPA + MySQL (Railway) · Flyway (migraciones)
- Cloudinary (archivos privados) · JavaMail SMTP (correo en segundo plano)
- Gemini (EduBot) · OpenPDF + ZXing (constancias con QR) · Apache POI (Excel)
- Swagger/OpenAPI (solo en desarrollo) · ArchUnit (reglas de arquitectura)

## Arquitectura
Monolito modular: `modules/<dominio>` (23 módulos) + `shared/` + `security/` + `config/`. Ningún módulo usa
repositorios de otro (cada uno publica su API en `modules/<m>/api`), no hay ciclos entre módulos y
`ArquitecturaTest` lo comprueba en cada `mvn package`. Ver
[docs/arquitectura/MAPA-MODULOS.md](docs/arquitectura/MAPA-MODULOS.md) y
[ADR-001](docs/arquitectura/ADR-001-modularizacion-backend.md).

Módulos opcionales (`MODULO_ASISTENTE`, `MODULO_OFERTAS`, `MODULO_CALENDARIO`, `MODULO_MENSAJES`,
`MODULO_AVISOS`, `MODULO_TALENTO`; `true` por defecto): apagados, sus endpoints responden 404 y el frontend los oculta.

## Instalación local
```bash
cp .env.example .env
# edita .env con tus credenciales
mvn clean install -DskipTests
mvn spring-boot:run
```

## Base de datos y migraciones (Flyway)
El esquema lo crea Flyway con los scripts de `src/main/resources/db/migration`;
Hibernate solo valida (`ddl-auto=validate`). Los datos se conservan entre arranques
y `DataSeeder` (perfil `dev`) solo carga datos de prueba si la BD está vacía.

**Cambiar el esquema:** al modificar una entidad, crea una migración nueva
`V<n>__descripcion.sql` (ej. `V2__agregar_telefono_usuario.sql`) con el `ALTER TABLE`.
Nunca edites una migración ya aplicada. Acuerda el número `<n>` con el equipo para evitar duplicados.

**Reiniciar la BD local desde cero:**
```sql
DROP DATABASE edutrack_db;
CREATE DATABASE edutrack_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
Al arrancar, Flyway recrea las tablas y el seeder vuelve a cargar los datos.

> En producción Flyway está desactivado (`spring.flyway.enabled=false`) hasta
> verificar el esquema de Railway contra `V1__esquema_inicial.sql`.

## Instituciones (multi-institución)
Cada usuario y todos sus datos pertenecen a una institución (`institucion_id`). El JWT lleva
el claim `institucionId` y Hibernate (`@TenantId`) filtra automáticamente todas las consultas:
una institución nunca ve datos de otra.

- Por defecto existe **Institución Demo** (código `DEMO`). Quien se registra sin código queda en ella
  (`app.institucion.codigo-por-defecto`, variable `INSTITUCION_POR_DEFECTO`; vacío = código obligatorio).
- **Dar de alta una universidad nueva**: desde el panel de plataforma (rol `PLATAFORMA`), que además invita
  a su primer administrador. Alternativa por SQL:
  ```sql
  INSERT INTO instituciones (nombre, codigo, horas_requeridas, activa, creado_en)
  VALUES ('Universidad Ejemplo', 'UEJEMPLO', 480, b'1', NOW(6));
  ```
  Sus usuarios se registran indicando el código `UEJEMPLO`. Para suspender un cliente: `activa = b'0'`.
- **Primer administrador de la institución**: la persona se registra normalmente con el código y luego
  se le asigna el rol (después, ese administrador invita a coordinadores y otros administradores desde la app):
  ```sql
  UPDATE usuarios SET rol = 'ADMIN_INSTITUCION' WHERE email = 'responsable@uejemplo.edu.pe';
  ```

## Roles
| Rol | Alta | Alcance |
|---|---|---|
| `ESTUDIANTE` | Registro público | Sus solicitudes, horas, documentos y evaluaciones |
| `EMPRESA` | Registro público | Administra su empresa: practicantes, supervisores, evaluaciones |
| `SUPERVISOR_EMPRESA` | Invitación de la empresa | Solo las prácticas que tiene asignadas |
| `COORDINADOR` | Invitación del administrador | Todas las prácticas, convenios y reportes de la institución |
| `ADMIN_INSTITUCION` | Invitación o SQL (el primero) | Lo del coordinador + cuentas y configuración de la institución |
| `PLATAFORMA` | Cuenta del dueño del servicio (`PLATAFORMA_ADMIN_EMAIL`) | Solo administra instituciones; sin acceso a sus datos personales |

Qué puede hacer cada rol se define en un solo lugar: `security/RolPermisos.java`.
Las invitaciones envían un código por correo (48 h, un solo uso); la cuenta se activa en `/activar-cuenta`
del frontend (`FRONTEND_URL`).

## Verificación
- **Suites contra la API real** (14 suites, 531 comprobaciones: aislamiento entre instituciones, permisos,
  seguridad, ciclo de la práctica, comunicación, ofertas, plataforma, módulos...):
  `python verificacion/verificar.py`. Instrucciones en [verificacion/README.md](verificacion/README.md).
- **Recorrido en Chrome real** de las 76 pantallas de los 6 roles con comparación antes/después:
  [verificacion/navegador/README.md](verificacion/navegador/README.md).
- **Reglas de arquitectura**: `mvn package` (falla si se rompe una frontera entre módulos).

## Documentación API
En desarrollo: http://localhost:8080/swagger-ui.html (desactivada en producción).

## Despliegue Railway
Se construye con el `Dockerfile` (Java 21). Variables de entorno:
- Obligatorias: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ORIGINS`, `FRONTEND_URL`,
  `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`,
  `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `GOOGLE_CLIENT_ID`, `GEMINI_API_KEY`
- Opcionales: `GEMINI_MODEL`, `MAIL_FROM`, `CONTACTO_EMAIL`, `PLATAFORMA_ADMIN_EMAIL`, `INSTITUCION_POR_DEFECTO`,
  `JWT_EXPIRATION`, `MODULO_*`, `INCIDENCIAS_ADMIN_EMAIL` (avisos operativos; por defecto
  `PLATAFORMA_ADMIN_EMAIL`), `MAIL_LOGO_URL`, `MAIL_DEBUG` (solo diagnóstico local: muestra credenciales)
