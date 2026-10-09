"""Módulos opcionales (app.modulos.*): el estado público coincide con lo que responde cada endpoint.

Funciona con cualquier configuración: un módulo activo responde con normalidad y uno apagado responde 404
con el mensaje de módulo no disponible. Para probar el apagado, arrancar con p. ej. --app.modulos.ofertas=false.
"""
from comun import llamar, login

NOMBRE = "modulos"

# Endpoint de lectura de cada módulo y la cuenta que puede usarlo
PRUEBAS = {
    "asistente":  ("/asistente/config"   , "estudiante1@test.com", "estudiante123"),
    "ofertas":    ("/ofertas",             "estudiante1@test.com", "estudiante123"),
    "calendario": ("/calendario?desde=2026-10-01&hasta=2026-10-31","estudiante1@test.com", "estudiante123"),
    "mensajes":   ("/conversaciones",      "estudiante1@test.com", "estudiante123"),
    "avisos":     ("/avisos/recibidos",    "estudiante1@test.com", "estudiante123"),
    "talento":    ("/cv/talento",          "empresa1@test.com",    "empresa123"),
}
APAGADO = "Este módulo no está disponible en esta instalación"


def ejecutar(r):
    st, cuerpo = llamar("GET", "/public/modulos")
    estado = cuerpo.get("data") or {}
    r.check("estado público sin sesión", (200, set(PRUEBAS)), (st, set(estado)))

    tokens = {}
    for modulo, (ruta, email, clave) in PRUEBAS.items():
        if email not in tokens:
            tokens[email] = login(email, clave)[0]
        st, cuerpo = llamar("GET", ruta, tokens[email])
        if estado.get(modulo):
            r.check(f"{modulo} activo: responde", 200, st, ruta)
        else:
            r.check(f"{modulo} apagado: 404 con aviso", (404, APAGADO), (st, cuerpo.get("message")))

    # Lo que no es un módulo opcional nunca se bloquea
    st, _ = llamar("GET", "/solicitudes/mis-solicitudes", tokens["estudiante1@test.com"])
    r.check("las solicitudes no dependen de los interruptores", 200, st)
