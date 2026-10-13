"""Matriz de permisos por rol y propiedad de recursos (punto 2)."""
import json

from comun import ids, llamar, login, sql

NOMBRE = "permisos"


def ejecutar(r):
    coord, u_coord, _, _ = login("coordinador@edutrack.com", "admin123")
    emp1, _, _, _ = login("empresa1@test.com", "empresa123")
    emp2, _, _, _ = login("empresa2@test.com", "empresa123")
    est1, u_est1, _, _ = login("estudiante1@test.com", "estudiante123")
    est2, _, _, _ = login("estudiante2@test.com", "estudiante123")
    est3, _, _, _ = login("estudiante3@test.com", "estudiante123")

    r.seccion("Lectura de solicitudes")
    r.check("GET /solicitudes coordinador", 200, llamar("GET", "/solicitudes", coord)[0])
    r.check("GET /solicitudes estudiante", 403, llamar("GET", "/solicitudes", est1)[0])
    r.check("GET /solicitudes empresa", 403, llamar("GET", "/solicitudes", emp1)[0])
    r.check("mis-solicitudes estudiante1", [2], ids(est1, "/solicitudes/mis-solicitudes"))
    r.check("mis-solicitudes estudiante3", [1, 4], ids(est3, "/solicitudes/mis-solicitudes"))
    r.check("mis-solicitudes empresa1 (las de su empresa)", [1, 2], ids(emp1, "/solicitudes/mis-solicitudes"))
    r.check("mis-solicitudes empresa2", [3, 4, 5], ids(emp2, "/solicitudes/mis-solicitudes"))
    r.check("mis-solicitudes coordinador (todas)", [1, 2, 3, 4, 5], ids(coord, "/solicitudes/mis-solicitudes"))

    r.seccion("Horas, documentos y evaluaciones (lectura por propiedad)")
    for nombre, t, esperado in [("estudiante1 (dueño)", est1, 200), ("empresa1 (su empresa)", emp1, 200),
                                ("coordinador", coord, 200), ("estudiante2 (ajeno)", est2, 403),
                                ("empresa2 (ajena)", emp2, 403)]:
        r.check(f"GET /horas/solicitud/2 {nombre}", esperado, llamar("GET", "/horas/solicitud/2", t)[0])
    r.check("GET /documentos/solicitud/2 estudiante2 (ajeno)", 403, llamar("GET", "/documentos/solicitud/2", est2)[0])
    r.check("GET /documentos/solicitud/2 estudiante1", 200, llamar("GET", "/documentos/solicitud/2", est1)[0])
    r.check("GET /evaluaciones/solicitud/3 empresa2", 200, llamar("GET", "/evaluaciones/solicitud/3", emp2)[0])
    r.check("GET /evaluaciones/solicitud/3 empresa1 (ajena)", 403, llamar("GET", "/evaluaciones/solicitud/3", emp1)[0])

    r.seccion("Convenios y empresas")
    r.check("GET /convenios coordinador", [1, 2], ids(coord, "/convenios"))
    r.check("GET /convenios empresa1 (solo los suyos)", [1], ids(emp1, "/convenios"))
    r.check("GET /convenios estudiante (activos)", [1, 2], ids(est1, "/convenios"))
    r.check("GET /convenios/2 empresa1 (ajeno)", 403, llamar("GET", "/convenios/2", emp1)[0])
    # Cuerpo válido: así se prueba la autorización y no la validación (que responde 400 antes)
    r.check("POST /convenios estudiante", 403, llamar("POST", "/convenios", est1, {
        "empresaId": 1, "descripcion": "x", "fechaInicio": "2026-01-01", "fechaFin": "2027-01-01"})[0])
    r.check("PATCH /convenios/1/toggle empresa", 403, llamar("PATCH", "/convenios/1/toggle", emp1)[0])
    r.check("GET /empresas estudiante", 200, llamar("GET", "/empresas", est1)[0])
    r.check("GET /empresas/mi-empresa empresa1", 200, llamar("GET", "/empresas/mi-empresa", emp1)[0])
    r.check("GET /empresas/mi-empresa estudiante", 403, llamar("GET", "/empresas/mi-empresa", est1)[0])
    r.check("POST /empresas empresa", 403, llamar("POST", "/empresas", emp1, {"nombre": "x"})[0])

    r.seccion("Usuarios, reportes, auditoría y asistente")
    for ruta in ["/usuarios", "/usuarios/rol/ESTUDIANTE", "/reportes/kpis", "/auditoria"]:
        r.check(f"GET {ruta} estudiante", 403, llamar("GET", ruta, est1)[0])
        r.check(f"GET {ruta} empresa", 403, llamar("GET", ruta, emp1)[0])
        r.check(f"GET {ruta} coordinador", 200, llamar("GET", ruta, coord)[0])
    r.check("POST /asistente/chat empresa", 403, llamar("POST", "/asistente/chat", emp1, {"mensaje": "hola"})[0])

    r.seccion("Fuga de contraseñas")
    for ruta in ["/empresas", "/convenios", "/notificaciones", "/solicitudes"]:
        texto = json.dumps(llamar("GET", ruta, coord)[1])
        r.check(f"GET {ruta} sin hash de contraseña", False, '"password"' in texto or "$2a$" in texto)

    r.seccion("Transiciones de estado")
    r.check("estudiante intenta aprobar", 403, llamar("PATCH", "/solicitudes/1/estado", est1, {"estado": "APROBADA"})[0])
    r.check("empresa intenta aprobar PENDIENTE", 400, llamar("PATCH", "/solicitudes/1/estado", emp1, {"estado": "APROBADA"})[0])
    r.check("empresa2 finaliza solicitud de empresa1", 403, llamar("PATCH", "/solicitudes/2/estado", emp2, {"estado": "FINALIZADA"})[0])
    st, cuerpo = llamar("PATCH", "/solicitudes/2/estado", emp1, {"estado": "FINALIZADA"})
    r.check("empresa1 finaliza sin horas suficientes", 400, st, cuerpo.get("message"))
    r.check("coordinador reabre FINALIZADA", 400, llamar("PATCH", "/solicitudes/3/estado", coord, {"estado": "APROBADA"})[0])
    r.check("estado inválido", 400, llamar("PATCH", "/solicitudes/1/estado", coord, {"estado": "INVENTADO"})[0])
    r.check("coordinador cancela EN_CURSO", 200, llamar("PATCH", "/solicitudes/2/estado", coord, {"estado": "CANCELADA", "motivo": "Prueba de permisos"})[0])
    r.check("coordinador aprueba PENDIENTE", 200, llamar("PATCH", "/solicitudes/1/estado", coord, {"estado": "APROBADA"})[0])
    # La notificación se guarda en el hilo de la petición: con la institución correcta (no la pierde el envío asíncrono)
    notif = sql("SELECT n.institucion_id FROM notificaciones n JOIN usuarios u ON u.id = n.usuario_id "
                "WHERE u.email = 'estudiante3@test.com' AND n.mensaje LIKE '%APROBADA%' ORDER BY n.id DESC LIMIT 1")
    r.check("el estudiante recibe la notificación en su institución", "1", notif)
    r.check("empresa1 rechaza APROBADA de su empresa", 200, llamar("PATCH", "/solicitudes/1/estado", emp1, {"estado": "RECHAZADA", "motivo": "Prueba de permisos"})[0])

    r.seccion("Escrituras por propiedad (solicitud 3, FINALIZADA)")
    horas = {"solicitudId": 3, "fecha": "2026-10-01", "horas": 1, "descripcion": "x"}
    r.check("empresa registra horas", 403, llamar("POST", "/horas", emp1, horas)[0])
    r.check("estudiante1 registra horas en solicitud ajena", 403, llamar("POST", "/horas", est1, horas)[0])
    _, h = llamar("GET", "/horas/solicitud/3", est2)
    r.check("estudiante1 borra horas ajenas", 403, llamar("DELETE", f"/horas/{(h.get('data') or [{}])[0].get('id')}", est1)[0])
    _, d = llamar("GET", "/documentos/solicitud/3", est2)
    r.check("estudiante1 borra documento ajeno", 403, llamar("DELETE", f"/documentos/{(d.get('data') or [{}])[0].get('id')}", est1)[0])
    ev = {"solicitudId": 3, "puntajes": {"puntualidad": 5}, "comentario": "x", "tipo": "EMPRESA_A_ESTUDIANTE"}
    r.check("empresa1 evalúa práctica de empresa2", 403, llamar("POST", "/evaluaciones", emp1, ev)[0])
    r.check("coordinador crea evaluación", 403, llamar("POST", "/evaluaciones", coord, ev)[0])
    r.check("estudiante evalúa en nombre de la empresa", 403, llamar("POST", "/evaluaciones", est2, ev)[0])

    r.seccion("Cuentas y notificaciones")
    r.check("estudiante edita perfil del coordinador", 403, llamar("PUT", f"/usuarios/{u_coord.get('id')}", est1, {"nombre": "Hack"})[0])
    _, perfil = llamar("GET", "/usuarios/perfil", est1)
    yo = perfil.get("data") or {}
    r.check("estudiante edita su propio perfil", 200, llamar("PUT", f"/usuarios/{u_est1.get('id')}", est1,
            {k: yo.get(k) for k in ["nombre", "carrera", "ciclo", "ruc", "sector"]})[0])
    notif_ajena = sql(f"SELECT id FROM notificaciones WHERE usuario_id = {u_coord.get('id')} LIMIT 1")
    r.check("estudiante marca notificación ajena", 403, llamar("PATCH", f"/notificaciones/{notif_ajena}/leer", est1)[0])
    st, cuerpo = llamar("POST", "/auth/register", cuerpo={
        "nombre": "X", "email": "nuevo.coord@test.com", "password": "Segura123!", "rol": "COORDINADOR"})
    r.check("registro público como COORDINADOR", 400, st, cuerpo.get("message"))
