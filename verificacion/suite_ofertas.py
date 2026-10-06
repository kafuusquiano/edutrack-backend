"""Ofertas de prácticas, calendario, reportes (riesgo con motivo, por carrera y por empresa) y encuesta de satisfacción."""
import random
from datetime import date, timedelta

from comun import descargar, llamar, login, sql

NOMBRE = "ofertas"


def _ofertas(token):
    st, c = llamar("GET", "/ofertas", token)
    return {o["id"]: o for o in c.get("data") or []} if st == 200 else st


def ejecutar(r):
    hoy = date.today()
    coord, _, _, _ = login("coordinador@edutrack.com", "admin123")
    emp1, _, _, _ = login("empresa1@test.com", "empresa123")
    emp2, _, _, _ = login("empresa2@test.com", "empresa123")
    est1, _, _, _ = login("estudiante1@test.com", "estudiante123")
    est2, u_est2, _, _ = login("estudiante2@test.com", "estudiante123")   # Ingeniería de Software, sin práctica activa
    est3, _, _, _ = login("estudiante3@test.com", "estudiante123")        # Ingeniería de Computación, 1 pendiente en Tech
    base = {"titulo": "Practicante de backend", "descripcion": "Desarrollo de APIs con Spring Boot", "requisitos": "Java básico",
            "area": "Tecnología", "modalidad": "HIBRIDA", "vacantes": 2,
            "carreras": ["Ingeniería de Software", "Ingeniería de Computación"],
            "fechaInicio": str(hoy + timedelta(days=30)), "fechaFin": str(hoy + timedelta(days=120)),
            "cierrePostulacion": str(hoy + timedelta(days=15))}

    r.seccion("Ofertas: publicar")
    r.check("un estudiante no publica", 403, llamar("POST", "/ofertas", est1, base)[0])
    r.check("cierre en el pasado", 400, llamar("POST", "/ofertas", emp1, {**base, "cierrePostulacion": str(hoy - timedelta(days=1))})[0])
    r.check("cierre después del inicio", 400, llamar("POST", "/ofertas", emp1, {**base, "cierrePostulacion": str(hoy + timedelta(days=40))})[0])
    r.check("sin convenio que cubra la práctica (Innovatek vence pronto)", 400, llamar("POST", "/ofertas", emp2, base)[0])
    st, c = llamar("POST", "/ofertas", emp1, base)
    oferta = c.get("data") or {}
    r.check("la empresa con convenio vigente publica", (200, "ABIERTA", True), (st, oferta.get("estado"), oferta.get("admitePostulaciones")))
    r.check("se avisa a los estudiantes de las carreras destino", ("1", "1", "0"), (
        sql(f"SELECT COUNT(*) FROM notificaciones WHERE enlace = 'ofertas?oferta={oferta.get('id')}' AND usuario_id = {u_est2['id']}"),
        sql(f"SELECT COUNT(*) FROM notificaciones n JOIN usuarios u ON u.id = n.usuario_id WHERE n.enlace = 'ofertas?oferta={oferta.get('id')}' AND u.email = 'estudiante3@test.com'"),
        sql(f"SELECT COUNT(*) FROM notificaciones n JOIN usuarios u ON u.id = n.usuario_id WHERE n.enlace = 'ofertas?oferta={oferta.get('id')}' AND u.email = 'estudiante1@test.com'")))
    r.check("estudiante de otra carrera (Sistemas) no la ve", False, oferta.get("id") in _ofertas(est1))
    r.check("estudiante de Software sí", True, oferta.get("id") in _ofertas(est2))

    r.seccion("Ofertas: postular")
    r.check("postular a una oferta de otra carrera", 400, llamar("POST", f"/ofertas/{oferta.get('id')}/postular", est1, {})[0])
    r.check("ya tiene postulación pendiente en esa empresa", 400, llamar("POST", f"/ofertas/{oferta.get('id')}/postular", est3, {})[0])
    st, c = llamar("POST", f"/ofertas/{oferta.get('id')}/postular", est2, {"mensaje": "Me interesa mucho el backend"})
    sol = c.get("data") or {}
    r.check("estudiante2 postula: queda PENDIENTE y ligada a la oferta", (200, "PENDIENTE", oferta.get("id")),
            (st, sol.get("estado"), sol.get("ofertaId")))
    r.check("no puede postular dos veces", 400, llamar("POST", f"/ofertas/{oferta.get('id')}/postular", est2, {})[0])
    r.check("la empresa ve 1 postulante", 1, (_ofertas(emp1).get(oferta.get("id")) or {}).get("postulantes"))
    r.check("y su lista de postulantes", [sol.get("id")], [p["id"] for p in llamar("GET", f"/ofertas/{oferta.get('id')}/postulantes", emp1)[1].get("data") or []])
    r.check("otra empresa no ve los postulantes", 403, llamar("GET", f"/ofertas/{oferta.get('id')}/postulantes", emp2)[0])
    r.check("la empresa recibe el aviso", "1", sql(f"SELECT COUNT(*) FROM notificaciones WHERE titulo = 'Nuevo postulante' AND enlace = 'ofertas?oferta={oferta.get('id')}'"))

    r.seccion("Postulaciones: hasta 3 pendientes; al iniciar una práctica se cierran las demás")
    sql("UPDATE convenios SET fecha_fin = '2027-12-31', estado = 'VIGENTE' WHERE id = 2")   # Innovatek vigente para la prueba
    st, c = llamar("POST", "/solicitudes", est2, {"convenioId": 2, "fechaInicio": str(hoy + timedelta(days=20)),
                                                  "fechaFin": str(hoy + timedelta(days=90)), "descripcion": "Directa"})
    directa = c.get("data") or {}
    r.check("una segunda postulación en otra empresa sí se permite", 200, st, c.get("message"))
    llamar("PATCH", f"/solicitudes/{sol.get('id')}/estado", coord, {"estado": "APROBADA"})
    llamar("PATCH", f"/solicitudes/{sol.get('id')}/estado", emp1, {"estado": "EN_CURSO"})
    fila = sql(f"SELECT estado, motivo_estado FROM solicitudes WHERE id = {directa.get('id')}").split("\t")
    r.check("al iniciar la práctica, la otra postulación se cierra con motivo", ("RECHAZADA", True),
            (fila[0], "inició su práctica" in (fila[1] if len(fila) > 1 else "")))

    r.seccion("Ofertas: cerrar")
    r.check("otra empresa no la cierra", 403, llamar("PATCH", f"/ofertas/{oferta.get('id')}/cerrar", emp2)[0])
    st, c = llamar("PATCH", f"/ofertas/{oferta.get('id')}/cerrar", coord)
    r.check("la coordinación la retira", (200, "CERRADA"), (st, (c.get("data") or {}).get("estado")))
    r.check("ya no aparece a los estudiantes", False, oferta.get("id") in _ofertas(est2))

    r.seccion("Calendario")
    desde, hasta = str(hoy - timedelta(days=10)), str(hoy + timedelta(days=100))
    st, c = llamar("GET", f"/calendario?desde={desde}&hasta={hasta}", est1)
    tipos = {e["tipo"] for e in c.get("data") or []}
    r.check("el estudiante ve el fin de su práctica e informes pendientes", (200, True, True),
            (st, "PRACTICA_FIN" in tipos, "INFORME" in tipos))
    st, c = llamar("GET", f"/calendario?desde={desde}&hasta={hasta}", coord)
    r.check("la coordinación ve fines de práctica", (200, True), (st, "PRACTICA_FIN" in {e["tipo"] for e in c.get("data") or []}))
    r.check("rango demasiado largo", 400, llamar("GET", f"/calendario?desde={hoy}&hasta={hoy + timedelta(days=400)}", est1)[0])
    r.check("fechas mal formadas", 400, llamar("GET", "/calendario?desde=ayer&hasta=hoy", est1)[0])

    r.seccion("Encuesta de satisfacción (NPS)")
    base_eval = {"solicitudId": 3, "tipo": "ESTUDIANTE_A_EMPRESA", "comentario": "Buena experiencia",
                 "puntajes": {"puntualidad": 5, "responsabilidad": 5, "trabajoEquipo": 4, "conocimientos": 4, "comunicacion": 5}}
    # La evaluación existente se aparta en una tabla de respaldo y se repone al final (la restauración general
    # solo borra filas nuevas: no recrea las eliminadas)
    sql("DROP TABLE IF EXISTS _respaldo_eval; CREATE TABLE _respaldo_eval AS SELECT * FROM evaluaciones "
        "WHERE solicitud_id = 3 AND tipo = 'ESTUDIANTE_A_EMPRESA'; "
        "DELETE FROM evaluaciones WHERE solicitud_id = 3 AND tipo = 'ESTUDIANTE_A_EMPRESA'")
    try:
        r.check("recomendación fuera de rango", 400, llamar("POST", "/evaluaciones", est2, {**base_eval, "recomendaria": 11})[0])
        st, c = llamar("POST", "/evaluaciones", est2, {**base_eval, "recomendaria": 9})
        r.check("evaluación con recomendación 9", (200, 9), (st, (c.get("data") or {}).get("recomendaria")))
        _reportes(r, coord, est1)
    finally:
        sql("DELETE FROM evaluaciones WHERE solicitud_id = 3 AND tipo = 'ESTUDIANTE_A_EMPRESA'; "
            "INSERT INTO evaluaciones SELECT * FROM _respaldo_eval; DROP TABLE _respaldo_eval")


