# Informe ejecutivo — Auditoría total de EduTrack

**Fechas:** 8 y 9 de octubre de 2026 · **Alcance:** backend (Spring Boot 4.1, Java 21) y frontend (React 18, Vite 5)
**Estado:** fases 0–6 completadas. Todo en `main` local de ambos repositorios, **sin push ni despliegue**.
Correos **sin modificar** (solo analizados). Rediseño **no iniciado** (solo preparado).

## Resumen

EduTrack pasó de ser una base funcional con acoplamiento alto y sin red de seguridad a un **monolito modular
con fronteras comprobadas automáticamente**, más rápido de cargar y verificado en un navegador real. Durante la
auditoría se encontraron y corrigieron **errores que habrían llegado a producción** (el build de Linux, el
Dockerfile, botones invisibles, una pantalla en blanco al iniciar sesión, datos sin transacción). Ninguna
funcionalidad cambió de comportamiento: lo confirman las 14 suites contra la API (531 comprobaciones) y el
recorrido en Chrome de las 76 pantallas de los 6 roles, comparado con una línea base tomada antes de empezar.

## Cifras

| Indicador | Antes | Después |
|---|---|---|
| Ciclos entre módulos del backend | 12 | **0** |
| Usos de repositorios de otros módulos | ~90 | **0** (20 APIs públicas) |
| Reglas de arquitectura automáticas | 0 | **7** backend (ArchUnit) + fronteras del frontend en cada build |
| Comprobaciones contra la API real | 493 | **531** (14 suites) |
| Pantallas verificadas en navegador real | 0 | **76** (6 roles), con comparación antes/después |
| JavaScript al abrir la app | 1.044 KB | **400 KB** (−62 %) |
| Imágenes de la interfaz | 25,9 MB | **1,7 MB** (−94 %) |
| Archivo más grande del frontend | 620 líneas | 396 |
| Servicio más grande del backend (asistente) | 565 líneas | 255 |
| Commits | — | 13 backend · 5 frontend |

## Lo que se hizo por fase

| Fase | Resultado |
|---|---|
| 0 · Reconocimiento | Mapa de módulos, dependencias y ciclos; 130 llamadas del frontend cruzadas con 135 endpoints; logo y configuración revisados |
| 1 · Backend | Transacciones en 9 servicios; controllers sin repositorios; errores 401/403 con formato uniforme; configuración sin duplicados; Swagger fuera de producción; Dockerfile en Java 21; índices y restricción única (V13) |
| 2 · Frontend | Errores de carga visibles (antes pantallas vacías); botones compartidos con estilo (eran texto plano); logo del menú que fallaba en producción; favicon; landing actualizada con las funciones reales; enlaces con ancla |
| 3 · Modularización | Backend: `shared/`, APIs por módulo, eventos y puertos, ArchUnit, interruptores de módulos. Frontend: features por dominio con `index.js`, capas `app/ shared/ config/`, límite de error por feature, tabla de rutas. ADR-001 y ADR-002 |
| 4 · Deuda técnica | Imágenes WebP, carga diferida, páginas grandes divididas, etiquetas centralizadas, código muerto fuera, `AsistenteService` dividido, tiempo de espera de Gemini, recorrido en Chrome dentro del repositorio, registro de deuda |
| 5 · Logo y correos | Análisis completo (paleta medida, legibilidad, 17 correos con capturas y contraste WCAG); vista previa automática de correos con prueba de escape |
| 6 · Preparación del rediseño | 31 marcas `TODO: REDISEÑO`, notas del design system con tokens derivados del logo, paleta de gráficos separada, mapa final |

## Errores encontrados y corregidos (los que afectaban o iban a afectar a usuarios)

1. **El build de producción en Vercel habría fallado**: un CSS importado con una mayúscula distinta (Windows lo toleraba; Linux no).
2. **El Dockerfile usaba Java 17** con el proyecto en Java 21: el despliegue en Railway fallaba.
3. **Operaciones sin transacción**: finalizar una práctica (estado + constancia + cierre de postulaciones) podía quedar a medias.
4. **Botones sin estilo** en 8 pantallas (se veían como texto plano).
5. **Pantallas vacías sin explicación** cuando fallaba una carga (unas 40).
6. **Pantalla en blanco al comprobar la sesión**: el indicador de carga usaba clases de Tailwind que nunca se generan.
7. **Logo del menú roto en producción** (ruta de desarrollo) y **favicon vacío**.
8. **Swagger público en producción** (describía todos los endpoints).
9. **La llamada a Gemini no tenía tiempo de espera**: un fallo de red retenía el hilo de la petición.
10. Durante la propia auditoría, el recorrido en Chrome detectó un **import perdido al dividir dos páginas** que dejaba toda la app sin cargar: se corrigió antes del commit y se reforzaron las herramientas.

