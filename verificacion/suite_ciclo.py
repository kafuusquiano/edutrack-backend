"""Ciclo de la práctica: validación de horas, plan, bitácora semanal, finalización y constancia verificable.

Práctica de prueba: la 2 (estudiante1 en Tech Solutions, EN_CURSO, 37 horas aprobadas).
Las horas requeridas de la institución se bajan a 45 durante la prueba (la restauración las devuelve).
"""
import random
import re
from datetime import date, timedelta

from comun import codigo_invitacion, descargar, llamar, login, sql

NOMBRE = "ciclo"
CLAVE = "Prueba123!"


def _dias_libres():
    """Dos días ya pasados de la práctica 2 sin horas registradas: el seeder crea horas con fechas relativas a hoy,
    así que una fecha fija puede caer en un día ocupado (y el máximo de 12 h diarias rechazaría el registro)."""
    ocupados = set(sql("SELECT fecha FROM registro_horas WHERE solicitud_id = 2").split())
    inicio = date.fromisoformat(sql("SELECT fecha_inicio FROM solicitudes WHERE id = 2"))
    dia, libres = date.today() - timedelta(days=1), []
    while dia >= inicio and len(libres) < 2:
        if dia.isoformat() not in ocupados:
            libres.append(dia.isoformat())
        dia -= timedelta(days=1)
    return libres


def _notificaciones(token, titulo):
    return [n for n in (llamar("GET", "/notificaciones", token)[1].get("data") or []) if n.get("titulo") == titulo]


def ejecutar(r):
    sufijo = random.randint(10_000, 99_999)
    coord, _, _, _ = login("coordinador@edutrack.com", "admin123")
    emp1, _, _, _ = login("empresa1@test.com", "empresa123")
    emp2, _, _, _ = login("empresa2@test.com", "empresa123")
    est1, u_est1, _, _ = login("estudiante1@test.com", "estudiante123")
    est2, _, _, _ = login("estudiante2@test.com", "estudiante123")
    est3, _, _, _ = login("estudiante3@test.com", "estudiante123")
    email_sup = f"sup.ciclo.{sufijo}@test.com"
    llamar("POST", "/empresas/mi-empresa/supervisores", emp1, {"nombre": "Sup Ciclo", "email": email_sup})
    llamar("POST", "/auth/activar-invitacion", cuerpo={"email": email_sup, "codigo": codigo_invitacion(email_sup), "password": CLAVE})
    sup, u_sup, _, _ = login(email_sup, CLAVE)
    llamar("PATCH", "/solicitudes/2/supervisor", emp1, {"supervisorId": u_sup.get("id")})
    sql("UPDATE instituciones SET horas_requeridas = 45 WHERE id = 1")
    r.check("preparación: supervisor asignado a la práctica 2", True, bool(sup))

    _horas(r, coord, emp1, emp2, sup, est1, est2)
    _plan(r, coord, emp1, emp2, sup, est1, est3)
    _bitacora(r, emp2, sup, est1)
    _finalizacion_y_constancia(r, coord, emp1, emp2, est1, est2, est3)
    _solicitudes(r, coord, est2, est3)


