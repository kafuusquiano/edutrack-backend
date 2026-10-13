"""Panel de plataforma (alta y suspensión de instituciones) y derechos ARCO (exportar datos, eliminar cuenta).

Usa la cuenta de plataforma que crea el backend en local (plataforma@edutrack.com) y la cuenta real de
Cloudinary del .env para comprobar que el CV de una cuenta eliminada se borra de verdad.
"""
import json
import random
import urllib.request

from comun import (API, IP_EJECUCION, PDF_MINIMO, codigo_invitacion, existe_en_cloudinary, llamar, login, sql, subir)

NOMBRE = "plataforma"
CLAVE = "Prueba123!"


def registrar(cuerpo):
    # IP propia por alta: el límite de 5 registros por IP y hora se comparte con las demás suites
    return llamar("POST", "/auth/register", cuerpo=cuerpo,
                  extra={"X-Forwarded-For": f"198.51.{random.randint(0, 255)}.{random.randint(1, 254)}"})


def _descargar_json(ruta, token):
    req = urllib.request.Request(API + ruta, headers={"Authorization": "Bearer " + token, "X-Forwarded-For": IP_EJECUCION})
    try:
        with urllib.request.urlopen(req) as resp:
            return resp.status, resp.headers.get("Content-Disposition", ""), json.loads(resp.read())
    except urllib.error.HTTPError as e:
        return e.code, "", {}


def ejecutar(r):
    sufijo = random.randint(10_000, 99_999)
    plat, u_plat, st, _ = login("plataforma@edutrack.com", "Plataforma123!")
    r.check("la cuenta de plataforma inicia sesión", (200, "PLATAFORMA"), (st, u_plat.get("rol")))
    coord, _, _, _ = login("coordinador@edutrack.com", "admin123")
    _panel(r, plat, coord, sufijo)
    _arco(r, plat, sufijo)