def _reportes(r, coord, est1):
    r.seccion("Reportes")
    r.check("un estudiante no ve reportes", 403, llamar("GET", "/reportes/por-empresa", est1)[0])
    empresas = {e["empresa"]: e for e in llamar("GET", "/reportes/por-empresa", coord)[1].get("data") or []}
    inno = empresas.get("Innovatek Peru SRL", {})
    r.check("NPS de Innovatek: 1 promotor de 1 respuesta = 100", (1, 100), (inno.get("respuestasEncuesta"), inno.get("nps")))
    carreras = {c["carrera"]: c for c in llamar("GET", "/reportes/por-carrera", coord)[1].get("data") or []}
    r.check("resumen por carrera", True, "Ingeniería de Sistemas" in carreras and carreras["Ingeniería de Sistemas"]["estudiantes"] >= 1)
    riesgo = llamar("GET", "/reportes/estudiantes-riesgo", coord)[1].get("data") or []
    r.check("en riesgo, cada uno con sus motivos", True, all(x.get("motivos") and x.get("nivel") for x in riesgo))
    r.check("estudiante1 (37 de 480 h a mitad de su práctica) figura en riesgo", True,
            any(x["nombre"] and x.get("solicitudId") == 2 for x in riesgo))
    st, contenido, tipo = descargar("/reportes/exportar", coord)
    r.check("Excel con las hojas nuevas", (200, True), (st, contenido[:2] == b"PK"))