def _horas(r, coord, emp1, emp2, sup, est1, est2):
    D1, D2 = _dias_libres()
    registrar = lambda token, fecha, horas, desc="Desarrollo del módulo": llamar(
        "POST", "/horas", token, {"solicitudId": 2, "fecha": fecha, "horas": horas, "descripcion": desc})
    total = lambda: llamar("GET", "/horas/total/2", est1)[1].get("data") or {}

    r.seccion("Horas: reglas al registrar")
    r.check("fecha futura", 400, registrar(est1, "2099-01-01", 4)[0])
    r.check("antes del inicio de la práctica", 400, registrar(est1, "2026-08-01", 4)[0])
    r.check("más de 12 horas", 400, registrar(est1, D1, 13)[0])
    r.check("otro estudiante en una práctica ajena", 403, registrar(est2, D1, 4)[0])
    st, c = registrar(est1, D1, 8)
    h1 = c.get("data") or {}
    r.check("registro válido queda PENDIENTE", (200, "PENDIENTE"), (st, h1.get("estado")))
    r.check("el mismo día no puede pasar de 12 horas", 400, registrar(est1, D1, 5)[0])
    st, c = registrar(est1, D1, 4)
    h2 = c.get("data") or {}
    r.check("hasta completar 12 sí", 200, st)
    st, c = registrar(est1, D2, 6)
    h3 = c.get("data") or {}
    t = total()
    r.check("las pendientes no cuentan: total sigue en 37", (37, 37, 18, 45), (t.get("total"), t.get("aprobadas"), t.get("pendientes"), t.get("requeridas")))
    r.check("el supervisor recibe UNA notificación (no una por registro)", 1, len(_notificaciones(sup, "Horas por revisar")))

    r.seccion("Horas: no se puede finalizar con horas sin aprobar")
    st, c = llamar("PATCH", "/solicitudes/2/estado", emp1, {"estado": "FINALIZADA"})
    r.check("37 aprobadas de 45 requeridas: no finaliza", 400, st, c.get("message"))

    r.seccion("Horas: revisión")
    revisar = lambda token, ids, estado, comentario=None: llamar("POST", "/horas/revision", token,
                                                                 {"ids": ids, "estado": estado, "comentario": comentario})
    r.check("el estudiante no revisa", 403, revisar(est1, [h1.get("id")], "APROBADO")[0])
    r.check("otra empresa no revisa", 403, revisar(emp2, [h1.get("id")], "APROBADO")[0])
    pendientes = [h["id"] for h in llamar("GET", "/horas/pendientes", sup)[1].get("data") or []]
    r.check("bandeja del supervisor con las 3 pendientes", True, {h1.get("id"), h2.get("id"), h3.get("id")} <= set(pendientes))
    r.check("rechazar sin motivo", 400, revisar(sup, [h3.get("id")], "RECHAZADO")[0])
    st, c = revisar(sup, [h3.get("id")], "RECHAZADO", "Ese día fue feriado")
    r.check("el supervisor rechaza con motivo", (200, "RECHAZADO"), (st, ((c.get("data") or [{}])[0]).get("estado")))
    r.check("el estudiante ve el motivo", True, any("feriado" in n.get("mensaje", "") for n in _notificaciones(est1, "Horas rechazadas")))
    st, c = llamar("PUT", f"/horas/{h3.get('id')}", est1, {"solicitudId": 2, "fecha": D2, "horas": 5, "descripcion": "Corregido"})
    r.check("el estudiante corrige la rechazada: vuelve a PENDIENTE", (200, "PENDIENTE"), (st, (c.get("data") or {}).get("estado")))
    st, _ = revisar(sup, [h1.get("id"), h2.get("id"), h3.get("id")], "APROBADO")
    r.check("aprobación masiva de 3 registros", 200, st)
    r.check("ahora cuentan: 37 + 12 + 5 = 54", (54, 0), (total().get("aprobadas"), total().get("pendientes")))
    r.check("revisar algo ya revisado", 400, revisar(sup, [h1.get("id")], "RECHAZADO", "x")[0])
    r.check("las aprobadas no se editan", 400, llamar("PUT", f"/horas/{h1.get('id')}", est1, {"solicitudId": 2, "fecha": D1, "horas": 1})[0])
    r.check("ni se eliminan", 400, llamar("DELETE", f"/horas/{h1.get('id')}", est1)[0])
    r.check("la práctica NO se finalizó sola", "EN_CURSO", sql("SELECT estado FROM solicitudes WHERE id = 2"))
    r.check("la empresa recibe el aviso de que ya puede finalizarla", True,
            bool(_notificaciones(emp1, "Práctica lista para finalizar") or _notificaciones(sup, "Práctica lista para finalizar")))


def _plan(r, coord, emp1, emp2, sup, est1, est3):
    plan = {"objetivos": "Aprender desarrollo backend", "actividades": "API REST, pruebas", "horario": "L-V 9:00-13:00"}
    guardar = lambda token, sol=2, datos=plan: llamar("PUT", f"/seguimiento/{sol}/plan", token, datos)
    revisar = lambda token, aprobar, comentario=None: llamar("POST", "/seguimiento/2/plan/revision", token,
                                                            {"aprobar": aprobar, "comentario": comentario})

    r.seccion("Plan de prácticas")
    r.check("todavía no hay plan", (200, None), (llamar("GET", "/seguimiento/2/plan", est1)[0], llamar("GET", "/seguimiento/2/plan", est1)[1].get("data")))
    r.check("práctica pendiente: no se redacta aún", 400, guardar(est3, 1)[0])
    r.check("otra empresa no lo redacta", 403, guardar(emp2)[0])
    st, c = guardar(est1)
    r.check("el estudiante lo redacta (BORRADOR)", (200, "BORRADOR", True), (st, (c.get("data") or {}).get("estado"), (c.get("data") or {}).get("puedeEditar")))
    r.check("no se aprueba un borrador", 400, revisar(coord, True)[0])
    r.check("lo envía a la coordinación", (200, "ENVIADO"),
            (lambda x: (x[0], (x[1].get("data") or {}).get("estado")))(llamar("POST", "/seguimiento/2/plan/enviar", est1)))
    r.check("la coordinación recibe el aviso", 1, len(_notificaciones(coord, "Plan de prácticas por revisar")))
    r.check("aparece en su bandeja", True, 2 in [p["solicitudId"] for p in llamar("GET", "/seguimiento/planes/por-revisar", coord)[1].get("data") or []])
    r.check("en revisión no se edita", 400, guardar(est1)[0])
    r.check("la empresa no aprueba planes", 403, revisar(emp1, True)[0])
    r.check("observar sin decir qué corregir", 400, revisar(coord, False)[0])
    st, c = revisar(coord, False, "Agrega objetivos medibles")
    r.check("la coordinación lo observa", (200, "OBSERVADO"), (st, (c.get("data") or {}).get("estado")))
    r.check("el estudiante recibe la observación", 1, len(_notificaciones(est1, "Plan de prácticas con observaciones")))
    r.check("el supervisor lo corrige", 200, guardar(sup, 2, {**plan, "objetivos": "Implementar 3 servicios REST con pruebas"})[0])
    llamar("POST", "/seguimiento/2/plan/enviar", sup)
    st, c = revisar(coord, True)
    r.check("y la coordinación lo aprueba", (200, "APROBADO"), (st, (c.get("data") or {}).get("estado")))
    r.check("aprobado ya no se edita", 400, guardar(est1)[0])


