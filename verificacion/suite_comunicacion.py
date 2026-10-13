"""Avisos y chat por práctica: permisos por rol y canal, adjuntos privados, documentos pedidos y tiempo real.

Usa la cuenta real de Cloudinary del .env: sube archivos mínimos de prueba y los elimina al terminar.
Práctica de prueba: la 2 (estudiante1 en Tech Solutions, EN_CURSO). Solo toca datos que crea ella misma.
"""
import io
import json
import random
import zipfile

from comun import (PDF_MINIMO, PNG_MINIMO, ClienteStomp, codigo_invitacion, descargar, existe_en_cloudinary,
                   llamar, login, multipart, sql)

NOMBRE = "comunicacion"
CLAVE = "Prueba123!"


def _office(entradas):
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w") as z:
        for nombre, contenido in entradas.items():
            z.writestr(nombre, contenido)
    return buf.getvalue()


DOCX = _office({"[Content_Types].xml": "<Types/>", "word/document.xml": "<w:document/>"})
DOCM = _office({"[Content_Types].xml": "<Types/>", "word/document.xml": "<w:document/>", "word/vbaProject.bin": "x"})
ZIP_CUALQUIERA = _office({"hola.txt": "hola"})
MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"


def _aviso(token, datos, archivos=()):
    partes = [("datos", None, json.dumps(datos), "application/json")]
    partes += [("archivos", nombre, contenido, mime) for nombre, contenido, mime in archivos]
    return multipart("/avisos", token, partes)


def _mensaje(token, sol, canal, texto=None, archivos=()):
    partes = [("texto", None, texto, "text/plain")] if texto is not None else []
    partes += [("archivos", nombre, contenido, mime) for nombre, contenido, mime in archivos]
    return multipart(f"/conversaciones/{sol}/{canal}/mensajes", token, partes)


def _claves(token):
    st, cuerpo = llamar("GET", "/conversaciones", token)
    return sorted((c["solicitudId"], c["canal"]) for c in cuerpo.get("data") or []) if st == 200 else st


def _activar_invitado(token_invita, ruta, datos, email):
    llamar("POST", ruta, token_invita, datos)
    llamar("POST", "/auth/activar-invitacion", cuerpo={"email": email, "codigo": codigo_invitacion(email), "password": CLAVE})
    return login(email, CLAVE)


def ejecutar(r):
    sufijo = random.randint(10_000, 99_999)
    admin, _, _, _ = login("admin@edutrack.com", "admin123")
    emp1, u_emp1, _, _ = login("empresa1@test.com", "empresa123")
    emp2, _, _, _ = login("empresa2@test.com", "empresa123")
    est1, u_est1, _, _ = login("estudiante1@test.com", "estudiante123")
    est2, u_est2, _, _ = login("estudiante2@test.com", "estudiante123")
    est3, u_est3, _, _ = login("estudiante3@test.com", "estudiante123")
    # Coordinador y supervisor nuevos en cada ejecución: los límites por usuario viven en memoria 1 hora
    coord, u_coord, _, _ = _activar_invitado(admin, "/admin/usuarios/invitar",
                                             {"nombre": "Coord Avisos", "email": f"coord.{sufijo}@test.com", "rol": "COORDINADOR"},
                                             f"coord.{sufijo}@test.com")
    sup, u_sup, _, _ = _activar_invitado(emp1, "/empresas/mi-empresa/supervisores",
                                         {"nombre": "Sup Chat", "email": f"sup.{sufijo}@test.com"}, f"sup.{sufijo}@test.com")
    llamar("PATCH", "/solicitudes/2/supervisor", emp1, {"supervisorId": u_sup.get("id")})
    r.check("preparación: coordinador y supervisor de prueba activos", (True, True), (bool(coord), bool(sup)))

    subidos = []   # (public_id, formato, recurso) para comprobar al final que no queda nada en Cloudinary

    def registrar_adjuntos(tabla_id, columna):
        for fila in sql(f"SELECT public_id, formato FROM adjuntos WHERE {columna} = {tabla_id}").splitlines():
            pid, fmt = fila.split("\t")
            subidos.append((pid, fmt, "raw" if fmt in ("docx", "xlsx") else "image"))

    ws_est1, ws_emp1, ws_coord = ClienteStomp(est1), ClienteStomp(emp1), ClienteStomp(coord)
    r.check("tiempo real: estudiante, empresa y coordinación conectados", (True, True, True),
            (ws_est1.conectado, ws_emp1.conectado, ws_coord.conectado))
    try:
        _avisos(r, coord, emp1, emp2, sup, est1, est2, est3, u_est1, u_est2, ws_est1, registrar_adjuntos)
        _chat(r, coord, emp1, emp2, sup, est1, est2, est3, ws_est1, ws_emp1, ws_coord, registrar_adjuntos)
        _tiempo_real_seguridad(r, est1)
    finally:
        for ws in (ws_est1, ws_emp1, ws_coord):
            ws.cerrar()

    r.seccion("Limpieza: ningún archivo de prueba queda en Cloudinary")
    quedan = [pid for pid, fmt, recurso in subidos if existe_en_cloudinary(pid, fmt, recurso)]
    r.check(f"{len(subidos)} archivos subidos, todos eliminados", [], quedan)


