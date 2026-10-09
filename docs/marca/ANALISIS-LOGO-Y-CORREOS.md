# Análisis del logo y de los correos de EduTrack

**Fase 5 de la auditoría — octubre 2026.** Solo análisis: los correos **no se han modificado**. Este documento
es la base para rediseñarlos usando el logo como referencia.

Vista previa de todos los correos: `mvn test -Dtest=VistaPreviaCorreosTest` genera `target/correos/index.html`
(17 correos con datos de ejemplo, sin enviarlos).

> **Actualización 9-oct-2026 — corregido** (sin rediseño visual): C1 (institución real en el correo de
> convenios y en EduBot), C2 (logo de 144 px, ~8 KB, `MAIL_LOGO_URL`), C3 (color sólido de respaldo para Outlook),
> C4 parcial (botón en bienvenida, estado de la solicitud, horas completas y convenio para coordinación), C14
> (el correo de contacto ya no dice "no respondas") y C17 (bienvenida de los 6 roles). Además: el correo de
> contacto mostraba "null"; el de convenio vencido decía "vence el" con fecha ISO y lo recibían coordinadores
> desactivados (no administradores); la coordinación nunca recibía el aviso de "por vencer"; el motivo de rechazo
> o cancelación no llegaba por correo; EduBot indicaba "Perfil → Asistente IA" (está en Configuración).
> `VistaPreviaCorreosTest` comprueba ahora: sin `null` ni marcadores, sin institución fija, logo ligero, respaldo
> para Outlook y escape de lo que escriben los usuarios (20 correos).

---

## 1. El logo

### Qué es
Un **isotipo sin texto**: una "E" estilizada cuyos trazos se convierten en una **flecha ascendente** (progreso).
Sobre una franja blanca curva, una línea con tres nodos une **persona → maletín → edificio institucional**: el
recorrido estudiante → empresa → institución que gestiona la plataforma. En la base, un motivo de **circuitos**
(tecnología) sobre azul marino. Formato de "app icon": bordes redondeados y degradados con brillo.

El mensaje es claro y propio del producto: progreso de la práctica que conecta a los tres actores.

### Paleta medida (zona visible del logo)

| Color | Hex | Proporción | Uso en el logo |
|---|---|---|---|
| Azul eléctrico | `#027FFC` | 21 % | Brillo de la "E" y la flecha |
| Azul rey | `#0053F4` / `#0354ED` | 24 % | Cuerpo de la "E" e íconos |
| Azul marino | `#011961` | 15 % | Base y sombras |
| Azul profundo | `#012C9F` | 9 % | Transición del degradado |
| Blanco | `#FDFCFC` / `#F9F9FB` | 30 % | Franja del recorrido |
| Cian | `#60BFF2` | 1 % | Acentos de los circuitos |

Tipografía: el logo no tiene; la aplicación usa **Inter**.

### Fortalezas
- Concepto propio y legible a tamaño medio (≥ 64 px): se entiende "progreso + tres actores".
- **Funciona sobre fondo oscuro** gracias a la franja blanca (ver `capturas/logo-fondo-oscuro.webp`).
- Paleta de azules coherente con la interfaz (primario de la app `#2563EB`).

### Problemas

| # | Problema | Impacto |
|---|---|---|
| L1 | **Demasiado detalle para tamaños pequeños**: a 16–32 px los íconos y los circuitos se vuelven ruido; solo sobreviven la "E" y la flecha (`capturas/logo-tamanos.webp`) | Favicon, pestaña del navegador, ícono de app y avatar de remitente poco legibles |
| L2 | **Solo existe como PNG raster** (1312×1199) con degradados y brillos; no hay vector (SVG) | No escala con nitidez, no se puede recolorear (versión blanca/monocroma), difícil de imprimir |
| L3 | **Sin logotipo (texto)**: el nombre "EduTrack" se escribe aparte en cada lugar, con estilos distintos | La marca no es consistente entre landing, app y correos |
| L4 | Tres azules distintos conviven: logo `#027FFC`/`#0053F4`, app `#2563EB`, correos `#1A56DB` | La marca se percibe menos unificada |
| L5 | Estética de degradado brillante tipo "imagen generada" | Puede verse menos sobrio para instituciones educativas; conviene una versión plana |