def _bitacora(r, emp2, sup, est1):
    guardar = lambda semana, actividades="Avancé el módulo de reportes": llamar(
        "PUT", "/seguimiento/2/informes", est1, {"semana": semana, "actividades": actividades, "aprendizajes": "JPA"})

    r.seccion("Bitácora semanal")
    r.check("semana que aún no empieza", 400, guardar("2099-01-05")[0])
    r.check("semana anterior a la práctica", 400, guardar("2026-07-01")[0])
    st, c = guardar("2026-09-30")
    inf = c.get("data") or {}
    r.check("se guarda con el lunes de esa semana", (200, "2026-09-28", "2026-10-04"), (st, inf.get("semanaInicio"), inf.get("semanaFin")))
    st, c = guardar("2026-10-02", "Corregido")
    r.check("la misma semana se actualiza (no se duplica)", (200, inf.get("id"), "1"),
            (st, (c.get("data") or {}).get("id"), sql("SELECT COUNT(*) FROM informes_semanales WHERE solicitud_id = 2")))
    r.check("el supervisor recibe el aviso", 1, len(_notificaciones(sup, "Informe semanal por revisar")))
    r.check("y lo ve en su bandeja", [inf.get("id")], [i["id"] for i in llamar("GET", "/seguimiento/informes/por-revisar", sup)[1].get("data") or []])
    revisar = lambda token: llamar("POST", f"/seguimiento/informes/{inf.get('id')}/revision", token, {"comentario": "Buen avance"})
    r.check("otra empresa no lo revisa", 403, revisar(emp2)[0])
    r.check("el estudiante no se lo revisa", 403, revisar(est1)[0])
    st, c = revisar(sup)
    r.check("el supervisor lo revisa con comentario", (200, "REVISADO", "Buen avance"),
            (st, (c.get("data") or {}).get("estado"), (c.get("data") or {}).get("comentario")))
    r.check("revisado ya no se edita", 400, guardar("2026-09-29")[0])
    r.check("ni se elimina", 400, llamar("DELETE", f"/seguimiento/informes/{inf.get('id')}", est1)[0])