def subidos_de(aviso_id):
    filas = sql(f"SELECT public_id, formato FROM adjuntos WHERE aviso_id = {aviso_id}").splitlines()
    return [(p, f, "raw" if f in ("docx", "xlsx") else "image") for p, f in (x.split("	") for x in filas)]


def _avisos(r, coord, emp1, emp2, sup, est1, est2, est3, u_est1, u_est2, ws_est1, registrar):
    r.seccion("Avisos: quién puede enviar y a quién")
    r.check("un estudiante no envía avisos", 403, llamar("GET", "/avisos/opciones", est1)[0])
    # Las opciones traen personas de varios roles: estudiantes y, según quien escribe, empresas o supervisores
    con_rol = lambda op, rol: [p["id"] for p in op.get("personas") or [] if p.get("rol") == rol]
    op = llamar("GET", "/avisos/opciones", coord)[1].get("data") or {}
    r.check("coordinación: por selección, carrera, institución, empresas o supervisores",
            ["SELECCION", "CARRERA", "INSTITUCION", "EMPRESAS", "SUPERVISORES"], op.get("alcances"))
    r.check("coordinación ve a los 4 estudiantes", 4, len(con_rol(op, "ESTUDIANTE")))
    r.check("coordinación ve también a las cuentas de empresa", True, len(con_rol(op, "EMPRESA")) >= 2)
    op = llamar("GET", "/avisos/opciones", emp1)[1].get("data") or {}
    r.check("empresa: sus practicantes con práctica activa (no la pendiente) y sus supervisores",
            (["SELECCION", "PRACTICANTES", "SUPERVISORES"], [u_est1["id"]], True),
            (op.get("alcances"), con_rol(op, "ESTUDIANTE"), len(con_rol(op, "SUPERVISOR_EMPRESA")) >= 1))
    op = llamar("GET", "/avisos/opciones", sup)[1].get("data") or {}
    r.check("supervisor: solo los practicantes que tiene asignados", [u_est1["id"]], [p["id"] for p in op.get("personas") or []])
    op = llamar("GET", "/avisos/opciones", emp2)[1].get("data") or {}
    r.check("empresa 2: ni la práctica finalizada ni la rechazada", False, u_est2["id"] in con_rol(op, "ESTUDIANTE"))
    r.check("empresa escribe a un estudiante que no es suyo", 400,
            _aviso(emp1, {"titulo": "X", "cuerpo": "X", "alcance": "SELECCION", "estudianteIds": [u_est2["id"]]})[0])
    r.check("empresa escribe a toda la institución", 400, _aviso(emp1, {"titulo": "X", "cuerpo": "X", "alcance": "INSTITUCION"})[0])
    r.check("fecha límite en el pasado", 400, _aviso(coord, {"titulo": "X", "cuerpo": "X", "alcance": "INSTITUCION",
                                                            "requiereAccion": True, "fechaLimite": "2020-01-01"})[0])

    r.seccion("Avisos: adjuntos (solo formatos reales, máximo 5)")
    base = {"titulo": "Prueba", "cuerpo": "Contenido", "alcance": "SELECCION", "estudianteIds": [u_est1["id"]]}
    antes = sql("SELECT COUNT(*) FROM avisos")
    r.check("HTML disfrazado de PDF", 400, _aviso(coord, base, [("a.pdf", b"<html></html>", "application/pdf")])[0])
    r.check("Word con macros", 400, _aviso(coord, base, [("a.docx", DOCM, MIME_DOCX)])[0])
    r.check("ZIP que no es Word ni Excel", 400, _aviso(coord, base, [("a.docx", ZIP_CUALQUIERA, MIME_DOCX)])[0])
    r.check("6 archivos", 400, _aviso(coord, base, [("a.pdf", PDF_MINIMO, "application/pdf")] * 6)[0])
    r.check("ninguno de los rechazados se guardó", antes, sql("SELECT COUNT(*) FROM avisos"))

    r.seccion("Avisos: envío por carrera con adjuntos, importante y con tarea")
    st, cuerpo = _aviso(coord, {"titulo": "Entrega del informe", "cuerpo": "Sube tu informe <b>parcial</b>.",
                                "alcance": "CARRERA", "carrera": "Ingeniería de Sistemas", "importante": True,
                                "requiereAccion": True, "fechaLimite": "2099-12-31"},
                        [("Guía.pdf", PDF_MINIMO, "application/pdf"), ("captura.png", PNG_MINIMO, "image/png"),
                         ("plantilla.docx", DOCX, MIME_DOCX)])
    aviso = cuerpo.get("data") or {}
    r.check("enviado a 1 estudiante (la carrera de estudiante1)", (200, 1, 3),
            (st, aviso.get("totalDestinatarios"), len(aviso.get("adjuntos") or [])), cuerpo.get("message"))
    registrar(aviso.get("id"), "aviso_id")
    r.check("control: los 3 archivos existen en Cloudinary tras subirlos", [True] * 3,
            [existe_en_cloudinary(pid, fmt, rec) for pid, fmt, rec in subidos_de(aviso.get("id"))])
    r.check("la respuesta no expone URL ni publicId", True,
            all("url" not in a and "publicId" not in a for a in aviso.get("adjuntos") or []))
    evento = ws_est1.recibir(3, tipo="AVISO")
    r.check("tiempo real: al estudiante le llega el aviso al instante", True, any(e["tipo"] == "AVISO" for e in evento))
    st, cuerpo = _aviso(coord, {"titulo": "Charla general", "cuerpo": "Mañana a las 10.", "alcance": "INSTITUCION"})
    aviso_general = cuerpo.get("data") or {}
    r.check("aviso a toda la institución: 4 estudiantes", 4, aviso_general.get("totalDestinatarios"))

    r.seccion("Avisos: lo que ve cada estudiante")
    recibidos = llamar("GET", "/avisos/recibidos", est1)[1].get("data") or []
    r.check("estudiante1 recibe los 2", [aviso_general.get("id"), aviso.get("id")], [a["id"] for a in recibidos])
    r.check("estudiante1 tiene 2 sin leer", 2, llamar("GET", "/avisos/recibidos/no-leidos", est1)[1].get("data"))
    r.check("estudiante3 (otra carrera) solo el general", [aviso_general.get("id")],
            [a["id"] for a in llamar("GET", "/avisos/recibidos", est3)[1].get("data") or []])
    notifs = llamar("GET", "/notificaciones", est1)[1].get("data") or []
    r.check("notificación con enlace al aviso", True, any(n.get("enlace") == f"avisos?aviso={aviso.get('id')}" for n in notifs))

    adj = {a["nombre"]: a for a in aviso.get("adjuntos") or []}
    pdf, docx = adj.get("Guía.pdf", {}), adj.get("plantilla.docx", {})
    st, contenido, tipo = descargar(f"/adjuntos/{pdf.get('id')}/archivo", est1)
    r.check("el destinatario abre el PDF íntegro", (200, True, "application/pdf"), (st, contenido == PDF_MINIMO, tipo))
    st, contenido, tipo = descargar(f"/adjuntos/{docx.get('id')}/archivo", est1)
    r.check("y el Word (guardado en Cloudinary como raw)", (200, True), (st, contenido == DOCX), tipo)
    r.check("el autor también puede abrirlo", 200, descargar(f"/adjuntos/{pdf.get('id')}/archivo", coord)[0])
    for nombre, token in [("otro estudiante", est3), ("una empresa", emp1), ("otro coordinador", None)]:
        if token:
            r.check(f"{nombre} no puede abrirlo", 403, descargar(f"/adjuntos/{pdf.get('id')}/archivo", token)[0])

    r.seccion("Avisos: lectura y tarea completada")
    r.check("otro estudiante marca como leído un aviso ajeno", 404, llamar("PATCH", f"/avisos/{aviso.get('id')}/leer", est2)[0])
    r.check("estudiante1 lo lee", 200, llamar("PATCH", f"/avisos/{aviso.get('id')}/leer", est1)[0])
    r.check("queda 1 sin leer", 1, llamar("GET", "/avisos/recibidos/no-leidos", est1)[1].get("data"))
    notifs = llamar("GET", "/notificaciones", est1)[1].get("data") or []
    r.check("y su notificación queda leída", True,
            all(n.get("leida") for n in notifs if n.get("enlace") == f"avisos?aviso={aviso.get('id')}"))
    r.check("completar un aviso que no pide nada", 400, llamar("PATCH", f"/avisos/{aviso_general.get('id')}/completar", est1)[0])
    st, cuerpo = llamar("PATCH", f"/avisos/{aviso.get('id')}/completar", est1)
    r.check("marca la tarea como hecha", (200, True), (st, bool((cuerpo.get("data") or {}).get("completadoEn"))))

    enviados = {a["id"]: a for a in llamar("GET", "/avisos/enviados", coord)[1].get("data") or []}
    e = enviados.get(aviso.get("id"), {})
    r.check("el autor ve 1 de 1 leído y completado", (1, 1, 1), (e.get("totalDestinatarios"), e.get("leidos"), e.get("completados")))
    dest = llamar("GET", f"/avisos/{aviso.get('id')}/destinatarios", coord)[1].get("data") or []
    r.check("y quién fue", [(u_est1["id"], True, True)], [(d["usuarioId"], bool(d["leidoEn"]), bool(d["completadoEn"])) for d in dest])
    r.check("otra persona no ve los destinatarios", 403, llamar("GET", f"/avisos/{aviso.get('id')}/destinatarios", emp1)[0])
    r.check("ni puede retirarlo", 403, llamar("DELETE", f"/avisos/{aviso.get('id')}", emp1)[0])

    r.seccion("Avisos: retirar borra archivos y notificaciones")
    r.check("el autor lo retira", 200, llamar("DELETE", f"/avisos/{aviso.get('id')}", coord)[0])
    r.check("ya no aparece al estudiante", [aviso_general.get("id")],
            [a["id"] for a in llamar("GET", "/avisos/recibidos", est1)[1].get("data") or []])
    r.check("su notificación desaparece", "0", sql(f"SELECT COUNT(*) FROM notificaciones WHERE enlace = 'avisos?aviso={aviso.get('id')}'"))
    r.check("el adjunto ya no se puede abrir", 404, descargar(f"/adjuntos/{pdf.get('id')}/archivo", est1)[0])
    llamar("DELETE", f"/avisos/{aviso_general.get('id')}", coord)


