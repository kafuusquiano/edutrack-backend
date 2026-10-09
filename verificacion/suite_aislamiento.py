"""Multi-institución: una institución nunca ve ni modifica datos de otra (punto 1)."""
from comun import crear_institucion_prueba, llamar, login, sql

NOMBRE = "aislamiento"


def preparar():
    crear_institucion_prueba("coord.prueba@test.com", "Coord Prueba", "COORDINADOR")


def _cantidad(token, ruta):
    st, cuerpo = llamar("GET", ruta, token)
    datos = cuerpo.get("data")
    return st, (len(datos) if isinstance(datos, list) else datos)


def ejecutar(r):
    t_demo, u_demo, st_d, _ = login("coordinador@edutrack.com", "admin123")
    t_prueba, u_prueba, st_p, _ = login("coord.prueba@test.com", "admin123")

    r.seccion("Login y datos de la institución")
    r.check("login coordinador DEMO", 200, st_d)
    r.check("login coordinador PRUEBA", 200, st_p)
    # Las horas de DEMO se pueden cambiar desde el panel: se comparan con la base, no con un valor fijo
    horas_demo = int(sql("SELECT horas_requeridas FROM instituciones WHERE codigo = 'DEMO'"))
    r.check("UserInfo DEMO trae su institución", ("Institución Demo", horas_demo),
            (u_demo.get("institucionNombre"), u_demo.get("horasRequeridas")))
    r.check("UserInfo PRUEBA trae su institución", ("Universidad Prueba", 360),
            (u_prueba.get("institucionNombre"), u_prueba.get("horasRequeridas")))

    r.seccion("Lecturas: cada una ve solo lo suyo")
    for ruta in ["/solicitudes", "/convenios", "/empresas", "/usuarios", "/notificaciones"]:
        st_d, n_d = _cantidad(t_demo, ruta)
        st_p, n_p = _cantidad(t_prueba, ruta)
        if ruta == "/usuarios":
            # DEMO puede tener cuentas creadas a mano; PRUEBA solo tiene su coordinador
            correcto = st_d == 200 and st_p == 200 and n_d >= 6 and n_p == 1
        else:
            correcto = st_d == 200 and st_p == 200 and n_p == 0 and (n_d > 0 or ruta == "/notificaciones")
        r.check(f"GET {ruta}", True, correcto, f"DEMO={n_d}, PRUEBA={n_p}")
    st, kpis = llamar("GET", "/reportes/kpis", t_prueba)
    r.check("KPIs de PRUEBA en cero", (200, 0), (st, (kpis.get("data") or {}).get("total")))

    r.seccion("Acceso directo por ID a datos de otra institución")
    r.check("PRUEBA lee convenio 1 de DEMO", 404, llamar("GET", "/convenios/1", t_prueba)[0])
    r.check("PRUEBA modifica convenio 1 de DEMO", 404, llamar("PATCH", "/convenios/1/toggle", t_prueba)[0])
    r.check("DEMO lee su convenio 1", 200, llamar("GET", "/convenios/1", t_demo)[0])

    r.seccion("Escrituras: lo creado queda en la institución correcta")
    st, emp = llamar("POST", "/empresas", t_prueba, {"nombre": "Empresa Solo Prueba", "ruc": "20999999991"})
    r.check("PRUEBA crea una empresa", 200, st)
    emp_id = (emp.get("data") or {}).get("id")
    r.check("la empresa nueva solo la ve PRUEBA", (2, 1),
            (_cantidad(t_demo, "/empresas")[1], _cantidad(t_prueba, "/empresas")[1]))
    convenio = {"descripcion": "Convenio prueba", "fechaInicio": "2026-01-01", "fechaFin": "2027-01-01"}
    r.check("PRUEBA crea convenio con su empresa", 200, llamar("POST", "/convenios", t_prueba, {**convenio, "empresaId": emp_id})[0])
    r.check("PRUEBA crea convenio con empresa 1 de DEMO", 404, llamar("POST", "/convenios", t_prueba, {**convenio, "empresaId": 1})[0])
    r.check("DEMO sigue viendo solo sus 2 convenios", 2, _cantidad(t_demo, "/convenios")[1])
    r.check("convenio sin campos obligatorios", 400, llamar("POST", "/convenios", t_prueba, {"empresaId": emp_id})[0])

    r.seccion("Token y registro")
    r.check("token inválido", 401, llamar("GET", "/solicitudes", "token-invalido")[0])
    st, cuerpo = llamar("POST", "/auth/register", cuerpo={
        "nombre": "X", "email": "nadie@test.com", "password": "Segura123!",
        "rol": "ESTUDIANTE", "codigoInstitucion": "NOEXISTE"})
    r.check("registro con código de institución inexistente", 400, st, cuerpo.get("message"))
