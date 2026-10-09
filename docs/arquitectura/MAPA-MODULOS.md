# Mapa de módulos del backend

Monolito modular (ver [ADR-001](ADR-001-modularizacion-backend.md)). Las dependencias solo van hacia niveles
inferiores; `ArquitecturaTest` lo comprueba en cada `mvn package`.

## Capas transversales

| Paquete | Contenido | Puede usar |
|---|---|---|
| `shared/` | `ApiResponse`, `RespuestaHttp`, excepciones y `GlobalExceptionHandler`, multi-institución (`TenantContext`, `TenantEntity`), `EmailService`, `AlmacenamientoArchivos`, tiempo real genérico (`EventosTiempoReal`) | `config` |
| `security/` | JWT, permisos por rol (`RolPermisos`), `ControlAcceso`, `FiltroPlataforma`, límites de intentos, autenticación del WebSocket | `shared`, API pública de `usuario` e `institucion` |
| `config/` | Seguridad HTTP, CORS, WebSocket, correo, Cloudinary, async, Swagger, **interruptores de módulos** (`config/modulos`) | todo |
| `DataSeeder` | Datos de prueba (solo perfil `dev`) | todo (excepción documentada) |

## Módulos por nivel

| Nivel | Módulos | Rol |
|---|---|---|
| 0 | `usuario`, `institucion`, `auditoria`, `contacto` | Cuentas e invitaciones, instituciones y horas requeridas, registro de auditoría, formulario público |
| 1 | `empresa`, `notificacion`, `admin`, `plataforma` | Empresas y supervisores, campana y avisos por correo, panel del administrador, panel del dueño |
| 2 | `convenio` | Convenios empresa-institución y vencimientos |
| 3 | `solicitud` | **Núcleo**: la práctica y su ciclo de estados |
| 4 | `horas`, `evaluacion`, `documento`, `curriculum`, `oferta`, `auth` | Lo que cuelga de una práctica + acceso |
| 5 | `seguimiento`, `constancia`, `comunicacion`, `asistente` | Plan y bitácora, constancia verificable, chat y avisos, EduBot |
| 6 | `reporte`, `calendario`, `privacidad` | Agregadores: leen de muchos módulos |

## Superficie pública de cada módulo

Otros módulos pueden usar de `modules/<m>/`:

- `api/` — consultas y escrituras sobre sus datos (`<Agregado>Api`)
- `service/` — operaciones de negocio
- `evento/` — eventos que publica (records)
- `spi/` — puertos que necesita (interfaces que implementa otro módulo)
- `entity/`, `dto/` — modelo publicado

Nunca `repository/` ni `controller/` de otro módulo.

## Comunicación hacia arriba (sin ciclos)

| Necesidad | Mecanismo | Declara | Implementa / escucha |
|---|---|---|---|
| Al finalizar la práctica, emitir la constancia | evento `PracticaFinalizada` | solicitud | constancia |
| Al evaluar la empresa, actualizar la nota de la constancia | evento `EvaluacionEmpresaRegistrada` | evaluacion | constancia |
| Horas aprobadas de una práctica | puerto `ConsultaHorasAprobadas` | solicitud | horas (`RegistroHorasApi`) |
| Evaluación de una práctica | puerto `ConsultaEvaluaciones` | solicitud | evaluacion (`EvaluacionApi`) |
| ¿El estudiante tiene CV? | puerto `ConsultaCurriculum` | solicitud | curriculum (`CurriculumApi`) |
| ¿El convenio tiene prácticas? | puerto `UsoDeConvenios` | convenio | solicitud (`SolicitudApi`) |

Los eventos son **síncronos** (`@EventListener`): corren en la transacción de quien publica.

## Módulos opcionales

`app.modulos.<nombre>=true|false` (variables `MODULO_*`, activos por defecto):
`asistente`, `ofertas`, `calendario`, `mensajes`, `avisos`, `talento`. Apagado: sus endpoints responden 404 con
"Este módulo no está disponible en esta instalación" y el frontend los quita del menú y de las rutas.

## Verificación

- `mvn package` → `ArquitecturaTest` (ciclos, repositorios ajenos, shared independiente, controllers sin
  repositorios, servicios sin controllers, puertos = interfaces, eventos = records).
- `verificacion/verificar.py` → 14 suites, 531 comprobaciones contra la API real.
