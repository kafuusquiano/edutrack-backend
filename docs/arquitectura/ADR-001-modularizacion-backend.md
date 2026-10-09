# ADR-001: Modularización del backend por dominios

**Estado:** Aceptado
**Fecha:** 2026-10-08
**Decide:** dueño del producto (auditoría total, fase 3)

## Contexto

El backend ya estaba organizado por carpetas de dominio (`modules/<dominio>/{controller,service,repository,dto,entity}`),
pero las fronteras no se respetaban:

- **12 ciclos directos** entre módulos (`solicitud` participaba en 7).
- **~90 usos de repositorios de otros módulos** (`privacidad` usaba 16, `calendario` 11): cambiar una tabla rompía
  módulos que no eran su dueño.
- La capa común (`common/`) importaba módulos de negocio (`usuario`, `comunicacion`).
- Dos controllers accedían directamente a repositorios.

Restricciones: no cambiar el comportamiento externo (las 13 suites de verificación debían seguir pasando), no
reescribir la lógica de negocio y seguir siendo un único despliegue (monolito modular, no microservicios).

## Decisión

Un **monolito modular** con fronteras explícitas y verificadas en el build:

1. **`shared/`** (antes `common/`): infraestructura sin conocimiento del negocio (respuestas, excepciones,
   multi-institución, correo, archivos, tiempo real genérico). No importa módulos ni `security`.
2. **API pública por agregado** (`modules/<m>/api/<Agregado>Api`): exactamente los métodos que usan los demás
   módulos. Delegan 1:1 en el repositorio y se unen a la transacción de quien llama. Nadie usa el repositorio
   de otro módulo.
3. **Sin ciclos** entre módulos (ignorando entidades y DTO, que forman el modelo JPA publicado):
   - **Eventos de dominio síncronos** (`modules/<m>/evento/`, records) para acciones hacia "arriba":
     `PracticaFinalizada` → constancia emite la constancia; `EvaluacionEmpresaRegistrada` → constancia actualiza la nota.
     Son `@EventListener` síncronos: corren en la misma transacción, así que si fallan se deshace todo, igual
     que con la llamada directa anterior.
   - **Puertos** (`modules/<m>/spi/`, interfaces) para consultas hacia "arriba": los declara el módulo que
     necesita el dato y los implementa el que lo tiene (`ConsultaHorasAprobadas`, `ConsultaEvaluaciones`,
     `ConsultaCurriculum`, `UsoDeConvenios`).
4. **Pruebas de arquitectura** (`src/test/.../arquitectura/ArquitecturaTest`, ArchUnit) que fallan el build si
   se rompe cualquiera de estas reglas.
5. **Módulos opcionales con interruptor** (`app.modulos.*`): asistente, ofertas, calendario, mensajes, avisos y
   talento. Apagados responden 404 y el frontend los oculta (`GET /api/public/modulos`).

## Opciones consideradas

### A. Monolito modular con APIs, puertos y eventos síncronos (elegida)
| Dimensión | Evaluación |
|-----------|------------|
| Complejidad | Media: +20 clases API, 4 puertos, 2 eventos |
| Riesgo | Bajo: delegación 1:1 y eventos síncronos conservan transacciones y errores |
| Escalabilidad | Permite extraer un módulo a servicio más adelante (su API ya está definida) |
| Familiaridad | Spring estándar (`@Component`, `ApplicationEventPublisher`) |

**A favor:** cambio mecánico y verificable; fronteras comprobadas por el compilador y ArchUnit.
**En contra:** las APIs exponen nombres de métodos de repositorio (no un lenguaje de dominio todavía).

### B. Spring Modulith
**A favor:** verificación y documentación de módulos incluidas.
**En contra:** exige reorganizar paquetes a su convención y añadir una dependencia nueva sobre Spring Boot 4;
más movimiento de código para el mismo resultado.

### C. Eventos asíncronos (`@TransactionalEventListener` + `@Async`)
**A favor:** desacople total.
**En contra:** cambia el comportamiento: si emitir la constancia fallara, la práctica quedaría finalizada sin
constancia. Descartado por la regla "la lógica de negocio es intocable".

## Análisis de compromisos

Se priorizó **no cambiar el comportamiento** sobre la pureza del diseño: por eso los eventos son síncronos y las
APIs delegan 1:1. El modelo JPA (entidades que se referencian entre módulos: `Solicitud` → `Usuario`, `Empresa`,
`Convenio`, `OfertaPractica`) se acepta como modelo publicado compartido; separarlo exigiría duplicar entidades o
usar solo identificadores, un cambio de alto riesgo sin beneficio inmediato.

## Consecuencias

- **Más fácil:** cambiar la persistencia de un módulo (solo su API se adapta); saber qué usa cada módulo de otro
  (está en su API); detectar dependencias nuevas indebidas (el build falla).
- **Más difícil:** usar desde otro módulo un dato que la API no ofrece: hay que añadirlo a la API del dueño.
- **Revisar más adelante:** renombrar los métodos de las APIs a lenguaje de dominio; `DataSeeder` (solo `dev`)
  sigue usando repositorios de todos los módulos; las tareas programadas de un módulo apagado siguen corriendo.

## Acciones

1. [x] `common` → `shared`; tiempo real genérico a `shared/realtime`; `InvitacionService` a `usuario`.
2. [x] 20 APIs públicas; 89 archivos dejan de usar repositorios ajenos.
3. [x] 0 ciclos (eventos + puertos).
4. [x] `ArquitecturaTest` (7 reglas) en `mvn package`.
5. [x] Interruptores de módulos + `suite_modulos`.
6. [ ] (Futuro) APIs con nombres de dominio; evaluar Spring Modulith si el equipo crece.