def _finalizacion_y_constancia(r, coord, emp1, emp2, est1, est2, est3):
    r.seccion("Finalización y constancia")
    r.check("con las horas aprobadas, la empresa finaliza", 200, llamar("PATCH", "/solicitudes/2/estado", emp1, {"estado": "FINALIZADA"})[0])
    st, c = llamar("GET", "/constancias/solicitud/2", est1)
    k = c.get("data") or {}
    r.check("constancia emitida con 54 horas y válida", (200, 54, True), (st, k.get("horasAprobadas"), k.get("valida")))
    r.check("código con formato XXXX-XXXX-XXXX", True, bool(re.fullmatch(r"[2-9A-Z]{4}-[2-9A-Z]{4}-[2-9A-Z]{4}", k.get("codigo") or "")))
    r.check("el estudiante recibe el aviso", 1, len(_notificaciones(est1, "Tu constancia de prácticas está lista")))
    st, contenido, tipo = descargar("/constancias/solicitud/2/pdf", est1)
    r.check("PDF descargable", (200, True, "application/pdf"), (st, contenido[:5] == b"%PDF-", tipo))
    r.check("la empresa también lo descarga", 200, descargar("/constancias/solicitud/2/pdf", emp1)[0])
    r.check("otra empresa no", 403, descargar("/constancias/solicitud/2/pdf", emp2)[0])
    r.check("otro estudiante no", 403, descargar("/constancias/solicitud/2/pdf", est2)[0])
    r.check("práctica sin finalizar: aún no hay constancia", 404, llamar("GET", "/constancias/solicitud/1", est3)[0])

    r.seccion("Verificación pública (sin sesión)")
    st, c = llamar("GET", f"/public/constancias/{k.get('codigo')}")
    pub = c.get("data") or {}
    r.check("válida, con los datos mínimos", (200, True, 54), (st, pub.get("valida"), pub.get("horasAprobadas")))
    r.check("no expone ids, carrera ni evaluación", [], [x for x in ("id", "solicitudId", "estudianteCarrera", "promedioEvaluacion") if x in pub])
    r.check("en minúsculas también la encuentra", 200, llamar("GET", f"/public/constancias/{(k.get('codigo') or '').lower()}")[0])
    r.check("código inexistente", 404, llamar("GET", "/public/constancias/AAAA-BBBB-CCCC")[0])

    r.seccion("Evaluación de la empresa: criterios de 1 a 5")
    base = {"solicitudId": 2, "tipo": "EMPRESA_A_ESTUDIANTE", "comentario": "Muy bien"}
    todos = {"puntualidad": 4, "responsabilidad": 4, "trabajoEquipo": 4, "conocimientos": 4, "comunicacion": 4}
    r.check("una nota 0", 400, llamar("POST", "/evaluaciones", emp1, {**base, "puntajes": {**todos, "puntualidad": 0}})[0])
    r.check("una nota 9", 400, llamar("POST", "/evaluaciones", emp1, {**base, "puntajes": {**todos, "comunicacion": 9}})[0])
    r.check("falta un criterio", 400, llamar("POST", "/evaluaciones", emp1, {**base, "puntajes": {"puntualidad": 4}})[0])
    r.check("evaluación válida", 200, llamar("POST", "/evaluaciones", emp1, {**base, "puntajes": todos})[0])
    r.check("su promedio pasa a la constancia", 4.0, float((llamar("GET", "/constancias/solicitud/2", est1)[1].get("data") or {}).get("promedioEvaluacion") or 0))

    r.seccion("Prácticas finalizadas antes de esta función")
    st, c = llamar("GET", "/constancias/solicitud/3", est2)
    r.check("la constancia se emite al pedirla", (200, 48), (st, (c.get("data") or {}).get("horasAprobadas")))

    r.seccion("Anulación")
    r.check("la empresa no anula", 403, llamar("PATCH", "/constancias/solicitud/2/anular", emp1, {"motivo": "x"})[0])
    r.check("sin motivo", 400, llamar("PATCH", "/constancias/solicitud/2/anular", coord, {})[0])
    r.check("la coordinación la anula", 200, llamar("PATCH", "/constancias/solicitud/2/anular", coord, {"motivo": "Error en las fechas"})[0])
    r.check("la verificación pública la muestra anulada", False, (llamar("GET", f"/public/constancias/{k.get('codigo')}")[1].get("data") or {}).get("valida"))
    r.check("ya no se descarga el PDF", 400, descargar("/constancias/solicitud/2/pdf", est1)[0])


def _solicitudes(r, coord, est2, est3):
    nueva = lambda token, **cambios: llamar("POST", "/solicitudes", token, {
        "convenioId": 1, "fechaInicio": "2026-11-01", "fechaFin": "2027-02-01", "descripcion": "Prácticas de desarrollo", **cambios})

    r.seccion("Solicitudes: reglas al postular")
    r.check("ya tiene una práctica pendiente", 400, nueva(est3)[0])
    r.check("fin antes del inicio", 400, nueva(est2, fechaFin="2026-10-01")[0])
    r.check("termina después del vencimiento del convenio", 400, nueva(est2, convenioId=2, fechaFin="2026-12-01")[0])
    st, c = nueva(est2)
    sol = c.get("data") or {}
    r.check("postulación válida", (200, "PENDIENTE"), (st, sol.get("estado")))
    r.check("la coordinación recibe el aviso", True, bool(_notificaciones(coord, "Nueva solicitud de práctica")))
    r.check("una segunda postulación se rechaza", 400, nueva(est2)[0])
    r.check("rechazar sin motivo", 400, llamar("PATCH", f"/solicitudes/{sol.get('id')}/estado", coord, {"estado": "RECHAZADA"})[0])
    st, c = llamar("PATCH", f"/solicitudes/{sol.get('id')}/estado", coord, {"estado": "RECHAZADA", "motivo": "Faltan prerrequisitos"})
    r.check("rechazar con motivo: queda registrado", (200, "Faltan prerrequisitos"), (st, (c.get("data") or {}).get("motivoEstado")))

    r.seccion("Convenios")
    st, c = llamar("DELETE", "/convenios/1", coord)
    r.check("un convenio con prácticas no se elimina (se desactiva)", 400, st, c.get("message"))
