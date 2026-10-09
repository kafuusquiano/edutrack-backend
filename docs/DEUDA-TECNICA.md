# Deuda técnica — backend

Prioridad = (Impacto + Riesgo) × (6 − Esfuerzo), cada factor de 1 a 5. Revisado en la auditoría de octubre 2026.

## Resuelta (fases 1–4 de la auditoría)

| Deuda | Tipo | Resolución |
|---|---|---|
| 12 ciclos entre módulos, ~90 usos de repositorios ajenos | Arquitectura | APIs por módulo, puertos y eventos; `ArquitecturaTest` (ADR-001) |
| Operaciones de varias escrituras sin transacción | Código | `@Transactional` en 9 servicios |
| Dockerfile en Java 17 con el proyecto en Java 21 | Infraestructura | Imágenes Java 21 |
| Configuración duplicada entre perfiles; SQL y DEBUG en dev | Infraestructura | Común en `application.properties`; dev bajo demanda |
| Swagger público en producción | Seguridad | Desactivado en `prod` |
| `AsistenteService` de 565 líneas con 4 responsabilidades | Código | `HerramientasAsistente`, `EjecutorHerramientas`, `ClienteGemini` |
| `DateUtils`, `ControlAcceso.esRol`, 5 tests vacíos | Código | Eliminados |
| README con versiones antiguas | Documentación | Actualizado |
| Llamada a Gemini sin tiempo de espera (un fallo de red retenía el hilo) | Código | 10 s para conectar y 60 s por respuesta |
| Recorrido en navegador fuera del repositorio | Pruebas | `verificacion/navegador` |

## Pendiente

| # | Deuda | Tipo | I | R | E | Prioridad | Por qué / plan |
|---|---|---|---|---|---|---|---|
| 1 | `GEMINI_MODEL=gemini-2.0-flash` en el `.env` local: Google retiró el modelo (EduBot responde "no disponible") | Configuración | 4 | 3 | 1 | **35** | Quitar la línea (usa el valor por defecto `gemini-3.6-flash`) o poner `gemini-3.8-flash`. Revisar la variable en Railway al desplegar |
| 2 | Sin pruebas JUnit de servicios (la cobertura real son las 14 suites contra la API y el recorrido en Chrome) | Pruebas | 3 | 3 | 3 | 18 | Convertir las suites de mayor valor (`ciclo`, `seguridad`) en tests de integración con Testcontainers cuando haya CI |
| 3 | Límites de intentos en memoria (por instancia) | Infraestructura | 2 | 3 | 3 | 15 | Pasar a Redis o BD si se despliegan varias instancias |
| 4 | `EmailService` (522 líneas, plantillas HTML en Java) | Código | 2 | 1 | 3 | 9 | Se aborda con el rediseño de correos (fase 5: solo análisis por ahora) |
| 5 | Las APIs de módulo usan nombres de repositorio (`findByEmpresaIdAndRol`) | Código | 2 | 1 | 3 | 9 | Renombrar a lenguaje de dominio módulo por módulo, cuando se toque cada uno |
| 6 | `AuthService` (543 líneas) y `ConversacionService` (488) grandes | Código | 2 | 2 | 4 | 8 | Son cohesivos (todo autenticación / todo chat) y comparten ayudantes privados; dividirlos exige exponerlos. El login con Google no tiene prueba automática: no se tocan sin ella |
| 7 | `DataSeeder` usa repositorios de todos los módulos | Arquitectura | 1 | 1 | 2 | 8 | Excepción documentada (solo perfil `dev`) |
| 8 | Tareas programadas de un módulo apagado siguen corriendo | Código | 1 | 1 | 2 | 8 | Condicionarlas a `app.modulos.*` si se apaga algún módulo en producción |

## Convenciones de nombres

El código mezcla español (dominio) e inglés (heredado). Para no generar cambios masivos sin valor, la regla
desde ahora es:

- **Dominio en español**: clases, métodos y campos nuevos (`SolicitudService.cambiarEstado`, `horasAprobadas`).
- **Términos técnicos de Spring/Java en inglés** cuando son convención (`Controller`, `Service`, `Repository`,
  `DTO`, `findBy...` en repositorios).
- Lo existente en inglés se renombra solo al modificarlo por otra razón.