def _panel(r, plat, coord, sufijo):
    r.seccion("Plataforma: lo que puede y no puede ver")
    st, c = llamar("GET", "/plataforma/instituciones", plat)
    lista = c.get("data") or []
    demo = next((i for i in lista if i["codigo"] == "DEMO"), {})
    r.check("lista las instituciones clientes (sin la interna)", (200, True, False),
            (st, bool(demo), any(i["codigo"] == "EDUTRACK-PLATAFORMA" for i in lista)))
    r.check("con cifras de uso de DEMO", (4, True), (demo.get("usuariosPorRol", {}).get("ESTUDIANTE"), bool(demo.get("practicasPorEstado"))))
    r.check("resumen global", 200, llamar("GET", "/plataforma/resumen", plat)[0])
    r.check("un coordinador no entra al panel", 403, llamar("GET", "/plataforma/instituciones", coord)[0])
    for ruta in ["/solicitudes", "/usuarios", "/cv/talento", "/conversaciones", "/documentos/solicitud/2", "/reportes/kpis"]:
        r.check(f"la plataforma no accede a {ruta}", 403, llamar("GET", ruta, plat)[0])
    r.check("pero sí a su propia cuenta", 200, llamar("GET", "/auth/me", plat)[0])
    st, _ = registrar(cuerpo={"nombre": "X", "email": f"x{sufijo}@test.com", "password": CLAVE,
                                                     "rol": "ESTUDIANTE", "codigoInstitucion": "EDUTRACK-PLATAFORMA"})
    r.check("nadie se registra en la institución interna", 400, st)

    r.seccion("Plataforma: alta de una institución")
    codigo = f"PRUEBA-{sufijo}"
    email_admin = f"admin.{sufijo}@test.com"
    base = {"nombre": "Universidad Prueba", "codigo": codigo, "horasRequeridas": 300,
            "adminNombre": "Ana Admin", "adminEmail": email_admin, "contactoEmail": f"contacto.{sufijo}@test.com"}
    crear = lambda **c: llamar("POST", "/plataforma/instituciones", plat, {**base, **c})
    r.check("sin administrador", 400, crear(adminEmail=None)[0])
    r.check("código ya usado", 400, crear(codigo="DEMO")[0])
    r.check("código con caracteres no válidos", 400, crear(codigo="UNA INST")[0])
    r.check("administrador con un correo ya registrado", 400, crear(adminEmail="coordinador@edutrack.com")[0])
    st, c = crear()
    inst = c.get("data") or {}
    r.check("institución creada con su administrador pendiente", (200, codigo, [True]),
            (st, inst.get("codigo"), [a["pendiente"] for a in inst.get("administradores") or []]))

    llamar("POST", "/auth/activar-invitacion", cuerpo={"email": email_admin, "codigo": codigo_invitacion(email_admin), "password": CLAVE})
    admin, u_admin, st, _ = login(email_admin, CLAVE)
    r.check("el administrador activa su cuenta y entra", (200, "ADMIN_INSTITUCION", "Universidad Prueba"),
            (st, u_admin.get("rol"), u_admin.get("institucionNombre")))
    r.check("solo ve su institución", [email_admin], [u["email"] for u in llamar("GET", "/admin/usuarios", admin)[1].get("data") or []])
    st, _ = registrar(cuerpo={"nombre": "Est Nuevo", "email": f"est.{sufijo}@test.com", "password": CLAVE,
                                                     "rol": "ESTUDIANTE", "carrera": "Derecho", "codigoInstitucion": codigo})
    r.check("los estudiantes se registran con su código", 200, st)
    admin_id = (inst.get("administradores") or [{}])[0].get("id")
    r.check("reenviar la invitación de un administrador ya activo", 400,
            llamar("POST", f"/plataforma/administradores/{admin_id}/reenviar", plat)[0])
    st, c = llamar("PUT", f"/plataforma/instituciones/{inst.get('id')}", plat, {"nombre": "Universidad Prueba S.A.", "horasRequeridas": 320})
    r.check("editar nombre y horas", (200, "Universidad Prueba S.A.", 320), (st, (c.get("data") or {}).get("nombre"), (c.get("data") or {}).get("horasRequeridas")))

    r.seccion("Plataforma: suspensión")
    r.check("suspender", (200, False), (lambda x: (x[0], (x[1].get("data") or {}).get("activa")))(
        llamar("PATCH", f"/plataforma/instituciones/{inst.get('id')}/estado", plat, {"activa": False})))
    r.check("la sesión abierta del administrador se corta", 401, llamar("GET", "/auth/me", admin)[0])
    r.check("y no puede volver a entrar", 400, login(email_admin, CLAVE)[2])
    r.check("las demás instituciones siguen normales", 200, llamar("GET", "/auth/me", coord)[0])
    llamar("PATCH", f"/plataforma/instituciones/{inst.get('id')}/estado", plat, {"activa": True})
    r.check("al reactivarla vuelve a entrar", 200, login(email_admin, CLAVE)[2])
    r.check("las acciones de la plataforma quedan auditadas", True,
            int(sql("SELECT COUNT(*) FROM log_auditoria WHERE usuario = 'plataforma@edutrack.com'")) >= 3)