## Decisiones importantes (documentadas en ADR)

- **Monolito modular**, no microservicios ni Spring Modulith: mismo despliegue, fronteras comprobadas por el build.
- **Eventos síncronos** entre módulos: conservan la transacción y los errores de la llamada directa (los asíncronos habrían cambiado el comportamiento).
- El layout del frontend **no** se convirtió en ruta de layout: habría cambiado cómo se comporta el menú.
- `AuthService` y `ConversacionService` **no** se dividieron: son cohesivos y el login con Google no tiene prueba automática.

## Pendiente que requiere tu decisión

| Prioridad | Tema | Acción |
|---|---|---|
| ~~Alta~~ | ~~Correos: "Universidad Tecnológica del Perú" fijo, logo de 1 MB, cabecera invisible en Outlook, correos sin botón~~ | **Resuelto el 9-oct-2026** (ver *Anexo: trabajo posterior al informe*) |
| **Alta** | EduBot no funciona en local: `GEMINI_MODEL=gemini-2.0-flash` en tu `.env` (modelo retirado) | Quitar la línea o poner `gemini-3.8-flash`; revisar la variable en Railway |
| Alta | Claves en el historial de git | Rotarlas antes de publicar el repositorio o compartirlo con clientes |
| Media | Política de privacidad con marcadores `[RAZÓN SOCIAL]`, `[RUC]`, `[CORREO LEGAL]` | Completar y revisar con un abogado |
| Media | Despliegue (checklist en memoria: Flyway con baseline, variables de Railway, CORS) | Solo con tu indicación |
| — | Rediseño | Seguir `edutrack-frontend-/docs/DESIGN-SYSTEM.md` |

## Cómo verificar que todo sigue bien

```bash
# Backend: reglas de arquitectura + vista previa de correos
mvn package
# 14 suites contra la API (backend en 8081, correo desactivado)
python verificacion/verificar.py
# 76 pantallas en Chrome, antes y después de un cambio
cd verificacion/navegador && bash recorrido.sh base.json   # ...cambio...   bash recorrido.sh despues.json
python comparar.py base.json despues.json
# Frontend: fronteras + build
npm run build
```

## Documentos

| Documento | Repositorio |
|---|---|
| ADR-001 y mapa de módulos | `edutrack-backend/docs/arquitectura/` |
| ADR-002 y mapa de features | `edutrack-frontend-/docs/arquitectura/` |
| Registro de deuda técnica | `docs/DEUDA-TECNICA.md` en cada repositorio |
| Análisis del logo y de los correos | `edutrack-backend/docs/marca/ANALISIS-LOGO-Y-CORREOS.md` |
| Notas del design system | `edutrack-frontend-/docs/DESIGN-SYSTEM.md` |
| Recorrido en navegador | `edutrack-backend/verificacion/navegador/README.md` |

---

## Anexo: trabajo posterior al informe (9 de octubre de 2026)

Commits del backend: `716bde9` (correos), `9caa62d` (sistema de incidencias), `38fab66` (correcciones del correo).

### Correos corregidos (sin rediseño visual)
- **Institución real** en el correo de convenios y en EduBot (antes "Universidad Tecnológica del Perú" / "UTP" para todas).
- **Logo de ~8 KB** en lugar de 1 MB por correo (versión de 144 px generada por Cloudinary).
- **Cabecera visible en Outlook**: color sólido de respaldo para el degradado.
- Además: el correo de contacto mostraba "null"; el de convenio vencido usaba el texto de "por vencer"; los avisos de
  convenio no llegaban a la coordinación activa; el motivo de rechazo/cancelación no llegaba; la bienvenida mostraba
  el rol interno a supervisores y administradores; botón a EduTrack en los correos que lo pedían.
- `VistaPreviaCorreosTest` genera los 20 correos y comprueba: sin `null` ni marcadores, sin institución fija, logo
  ligero, respaldo para Outlook y escape del texto de usuarios.

### Sistema de incidencias
Cuando EduTrack detecta un error que afecta a alguien, lo registra con un código (`INC-20261009-AZ8X`), avisa a
quien corresponde y agrupa las repeticiones para no saturar.

