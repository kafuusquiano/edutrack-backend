"""Administrador de institución (punto 6b): cuentas, invitaciones, configuración, aislamiento y auditoría."""
from comun import codigo_invitacion, crear_institucion_prueba, llamar, login, sql

NOMBRE = "admin"


def ejecutar(r):
    admin, u_admin, _, _ = login("admin@edutrack.com", "admin123")
    coord, _, _, _ = login("coordinador@edutrack.com", "admin123")
    emp1, _, _, _ = login("empresa1@test.com", "empresa123")
    est1, _, _, _ = login("estudiante1@test.com", "estudiante123")

    r.seccion("Acceso al panel")
    st, cuerpo = llamar("GET", "/admin/usuarios", admin)
    r.check("admin lista las cuentas de su institución", (200, True), (st, len(cuerpo.get("data") or []) >= 7))
    for nombre, token in [("coordinador", coord), ("empresa", emp1), ("estudiante", est1)]:
        r.check(f"{nombre} entra al panel de usuarios", 403, llamar("GET", "/admin/usuarios", token)[0])
    r.check("coordinador cambia la institución", 403, llamar("PUT", "/admin/institucion", coord, {"nombre": "X", "horasRequeridas": 10})[0])

    r.seccion("El admin hereda la coordinación")
    r.check("admin ve todas las solicitudes", 200, llamar("GET", "/solicitudes", admin)[0])
    r.check("admin ve reportes", 200, llamar("GET", "/reportes/kpis", admin)[0])
    r.check("admin aprueba solicitud pendiente", 200, llamar("PATCH", "/solicitudes/1/estado", admin, {"estado": "APROBADA"})[0])

    r.seccion("Invitaciones")
    for rol in ["ESTUDIANTE", "EMPRESA"]:
        r.check(f"invitar {rol} (no permitido)", 400, llamar("POST", "/admin/usuarios/invitar", admin,
                {"nombre": "X", "email": f"x.{rol.lower()}@test.com", "rol": rol})[0])
    r.check("coordinador invita", 403, llamar("POST", "/admin/usuarios/invitar", coord,
            {"nombre": "X", "email": "x3@test.com", "rol": "COORDINADOR"})[0])
    st, cuerpo = llamar("POST", "/admin/usuarios/invitar", admin,
                        {"nombre": "Coord Nuevo", "email": "coord.nuevo@test.com", "rol": "COORDINADOR"})
    nuevo = cuerpo.get("data") or {}
    r.check("admin invita coordinador (queda pendiente)", (200, True), (st, nuevo.get("pendiente")))
    r.check("desactivar una invitación pendiente", 400, llamar("PATCH", f"/admin/usuarios/{nuevo.get('id')}/activo", admin)[0])
    r.check("el coordinador nuevo activa su cuenta", 200, llamar("POST", "/auth/activar-invitacion", cuerpo={
        "email": "coord.nuevo@test.com", "codigo": codigo_invitacion("coord.nuevo@test.com"), "password": "Nuevo123!"})[0])
    t_nuevo, _, st, _ = login("coord.nuevo@test.com", "Nuevo123!")
    r.check("coordinador nuevo inicia sesión y ve solicitudes", (200, 200), (st, llamar("GET", "/solicitudes", t_nuevo)[0]))
    r.check("coordinador nuevo entra al panel admin", 403, llamar("GET", "/admin/usuarios", t_nuevo)[0])

    r.seccion("Activar / desactivar")
    r.check("admin se desactiva a sí mismo", 400, llamar("PATCH", f"/admin/usuarios/{u_admin.get('id')}/activo", admin)[0])
    st, cuerpo = llamar("PATCH", f"/admin/usuarios/{nuevo.get('id')}/activo", admin)
    r.check("admin desactiva al coordinador nuevo", (200, False), (st, (cuerpo.get("data") or {}).get("activo")))
    r.check("su token vigente pierde acceso", 401, llamar("GET", "/solicitudes", t_nuevo)[0])
    detalle = sql("SELECT detalle FROM log_auditoria WHERE accion = 'toggleActivo' ORDER BY id DESC LIMIT 1")
    r.check("queda en auditoría con el id afectado", True, f"(id: {nuevo.get('id')})" in detalle, detalle)

    r.seccion("Configuración de la institución")
    st, cuerpo = llamar("GET", "/admin/institucion", admin)
    r.check("admin ve su institución", (200, "DEMO"), (st, (cuerpo.get("data") or {}).get("codigo")))
    r.check("horas fuera de rango", 400, llamar("PUT", "/admin/institucion", admin, {"nombre": "X", "horasRequeridas": 0})[0])
    st, cuerpo = llamar("PUT", "/admin/institucion", admin, {"nombre": "Instituto Demo Editado", "horasRequeridas": 400})
    r.check("admin cambia nombre y horas", (200, 400), (st, (cuerpo.get("data") or {}).get("horasRequeridas")))
    datos = llamar("GET", "/auth/me", est1)[1].get("data") or {}
    r.check("el estudiante ve los datos nuevos", (400, "Instituto Demo Editado"),
            (datos.get("horasRequeridas"), datos.get("institucionNombre")))

    r.seccion("Aislamiento entre administradores")
    crear_institucion_prueba("admin.prueba@test.com", "Admin Prueba", "ADMIN_INSTITUCION")
    admin2, _, _, _ = login("admin.prueba@test.com", "admin123")
    st, cuerpo = llamar("GET", "/admin/usuarios", admin2)
    r.check("admin de PRUEBA solo ve su cuenta", (200, 1), (st, len(cuerpo.get("data") or [])))
    r.check("admin de PRUEBA desactiva un usuario de DEMO", 404, llamar("PATCH", f"/admin/usuarios/{u_admin.get('id')}/activo", admin2)[0])
    r.check("admin de PRUEBA ve solo su institución", "PRUEBA", (llamar("GET", "/admin/institucion", admin2)[1].get("data") or {}).get("codigo"))