### Recomendación: sistema de marca mínimo
1. **Vectorizar** el isotipo (SVG maestro) y crear una **versión plana** (2–3 tintas, sin brillos).
2. **Variantes**:
   - *Completo* (actual) — ≥ 64 px: landing, pantallas de acceso, cabecera de correo.
   - *Simplificado* — solo "E" + flecha — < 64 px: favicon, ícono de app, avatar del remitente.
   - *Monocromo blanco* — sobre fondos azules (cabecera de correo, banners).
   - *Horizontal con logotipo* — isotipo + "EduTrack" en Inter Bold: barra de navegación, firma de correos, documentos (constancia PDF).
3. **Tokens de color** derivados del logo, usados igual en app y correos:
   `--marca-500 #0053F4` (primario), `--marca-400 #027FFC` (acento), `--marca-900 #011961` (texto sobre claro / fondos oscuros), `--marca-acento #60BFF2`.
4. **Reglas de uso**: área de respeto ≥ 25 % del lado; tamaño mínimo 24 px para el simplificado y 64 px para el completo; no deformar ni cambiar colores fuera de las variantes.

---

## 2. Los correos

### Inventario (17 plantillas, todas en `shared/service/EmailService.java`)

| # | Correo | Cuándo se envía | Botón a la app |
|---|---|---|---|
| 1 | Verificación de email | Registro | No (código) |
| 2 | Código 2FA | Inicio de sesión con 2FA | No (código) |
| 3 | Código para cambiar contraseña | Configuración | No (código) |
| 4 | Recuperación de contraseña | "Olvidé mi contraseña" | No (código) |
| 5 | Bienvenida | Cuenta verificada | **No** |
| 6 | Contraseña cambiada | Tras cambiarla | **No** |
| 7 | 2FA activada/desactivada | Configuración | **No** |
| 8 | Cambio de estado de la solicitud | Aprobada, rechazada, en curso, finalizada, cancelada | **No** |
| 9 | Horas completadas | Al alcanzar las horas requeridas | **No** |
| 10 | Convenio por vencer | Tarea programada | **No** |
| 11 | Invitación | Coordinación, empresa o plataforma invitan | Sí |
| 12 | Código de eliminación de cuenta | ARCO | No (código) |
| 13 | Aviso importante | Aviso marcado importante | Sí (al login) |
| 14 | Documento solicitado | Pedido desde el chat | Sí (al login) |
| 15 | Mensajes sin leer | Resumen cada 30 min | Sí (al login) |
| 16 | Contacto web | Formulario público (al buzón) | — |

### Estructura actual
Una plantilla base (`buildEmail`): fondo gris, tarjeta blanca de 560 px, **cabecera con degradado azul**
(`#1A56DB → #1E40AF`) con el logo en un recuadro blanco de 72 px, el nombre "EduTrack" y el lema; cuerpo con
título, subtítulo, separador, contenido, nota y caja de alerta; pie gris con aviso de envío automático.
Piezas reutilizables: caja de código (`buildCodigo`), alerta con borde lateral (`buildAlerta`) y botón (`boton`).
Todo con estilos en línea (correcto para correo).

![Correo de solicitud](capturas/correo-solicitud-escritorio.webp)

### Lo que está bien
- **Seguridad**: todo texto escrito por usuarios se escapa (comprobado en los 17 correos por
  `VistaPreviaCorreosTest`: un nombre con `<a href=...>` aparece como texto).
- Base común y piezas reutilizables; maquetación con tablas y estilos en línea (lo que exigen los clientes de correo).
- Envío en segundo plano, remitente configurable, correos enmascarados en los logs.
- Tono claro y cercano; cada código indica su vencimiento.

### Hallazgos

Prioridad: **A** = error que el usuario nota o afecta a clientes · **M** = calidad/consistencia · **B** = mejora.

