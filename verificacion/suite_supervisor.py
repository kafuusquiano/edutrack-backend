"""Empresa multiusuario y supervisores (punto 6a): invitación, asignación, permisos y desactivación."""
from comun import codigo_invitacion, ids, llamar, login

NOMBRE = "supervisor"
EMAIL_SUP = "sup.prueba@test.com"


def ejecutar(r):
    coord, _, _, _ = login("coordinador@edutrack.com", "admin123")
    emp1, _, _, _ = login("empresa1@test.com", "empresa123")
    emp2, _, _, _ = login("empresa2@test.com", "empresa123")
    _, u_est1, _, _ = login("estudiante1@test.com", "estudiante123")

    r.seccion("Empresa ↔ usuario (migración V4)")
    r.check("empresa1 ve su empresa", 200, llamar("GET", "/empresas/mi-empresa", emp1)[0])
    r.check("empresa1 ve sus solicitudes", [1, 2], ids(emp1, "/solicitudes/mis-solicitudes"))

    r.seccion("Invitación")
    st, cuerpo = llamar("POST", "/empresas/mi-empresa/supervisores", emp1, {"nombre": "Sup Prueba", "email": EMAIL_SUP})
    sup = cuerpo.get("data") or {}
    r.check("empresa1 invita supervisor (queda pendiente)", (200, True), (st, sup.get("pendiente")))
    r.check("invitar un email ya registrado", 400, llamar("POST", "/empresas/mi-empresa/supervisores", emp1,
            {"nombre": "X", "email": "estudiante1@test.com"})[0])
    r.check("coordinador invita supervisor", 403, llamar("POST", "/empresas/mi-empresa/supervisores", coord,
            {"nombre": "X", "email": "x@test.com"})[0])
    r.check("login antes de activar", 400, login(EMAIL_SUP, "cualquiera")[2])
    codigo = codigo_invitacion(EMAIL_SUP)
    incorrecto = "000000" if codigo != "000000" else "111111"
    r.check("activar con código incorrecto", 400, llamar("POST", "/auth/activar-invitacion",
            cuerpo={"email": EMAIL_SUP, "codigo": incorrecto, "password": "Super123!"})[0])
    r.check("activar con código correcto", 200, llamar("POST", "/auth/activar-invitacion",
            cuerpo={"email": EMAIL_SUP, "codigo": codigo, "password": "Super123!"})[0])
    r.check("activar dos veces", 400, llamar("POST", "/auth/activar-invitacion",
            cuerpo={"email": EMAIL_SUP, "codigo": codigo, "password": "Otra1234!"})[0])
    t_sup, _, st, _ = login(EMAIL_SUP, "Super123!")
    r.check("login del supervisor activado", 200, st)

    r.seccion("Supervisor sin asignación")
    r.check("mis-solicitudes vacías", [], ids(t_sup, "/solicitudes/mis-solicitudes"))
    r.check("horas de práctica no asignada", 403, llamar("GET", "/horas/solicitud/2", t_sup)[0])
    r.check("todas las solicitudes", 403, llamar("GET", "/solicitudes", t_sup)[0])
    r.check("mi-empresa (solo el administrador de la empresa)", 403, llamar("GET", "/empresas/mi-empresa", t_sup)[0])
    r.check("usuarios / reportes", (403, 403), (llamar("GET", "/usuarios", t_sup)[0], llamar("GET", "/reportes/kpis", t_sup)[0]))

    r.seccion("Asignación")
    r.check("empresa2 asigna en práctica de empresa1", 403, llamar("PATCH", "/solicitudes/2/supervisor", emp2, {"supervisorId": sup.get("id")})[0])
    r.check("supervisor se autoasigna", 403, llamar("PATCH", "/solicitudes/2/supervisor", t_sup, {"supervisorId": sup.get("id")})[0])
    r.check("empresa1 asigna un estudiante como supervisor", 400, llamar("PATCH", "/solicitudes/2/supervisor", emp1, {"supervisorId": u_est1.get("id")})[0])
    st, cuerpo = llamar("PATCH", "/solicitudes/2/supervisor", emp1, {"supervisorId": sup.get("id")})
    r.check("empresa1 asigna su supervisor", 200, st, f"supervisor={(cuerpo.get('data') or {}).get('supervisor')}")
    r.check("supervisor ve la asignada", [2], ids(t_sup, "/solicitudes/mis-solicitudes"))
    r.check("supervisor ve sus horas", 200, llamar("GET", "/horas/solicitud/2", t_sup)[0])
    r.check("supervisor ve práctica no asignada (3)", 403, llamar("GET", "/horas/solicitud/3", t_sup)[0])
    st, cuerpo = llamar("PATCH", "/solicitudes/2/estado", t_sup, {"estado": "FINALIZADA"})
    r.check("supervisor finaliza sin horas suficientes", 400, st, cuerpo.get("message"))

    r.seccion("Transiciones del supervisor (solicitud 1)")
    llamar("PATCH", "/solicitudes/1/estado", coord, {"estado": "APROBADA"})
    llamar("PATCH", "/solicitudes/1/supervisor", emp1, {"supervisorId": sup.get("id")})
    r.check("supervisor rechaza", 400, llamar("PATCH", "/solicitudes/1/estado", t_sup, {"estado": "RECHAZADA"})[0])
    r.check("supervisor inicia práctica asignada", 200, llamar("PATCH", "/solicitudes/1/estado", t_sup, {"estado": "EN_CURSO"})[0])

    r.seccion("Desactivación")
    st, cuerpo = llamar("PATCH", f"/empresas/mi-empresa/supervisores/{sup.get('id')}/activo", emp1)
    r.check("empresa1 desactiva al supervisor", (200, False), (st, (cuerpo.get("data") or {}).get("activo")))
    r.check("su token vigente pierde acceso", 401, llamar("GET", "/solicitudes/mis-solicitudes", t_sup)[0])
    _, _, st, mensaje = login(EMAIL_SUP, "Super123!")
    r.check("login del desactivado", 400, st, mensaje)
    r.check("empresa2 desactiva supervisor ajeno", 404, llamar("PATCH", f"/empresas/mi-empresa/supervisores/{sup.get('id')}/activo", emp2)[0])