def _arco(r, plat, sufijo):
    r.seccion("ARCO: no se puede eliminar si deja a otros sin poder trabajar")
    est3, _, _, _ = login("estudiante3@test.com", "estudiante123")
    admin_demo, _, _, _ = login("admin@edutrack.com", "admin123")
    r.check("estudiante con una práctica pendiente", 400, llamar("POST", "/privacidad/eliminar-cuenta/codigo", est3)[0])
    r.check("único administrador de la institución", 400, llamar("POST", "/privacidad/eliminar-cuenta/codigo", admin_demo)[0])
    r.check("única cuenta de plataforma", 400, llamar("POST", "/privacidad/eliminar-cuenta/codigo", plat)[0])

    r.seccion("ARCO: descargar mis datos")
    est1, _, _, _ = login("estudiante1@test.com", "estudiante123")
    st, disp, datos = _descargar_json("/privacidad/mis-datos", est1)
    r.check("se descarga como archivo JSON", (200, True), (st, "attachment" in disp))
    r.check("incluye la cuenta y las prácticas con sus horas", ("estudiante1@test.com", True),
            ((datos.get("cuenta") or {}).get("email"), any(p.get("horas") for p in datos.get("practicas") or [])))
    r.check("no incluye contraseñas", False, "password" in json.dumps(datos).lower())

    r.seccion("ARCO: eliminar mi cuenta")
    email = f"borrar.{sufijo}@test.com"
    registrar(cuerpo={"nombre": "Para Borrar", "email": email, "password": CLAVE, "rol": "ESTUDIANTE",
                                             "carrera": "Derecho", "codigoInstitucion": "DEMO"})
    codigo_verif = sql(f"SELECT codigo FROM codigos_verificacion WHERE email='{email}' AND tipo='VERIFICAR_EMAIL' AND usado=0 ORDER BY id DESC LIMIT 1")
    token = (llamar("POST", "/auth/verificar-email", cuerpo={"email": email, "codigo": codigo_verif})[1].get("data") or {}).get("token")
    r.check("cuenta de prueba creada", True, bool(token))
    st, _ = subir("/cv", token, {}, "cv.pdf", PDF_MINIMO, "application/pdf")
    usuario_id = sql(f"SELECT id FROM usuarios WHERE email='{email}'")
    public_id = sql(f"SELECT public_id FROM curriculums WHERE usuario_id = {usuario_id}")
    r.check("con un CV en Cloudinary", (200, True), (st, existe_en_cloudinary(public_id)))

    r.check("pide el código", 200, llamar("POST", "/privacidad/eliminar-cuenta/codigo", token)[0])
    r.check("código incorrecto", 400, llamar("POST", "/privacidad/eliminar-cuenta", token, {"codigo": "000000"})[0])
    codigo = sql(f"SELECT codigo FROM codigos_verificacion WHERE email='{email}' AND tipo='ELIMINAR_CUENTA' AND usado=0 ORDER BY id DESC LIMIT 1")
    r.check("con el código correcto se elimina", 200, llamar("POST", "/privacidad/eliminar-cuenta", token, {"codigo": codigo})[0])
    fila = sql(f"SELECT nombre, email, activo+0, eliminado_en IS NOT NULL FROM usuarios WHERE id = {usuario_id}").split("\t")
    r.check("datos personales anonimizados", ("Cuenta eliminada", True, "0", "1"),
            (fila[0], fila[1].endswith("@cuentas-eliminadas.edutrack.invalid"), fila[2], fila[3]))
    r.check("su sesión se cierra", 401, llamar("GET", "/auth/me", token)[0])
    r.check("ya no puede iniciar sesión", 400, login(email, CLAVE)[2])
    r.check("el CV se borró de la BD y de Cloudinary", ("0", False),
            (sql(f"SELECT COUNT(*) FROM curriculums WHERE usuario_id = {usuario_id}"), existe_en_cloudinary(public_id)))
    r.check("su email ya no figura en ningún registro", ("0", "0", "0"), (
        sql(f"SELECT COUNT(*) FROM log_auditoria WHERE usuario = '{email}'"),
        sql(f"SELECT COUNT(*) FROM codigos_verificacion WHERE email = '{email}'"),
        sql(f"SELECT COUNT(*) FROM notificaciones WHERE usuario_id = {usuario_id}")))
    st, _ = registrar(cuerpo={"nombre": "Otra Vez", "email": email, "password": CLAVE,
                                                     "rol": "ESTUDIANTE", "codigoInstitucion": "DEMO"})
    r.check("el correo queda libre para registrarse de nuevo", 200, st)