| # | Hallazgo | Prioridad | Detalle |
|---|---|---|---|
| C1 | **"Universidad Tecnológica del Perú" escrito en el correo de convenio por vencer** | **A** | La plataforma es multi-institución: otra universidad recibiría el nombre de la UTP. Debe usar el nombre de la institución del convenio. (El prompt de EduBot también dice "EduTrack (UTP)") |
| C2 | **El logo del correo pesa 1 MB** (es el PNG original, mostrado a 72 px) | **A** | Cada correo descarga 1 MB; lento en móvil y peor puntuación anti-spam. Una versión de 144×144 px pesa ~15 KB |
| C3 | **Cabecera solo con `linear-gradient`, sin color de respaldo** | **A** | Outlook de escritorio (Windows) ignora los degradados: la cabecera queda **blanca con el texto "EduTrack" en blanco** (invisible). Falta `background-color`/`bgcolor` |
| C4 | **9 correos de notificación sin botón ni enlace a la app** (solicitud, horas completas, convenio, bienvenida...) aunque dicen "Ingresa a EduTrack" | **A** | El usuario tiene que buscar la plataforma; menos acción. Los que sí tienen botón llevan al login, no a la sección concreta (aviso, chat) |
| C5 | **Desborde horizontal en móvil** en correos con código (16 px a 375 px de ancho; la caja de 44 px con espaciado de 14 px no cabe con los márgenes de 40 px) | M | Aparece barra de desplazamiento horizontal en teléfonos pequeños |
| C6 | **Contraste insuficiente** (WCAG AA exige 4,5:1): pie `©` 1,4:1, notas grises 2,5:1, lema de la cabecera 3,7:1, código verde 3,1:1 | M | Difícil de leer, sobre todo al sol o con baja visión |
| C7 | **Sin versión de texto plano** (solo HTML) | M | Peor entregabilidad (filtros anti-spam) y accesibilidad (lectores, relojes) |
| C8 | **Sin texto de vista previa** (preheader): la bandeja muestra "EduTrack Plataforma de Gestión..." en todos | M | Todos los correos parecen iguales en la bandeja de entrada |
| C9 | **Azul de los correos `#1A56DB` distinto del logo y de la app** | M | Ver L4 |
| C10 | Colores de la caja de código distintos por correo (azul, verde, negro sobre violeta, rojo) sin criterio claro | M | El correo de cambio de contraseña usa negro sobre violeta |
| C11 | La nota del pie aparece **antes** de la caja de alerta, pegada al contenido | B | Orden visual confuso (ver captura) |
| C12 | Emojis en títulos y alertas (⏱ 🔒 ✅ 🚀 🎓) | B | Se ven distinto en cada cliente; algunos los muestran como cuadros |
| C13 | Sin modo oscuro (`color-scheme`) | B | Gmail/Apple Mail invierten colores a su manera |
| C14 | "Por favor no respondas" aunque el remitente puede ser un buzón real (`MAIL_FROM`) | B | Coherencia con el formulario de contacto, que sí acepta respuesta |
| C15 | Los resúmenes (mensajes sin leer, avisos) no ofrecen enlace para gestionar notificaciones ni `List-Unsubscribe` | B | Gmail y Yahoo lo exigen a remitentes de alto volumen |
| C16 | Plantillas escritas como cadenas Java dentro de `EmailService` (522 líneas) | B | Difícil de diseñar y revisar; un diseñador no puede editarlas |
| C17 | Bienvenida: textos solo para estudiante, empresa y coordinador | B | Supervisores y administradores reciben el texto genérico |

![Invitación en móvil](capturas/correo-invitacion-movil.webp)

---

## 3. Propuesta para el rediseño de correos (cuando se autorice)

**Estructura**
1. Plantillas **Thymeleaf** en `resources/templates/correo/`: un `layout.html` (cabecera, cuerpo, pie) y un
   fragmento por correo, más una **versión de texto plano** de cada uno. `EmailService` solo elige plantilla y datos.
2. Mantener `VistaPreviaCorreosTest` como banco de pruebas visual y de seguridad.

**Diseño basado en el logo**
3. Cabecera de color **sólido** `#0053F4` (con el degradado como mejora progresiva) y **logo monocromo blanco
   horizontal** (isotipo + "EduTrack"), 2× para pantallas retina, ≤ 20 KB, alojado en el dominio propio.
4. Un **único azul de marca** para botones y enlaces (`#0053F4`), azul marino `#011961` para títulos; textos
   secundarios `#4B5563` o más oscuros (≥ 4,5:1).
5. Caja de código única (marca) — el rojo solo para eliminación de cuenta —, ancho fluido y espaciado de letras
   menor en móvil.
6. **Botón en todos los correos de notificación**, con enlace a la sección exacta (la app ya resuelve
   `avisos?aviso=3`, `mensajes?solicitud=2&canal=EMPRESA` con `rutaDeEnlace`).
7. Íconos SVG/PNG en lugar de emojis; preheader por correo; `color-scheme: light dark`.

**Contenido**
8. Nombre y logo **de la institución** donde corresponda (convenios, constancia, avisos de coordinación):
   EduTrack como plataforma y la institución como protagonista.
9. Pie con enlace a la política de privacidad, a "gestionar notificaciones" y cabecera `List-Unsubscribe` en los resúmenes.

**Antes de rediseñar, con un cambio mínimo (requiere tu autorización, toca correos)**
- C1 (nombre de la UTP), C2 (logo de 1 MB) y C3 (cabecera invisible en Outlook) afectan hoy a usuarios reales.