| # | Incidencia | Aviso | Agrupación |
|---|---|---|---|
| 1 | Error inesperado en una operación (la transacción se deshace) | Correo al usuario + código en la respuesta | 30 min por usuario y causa |
| 2 | Constancia no emitida al finalizar una práctica | Correo a quien finalizaba (nombra al estudiante) | 30 min |
| 3 | Correo importante no entregado (invitación, eliminación de cuenta, aviso, documento pedido, convenio) | Campana de quien lo originó; **CRÍTICA** al 3.er fallo seguido | 30 min |
| 4 | EduBot no disponible | Correo operativo con 5 o más en 15 min | 15 min |
| 5 | Tarea programada fallida | Correo operativo | 15 min |
| 6 | Archivo no eliminado de Cloudinary | Correo operativo | 15 min |
| 7 | Fallo del sistema en el login con Google (no credenciales) | Correo operativo con 3 o más en 10 min; el usuario ve el mensaje de siempre | 10 min |

- **Registro**: tabla `incidencias` (**migración V14**) con código, tipo, severidad, usuario, institución, operación,
  detalle técnico recortado, ocurrencias, estado del aviso (`ENVIADO`, `FALLIDO`, `SUPRIMIDO`, `BAJO_UMBRAL`,
  `CAMPANA`, `NO_APLICA`); se conserva 6 meses. Además, una línea JSON por incidencia en el log (`INCIDENCIA` /
  `INCIDENCIA CRÍTICA`).
- **No bloquea**: el registro y los correos van en un hilo propio (`incidencias-`); si el correo de la incidencia
  falla, queda en el log y en el registro como `FALLIDO`.
- **Correos**: mismo diseño que los actuales; qué pasó, qué datos se vieron afectados, qué hacer, código con fecha y
  hora de Lima, botón a EduTrack y enlace a soporte con el código en el asunto y en el cuerpo. Los operativos indican
  cuántas veces ocurrió en la ventana.

**Cómo se probó** (incidencias forzadas renombrando tablas, con un servidor SMTP de prueba y la BD restaurada):

| Prueba | Resultado |
|---|---|
| Caso 1 dos veces | 1.ª `ENVIADO`, 2.ª `SUPRIMIDO` agrupada en la primera (2 ocurrencias) |
| Caso 2 | Correo enviado; la práctica sigue `EN_CURSO` (rollback correcto) |
| Caso 3 tres veces | Aviso en la campana; 2.ª y 3.ª agrupadas; la 3.ª `CRITICA` |
| Caso 4 cinco veces | 4 `BAJO_UMBRAL`; la 5.ª envía el correo con "5 veces en los últimos 15 minutos" |
| Migración V14 | Validadas 14 migraciones, V14 aplicada en 69 ms, 0 fallidas; entidad validada por Hibernate |
| Tiempo de respuesta con el SMTP tardando 5 s | Error respondido en 22 ms (normal: 15–19 ms); el correo salió 4,3 s después |
| 14 suites | 531/531 con el sistema activo (18 correos no entregados avisados en la campana, 0 fallos del sistema) |

Los casos 5, 6 y 7 usan el mismo mecanismo pero no se forzaron en vivo.

### Problemas reales encontrados al probar (corregidos)
1. **Correos de cosas que no ocurrieron**: los correos salían antes de confirmar la transacción (p. ej. "tu solicitud
   fue actualizada" aunque la finalización se deshizo). Ahora salen solo si la transacción se confirma; los 17 puntos
   de envío quedan cubiertos desde el ejecutor de correos, sin tocar ninguno.
2. **La contraseña del correo quedaba en el log**: `mail.debug=true` fijo volcaba la conversación SMTP con las
   credenciales. Ahora está apagado salvo `MAIL_DEBUG=true`.
3. **Configuración de correo fija en código**: se ignoraba `application.properties` y la confianza TLS apuntaba siempre
   a `smtp.gmail.com` (cambiar de proveedor habría roto el envío). Ahora sale de la configuración. Se corrigieron dos
   valores de desarrollo que estaban mal y no rompían nada solo porque se ignoraban.
4. **La cuenta de plataforma no podía recibir avisos en la campana** (su sesión no tiene institución) y la incidencia
   se perdía. Ahora se guarda en su institución interna y, si el aviso falla, la incidencia queda como `FALLIDO`.
5. **El código de incidencia incluía la zona horaria** (`INC-20261009-0500-…`); ahora `INC-20261009-AZ8X`.

### Variables nuevas del `.env` (todas opcionales)

| Variable | Para qué | Si no se define |
|---|---|---|
| `INCIDENCIAS_ADMIN_EMAIL` | Destinatario de los avisos operativos (casos 4–7) | Se usa `PLATAFORMA_ADMIN_EMAIL` |
| `MAIL_LOGO_URL` | Logo de la cabecera de los correos | Versión de 144 px en el Cloudinary actual |
| `MAIL_DEBUG` | Traza SMTP completa (incluye credenciales) para diagnosticar en local | `false` |