def _chat(r, coord, emp1, emp2, sup, est1, est2, est3, ws_est1, ws_emp1, ws_coord, registrar):
    r.seccion("Chat: qué conversaciones ve cada uno")
    r.check("estudiante1: coordinación y empresa de su práctica en curso",
            [(2, "COORDINACION"), (2, "EMPRESA")], _claves(est1))
    r.check("estudiante3: solo coordinación de la pendiente (la rechazada sin mensajes no aparece)",
            [(1, "COORDINACION")], _claves(est3))
    r.check("empresa1: solo el canal empresa de la práctica aprobada", [(2, "EMPRESA")], _claves(emp1))
    r.check("supervisor asignado: el mismo canal", [(2, "EMPRESA")], _claves(sup))
    claves_coord = _claves(coord)
    r.check("coordinación: solo canales de coordinación",
            True, isinstance(claves_coord, list) and all(c == "COORDINACION" for _, c in claves_coord)
            and (2, "COORDINACION") in claves_coord and (1, "COORDINACION") in claves_coord)
    r.check("la empresa no entra al canal de coordinación", 403, llamar("GET", "/conversaciones/2/COORDINACION", emp1)[0])
    r.check("otra empresa no entra al canal empresa", 403, llamar("GET", "/conversaciones/2/EMPRESA", emp2)[0])
    r.check("coordinación no entra al canal empresa", 403, llamar("GET", "/conversaciones/2/EMPRESA", coord)[0])
    r.check("otro estudiante no entra", 403, llamar("GET", "/conversaciones/2/COORDINACION", est2)[0])
    r.check("canal empresa de una práctica pendiente: todavía no existe", 404, llamar("GET", "/conversaciones/1/EMPRESA", est3)[0])
    r.check("canal inválido", 400, llamar("GET", "/conversaciones/2/OTRO", est1)[0])

    r.seccion("Chat: enviar con adjunto y tiempo real")
    r.check("mensaje vacío", 400, _mensaje(est1, 2, "EMPRESA", "   ")[0])
    r.check("más de 4000 caracteres", 400, _mensaje(est1, 2, "EMPRESA", "x" * 4001)[0])
    ws_emp1.recibir(0.3); ws_coord.recibir(0.3)
    st, cuerpo = _mensaje(est1, 2, "EMPRESA", "Hola, adjunto mi horario", [("horario.png", PNG_MINIMO, "image/png")])
    msg = cuerpo.get("data") or {}
    r.check("estudiante1 escribe a la empresa", (200, 1), (st, len(msg.get("adjuntos") or [])))
    registrar(msg.get("id"), "mensaje_id")
    llegada = ws_emp1.recibir(3, tipo="MENSAJE")
    r.check("a la empresa le llega al instante", "Hola, adjunto mi horario",
            next((e["datos"]["texto"] for e in llegada if e["tipo"] == "MENSAJE"), None))
    r.check("a coordinación no le llega (canal privado)", [], [e for e in ws_coord.recibir(1) if e["tipo"] == "MENSAJE"])
    r.check("la empresa tiene 1 sin leer", 1, llamar("GET", "/conversaciones/no-leidos", emp1)[1].get("data"))
    adj = (msg.get("adjuntos") or [{}])[0]
    r.check("la empresa abre la imagen", 200, descargar(f"/adjuntos/{adj.get('id')}/archivo", emp1)[0])
    r.check("coordinación no puede abrirla", 403, descargar(f"/adjuntos/{adj.get('id')}/archivo", coord)[0])
    r.check("el supervisor asignado sí", 200, descargar(f"/adjuntos/{adj.get('id')}/archivo", sup)[0])

    r.seccion("Chat: leído y visto")
    ws_est1.recibir(0.3)
    r.check("la empresa marca leído", 200, llamar("POST", "/conversaciones/2/EMPRESA/leer", emp1, {"hastaId": msg.get("id")})[0])
    r.check("ya no tiene sin leer", 0, llamar("GET", "/conversaciones/no-leidos", emp1)[1].get("data"))
    r.check("al estudiante le llega el 'visto'", True, any(e["tipo"] == "LEIDO" for e in ws_est1.recibir(3, tipo="LEIDO")))
    conv = llamar("GET", "/conversaciones/2/EMPRESA", est1)[1].get("data") or {}
    r.check("y al abrir el chat lo ve como visto", msg.get("id"), conv.get("vistoHastaId"))
    r.check("participantes: estudiante, empresa y supervisor", 3, len(conv.get("participantes") or []))

    r.seccion("Chat: editar y eliminar (solo lo propio y en 5 minutos)")
    r.check("la empresa edita un mensaje del estudiante", 403, llamar("PATCH", f"/conversaciones/mensajes/{msg.get('id')}", emp1, {"texto": "x"})[0])
    st, cuerpo = llamar("PATCH", f"/conversaciones/mensajes/{msg.get('id')}", est1, {"texto": "Hola, adjunto mi horario actualizado"})
    r.check("el autor lo edita", (200, True), (st, bool((cuerpo.get("data") or {}).get("editadoEn"))))
    st, cuerpo = _mensaje(est1, 2, "EMPRESA", "Mensaje viejo")
    viejo = (cuerpo.get("data") or {}).get("id")
    sql(f"UPDATE mensajes SET creado_en = NOW(6) - INTERVAL 10 MINUTE WHERE id = {viejo}")
    r.check("pasados 5 minutos ya no se edita", 400, llamar("PATCH", f"/conversaciones/mensajes/{viejo}", est1, {"texto": "x"})[0])
    st, cuerpo = llamar("DELETE", f"/conversaciones/mensajes/{msg.get('id')}", est1)
    borrado = cuerpo.get("data") or {}
    r.check("el autor lo elimina: sin texto ni adjuntos", (200, True, None, []),
            (st, borrado.get("eliminado"), borrado.get("texto"), borrado.get("adjuntos")))
    r.check("su adjunto ya no se puede abrir", 404, descargar(f"/adjuntos/{adj.get('id')}/archivo", emp1)[0])

    r.seccion("Chat: pedir un documento y entregarlo desde el mensaje")
    pedir = lambda token, tipo="INFORME_FINAL": llamar("POST", "/conversaciones/2/EMPRESA/solicitar-documento", token,
                                                       {"tipoDocumento": tipo, "nota": "Con la firma del jefe de área"})
    r.check("el estudiante no puede pedir documentos", 403, pedir(est1)[0])
    st, cuerpo = pedir(emp1)
    pedido = cuerpo.get("data") or {}
    r.check("la empresa pide el informe final", (200, "SOLICITUD_DOCUMENTO", "Informe final"),
            (st, pedido.get("tipo"), pedido.get("tipoDocumentoEtiqueta")))
    r.check("pedirlo otra vez mientras sigue pendiente", 400, pedir(emp1)[0])
    notifs = llamar("GET", "/notificaciones", est1)[1].get("data") or []
    r.check("el estudiante recibe la notificación", True,
            any(n.get("titulo") == "Te pidieron un documento" and n.get("enlace") == "mensajes?solicitud=2&canal=EMPRESA" for n in notifs))
    estado = llamar("GET", "/conversaciones/solicitud/2/documentos", est1)[1].get("data") or {}
    r.check("aparece como pendiente para el estudiante", [("INFORME_FINAL", "EMPRESA")],
            [(p["tipo"], p["canal"]) for p in estado.get("pendientes") or []])
    estado = llamar("GET", "/conversaciones/solicitud/2/documentos", coord)[1].get("data") or {}
    r.check("coordinación no ve lo pedido en el canal de la empresa", [], estado.get("pendientes"))
    r.check("la empresa no puede entregarlo", 403,
            multipart(f"/conversaciones/mensajes/{pedido.get('id')}/entregar", emp1, [("archivo", "i.pdf", PDF_MINIMO, "application/pdf")])[0])
    r.check("entregar un archivo que no es PDF real", 400,
            multipart(f"/conversaciones/mensajes/{pedido.get('id')}/entregar", est1, [("archivo", "i.pdf", b"<html>", "application/pdf")])[0])
    ws_emp1.recibir(0.3)
    st, cuerpo = multipart(f"/conversaciones/mensajes/{pedido.get('id')}/entregar", est1,
                           [("archivo", "Informe final.pdf", PDF_MINIMO, "application/pdf")])
    entregado = cuerpo.get("data") or {}
    r.check("el estudiante lo entrega desde el mensaje", (200, True), (st, bool(entregado.get("documentoId"))))
    docs = llamar("GET", "/documentos/solicitud/2", emp1)[1].get("data") or []
    r.check("queda en los documentos de la práctica (sin copias)", 1,
            sum(1 for d in docs if d.get("id") == entregado.get("documentoId")))
    estado = llamar("GET", "/conversaciones/solicitud/2/documentos", est1)[1].get("data") or {}
    r.check("el informe final figura entregado y sin pendientes", (True, []),
            (next((q["entregado"] for q in estado.get("requeridos") or [] if q["tipo"] == "INFORME_FINAL"), None), estado.get("pendientes")))
    eventos = ws_emp1.recibir(3)
    r.check("a la empresa le llega la entrega al instante", True, any(e["tipo"] == "MENSAJE_ACTUALIZADO" for e in eventos))
    notifs = llamar("GET", "/notificaciones", emp1)[1].get("data") or []
    r.check("y una notificación de documento entregado", True, any(n.get("titulo") == "Documento entregado" for n in notifs))
    r.check("entregarlo dos veces", 400,
            multipart(f"/conversaciones/mensajes/{pedido.get('id')}/entregar", est1, [("archivo", "i.pdf", PDF_MINIMO, "application/pdf")])[0])
    r.check("un pedido ya entregado no se puede eliminar", 400, llamar("DELETE", f"/conversaciones/mensajes/{pedido.get('id')}", emp1)[0])
    # Limpieza del documento de prueba (también lo borra de Cloudinary)
    r.check("limpieza: el estudiante elimina el documento de prueba", 200,
            llamar("DELETE", f"/documentos/{entregado.get('documentoId')}", est1)[0])

    r.seccion("Chat: canal de coordinación")
    ws_est1.recibir(0.3); ws_emp1.recibir(0.3)
    st, _ = _mensaje(coord, 2, "COORDINACION", "¿Cómo va tu práctica?")
    r.check("coordinación escribe al estudiante", 200, st)
    r.check("al estudiante le llega", True, any(e["tipo"] == "MENSAJE" for e in ws_est1.recibir(3, tipo="MENSAJE")))
    r.check("a la empresa no", [], [e for e in ws_emp1.recibir(1) if e["tipo"] == "MENSAJE"])

    r.seccion("Chat: escribiendo…")
    ws_emp1.recibir(0.3); ws_coord.recibir(0.3)
    ws_est1.escribir("/app/escribiendo", {"solicitudId": 2, "canal": "EMPRESA"})
    r.check("la empresa ve que el estudiante escribe", True, any(e["tipo"] == "ESCRIBIENDO" for e in ws_emp1.recibir(3, tipo="ESCRIBIENDO")))
    r.check("coordinación no", [], [e for e in ws_coord.recibir(1) if e["tipo"] == "ESCRIBIENDO"])
    ws_est1.escribir("/app/escribiendo", {"solicitudId": 3, "canal": "EMPRESA"})
    r.check("en una práctica ajena el evento se descarta", [], [e for e in ws_emp1.recibir(1) if e["tipo"] == "ESCRIBIENDO"])

    r.seccion("Chat: práctica cerrada en solo lectura")
    conv = llamar("GET", "/conversaciones/3/COORDINACION", est2)[1].get("data") or {}
    r.check("la práctica finalizada se puede leer, en solo lectura", True, conv.get("soloLectura"))
    r.check("pero no se puede escribir", 400, _mensaje(est2, 3, "COORDINACION", "Hola")[0])


def _tiempo_real_seguridad(r, est1):
    r.seccion("Tiempo real: seguridad de la conexión")
    sin_token = ClienteStomp(None)
    r.check("sin token se rechaza", (False, "ERROR"), (sin_token.conectado, (sin_token.error or ("",))[0]))
    falso = ClienteStomp("token-inventado")
    r.check("con un token inválido se rechaza", False, falso.conectado)
    ajeno = ClienteStomp(est1, origen="https://sitio-malicioso.example")
    r.check("desde un origen no autorizado se rechaza", 403, ajeno.estado_http)
    espia = ClienteStomp(est1, suscribir="/queue/eventos")
    espia.recibir(1)
    r.check("no se puede suscribir a colas ajenas", "ERROR", (espia.error or ("",))[0])
    for c in (sin_token, falso, espia):
        c.cerrar()
