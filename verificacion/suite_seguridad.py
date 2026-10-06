"""Seguridad de acceso: política de contraseña, intentos por código, límites, respuestas neutras y cierre de sesiones."""
import random
import time

from comun import llamar, login, sql

NOMBRE = "seguridad"

FUERTE = "Segura123!"


def _codigo(email, tipo):
    return sql("SELECT codigo FROM codigos_verificacion "
               f"WHERE email='{email}' AND tipo='{tipo}' AND usado=0 ORDER BY id DESC LIMIT 1")


def _incorrecto(codigo):
    return "000000" if codigo != "000000" else "111111"


def ejecutar(r):
    sufijo = random.randint(10_000, 99_999)
    email = f"seg.{sufijo}@test.com"
    ip = lambda: {"X-Forwarded-For": f"198.18.{random.randint(0, 255)}.{random.randint(1, 254)}"}
    registro = {"nombre": "Prueba Seguridad", "email": email, "rol": "ESTUDIANTE",
                "carrera": "Ingeniería de Sistemas", "ciclo": "5"}

    r.seccion("Política de contraseña en el registro")
    for débil, motivo in [("Corta1!", "menos de 8"), ("sinmayuscula1!", "sin mayúscula"),
                          ("SINMINUSCULA1!", "sin minúscula"), ("SinNumero!!", "sin número"),
                          ("SinSimbolo123", "sin símbolo"), ("Aa1!" + "x" * 61, "más de 64")]:
        st, cuerpo = llamar("POST", "/auth/register", cuerpo={**registro, "password": débil}, extra=ip())
        r.check(f"rechaza contraseña {motivo}", 400, st, cuerpo.get("message"))
    r.check("ninguna creó la cuenta", "0", sql(f"SELECT COUNT(*) FROM usuarios WHERE email='{email}'"))
    st, cuerpo = llamar("POST", "/auth/register", cuerpo={**registro, "password": FUERTE}, extra=ip())
    r.check("acepta una contraseña segura", 200, st, cuerpo.get("message"))

    r.seccion("Cuenta sin verificar: se puede registrar de nuevo (la anterior se reemplaza)")
    st, _ = llamar("POST", "/auth/register",
                   cuerpo={**registro, "nombre": "Dueño Real", "email": email.upper(), "password": FUERTE}, extra=ip())
    r.check("segundo registro del mismo email (en mayúsculas)", 200, st)
    r.check("queda una sola cuenta, la nueva, con el email normalizado",
            ["1", "Dueño Real"], sql(f"SELECT COUNT(*), MAX(nombre) FROM usuarios WHERE email='{email}'").split("\t"))
    st, cuerpo = llamar("POST", "/auth/register",
                        cuerpo={**registro, "email": "estudiante1@test.com", "password": FUERTE}, extra=ip())
    r.check("una cuenta verificada no se puede reemplazar", 400, st, cuerpo.get("message"))

    r.seccion("Máximo 5 intentos por código")
    codigo = _codigo(email, "VERIFICAR_EMAIL")
    mensajes = [llamar("POST", "/auth/verificar-email", cuerpo={"email": email, "codigo": _incorrecto(codigo)})[1]
                .get("message", "") for _ in range(5)]
    r.check("cada fallo avisa los intentos que quedan", True,
            "4 intentos" in mensajes[0] and "1 intento." in mensajes[3], mensajes[0])
    r.check("el 5.º fallo agota el código", True, "Agotaste" in mensajes[4], mensajes[4])
    st, cuerpo = llamar("POST", "/auth/verificar-email", cuerpo={"email": email, "codigo": codigo})
    r.check("el código correcto ya no sirve", 400, st, cuerpo.get("message"))
    r.check("en la BD: 5 intentos y código invalidado", ["5", "1"],
            sql(f"SELECT intentos, usado + 0 FROM codigos_verificacion WHERE email='{email}' "
                f"AND codigo='{codigo}' AND tipo='VERIFICAR_EMAIL' ORDER BY id DESC LIMIT 1").split("\t"))

    r.seccion("Respuestas neutras (no revelan si un email tiene cuenta)")
    inexistente = f"nadie.{sufijo}@test.com"
    for ruta in ["/auth/reenviar-verificacion", "/auth/solicitar-recuperacion"]:
        st_si, c_si = llamar("POST", ruta, cuerpo={"email": email})
        st_no, c_no = llamar("POST", ruta, cuerpo={"email": inexistente})
        r.check(f"{ruta}: misma respuesta exista o no", (200, c_si.get("message")), (st_no, c_no.get("message")))
    st, _ = llamar("POST", "/auth/reenviar-verificacion", cuerpo={"email": "estudiante1@test.com"})
    r.check("reenviar a una cuenta ya verificada también responde 200", 200, st)
    r.check("pero no se creó ningún código para ella", "0",
            sql("SELECT COUNT(*) FROM codigos_verificacion WHERE email='estudiante1@test.com' "
                "AND tipo='VERIFICAR_EMAIL' AND creado_en > NOW() - INTERVAL 1 MINUTE"))
    r.check("ni para el email inexistente", "0",
            sql(f"SELECT COUNT(*) FROM codigos_verificacion WHERE email='{inexistente}'"))

    r.seccion("Verificación con el código nuevo")
    st, cuerpo = llamar("POST", "/auth/verificar-email",
                        cuerpo={"email": email, "codigo": _codigo(email, "VERIFICAR_EMAIL")})
    r.check("verifica con el último código reenviado", 200, st, cuerpo.get("message"))
    token_viejo = (cuerpo.get("data") or {}).get("token")
    r.check("la sesión funciona", 200, llamar("GET", "/auth/me", token_viejo)[0])

    r.seccion("Recuperar contraseña cierra las sesiones abiertas")
    time.sleep(1.1)   # el JWT guarda la emisión en segundos
    codigo = _codigo(email, "RECUPERAR_PASSWORD")
    base = {"email": email, "codigo": codigo, "confirmarPassword": "Nueva456?"}
    st, _ = llamar("POST", "/auth/confirmar-recuperacion", cuerpo={**base, "nuevaPassword": "debil"})
    r.check("rechaza una contraseña nueva débil", 400, st)
    st, cuerpo = llamar("POST", "/auth/confirmar-recuperacion", cuerpo={**base, "nuevaPassword": "Nueva456?"})
    r.check("restablece con una segura", 200, st, cuerpo.get("message"))
    r.check("el token anterior deja de valer", 401, llamar("GET", "/auth/me", token_viejo)[0])
    r.check("la contraseña anterior ya no entra", 400, login(email, FUERTE)[2])
    token, _, st, _ = login(email, "Nueva456?")
    r.check("la nueva sí", 200, st)

    r.seccion("Cambiar contraseña desde el perfil: devuelve token nuevo y cierra las demás sesiones")
    otra_sesion = login(email, "Nueva456?")[0]
    r.check("pide el código", 200, llamar("POST", "/usuarios/solicitar-codigo-password", token)[0])
    time.sleep(1.1)
    st, cuerpo = llamar("POST", "/usuarios/cambiar-password", token, {
        "codigo": _codigo(email, "CAMBIO_PASSWORD"), "nuevaPassword": "Otra789#", "confirmarPassword": "Otra789#"})
    r.check("cambia la contraseña", 200, st, cuerpo.get("message"))
    nuevo = (cuerpo.get("data") or {}).get("token")
    r.check("la otra sesión queda cerrada", 401, llamar("GET", "/auth/me", otra_sesion)[0])
    r.check("quien la cambió sigue conectado con el token nuevo", 200, llamar("GET", "/auth/me", nuevo)[0])

    r.seccion("Límite de 5 códigos por hora y por buzón (sin delatar la cuenta)")
    for _ in range(6):
        llamar("POST", "/auth/solicitar-recuperacion", cuerpo={"email": email}, extra=ip())
    st, _ = llamar("POST", "/auth/solicitar-recuperacion", cuerpo={"email": email}, extra=ip())
    r.check("superado el límite sigue respondiendo 200", 200, st)
    r.check("pero no se enviaron más de 5 códigos en la hora", lambda n: int(n) <= 5,
            sql(f"SELECT COUNT(*) FROM codigos_verificacion WHERE email='{email}' AND creado_en > NOW() - INTERVAL 1 HOUR"))

    r.seccion("Login: 5 fallos por cuenta en 15 minutos")
    misma_ip = ip()
    entrar = lambda e, p: llamar("POST", "/auth/login", cuerpo={"email": e, "password": p}, extra=misma_ip)
    fallos = [entrar(email, "Incorrecta1!")[0] for _ in range(5)]
    r.check("los 5 primeros fallos responden 400", [400] * 5, fallos)
    st, cuerpo = entrar(email, "Otra789#")
    r.check("después, ni la contraseña correcta entra (429)", 429, st, cuerpo.get("message"))
    r.check("otra cuenta desde la misma IP sí puede entrar", 200, entrar("coordinador@edutrack.com", "admin123")[0])

    r.seccion("Login: 20 fallos por IP en 15 minutos")
    ip_atacante = ip()
    fallos = [llamar("POST", "/auth/login", cuerpo={"email": f"x{i}.{sufijo}@test.com", "password": "Nada123!"},
                     extra=ip_atacante)[0] for i in range(20)]
    r.check("20 fallos con cuentas distintas", [400] * 20, fallos)
    st, _ = llamar("POST", "/auth/login", cuerpo={"email": "coordinador@edutrack.com", "password": "admin123"},
                   extra=ip_atacante)
    r.check("el intento 21 desde esa IP se bloquea", 429, st)
    r.check("un X-Forwarded-For inventado delante no lo evita", 429, llamar(
        "POST", "/auth/login", cuerpo={"email": "coordinador@edutrack.com", "password": "admin123"},
        extra={"X-Forwarded-For": "10.9.8.7, " + ip_atacante["X-Forwarded-For"]})[0])

    r.seccion("Registro: 5 por IP y por hora")
    ip_registro = ip()
    estados = [llamar("POST", "/auth/register", cuerpo={**registro, "email": f"r{i}.{sufijo}@test.com",
                                                         "password": FUERTE, "rol": "COORDINADOR"},
                      extra=ip_registro)[0] for i in range(5)]
    r.check("5 intentos procesados (400: rol no permitido)", [400] * 5, estados)
    st, cuerpo = llamar("POST", "/auth/register", cuerpo={**registro, "email": f"r6.{sufijo}@test.com",
                                                         "password": FUERTE}, extra=ip_registro)
    r.check("el 6.º se bloquea", 429, st, cuerpo.get("message"))
