"""Formulario de contacto público: validaciones, consentimiento, honeypot y límite de envíos."""
import random

from comun import llamar, sql

NOMBRE = "contacto"

VALIDO = {"nombre": "Ana Pérez", "email": "ana.perez@test.com", "asunto": "Consulta general",
          "mensaje": "Quisiera saber cómo registrar a mi universidad en EduTrack.", "aceptaPrivacidad": True}


def ejecutar(r):
    # IP de prueba distinta en cada ejecución: el límite por IP vive en memoria del backend durante 1 hora
    ip = f"203.0.113.{random.randint(1, 254)}"
    cabeceras = {"X-Forwarded-For": ip}
    enviar = lambda cuerpo: llamar("POST", "/public/contacto", cuerpo=cuerpo, extra=cabeceras)
    guardados = lambda: int(sql(f"SELECT COUNT(*) FROM mensajes_contacto WHERE ip = '{ip}'"))

    r.seccion("Validaciones (sin sesión: es un endpoint público)")
    r.check("sin aceptar la privacidad", 400, enviar({**VALIDO, "aceptaPrivacidad": False})[0])
    r.check("asunto que no es de la lista", 400, enviar({**VALIDO, "asunto": "Spam"})[0])
    r.check("mensaje de menos de 20 caracteres", 400, enviar({**VALIDO, "mensaje": "Hola"})[0])
    r.check("mensaje de más de 2000 caracteres", 400, enviar({**VALIDO, "mensaje": "x" * 2001})[0])
    r.check("correo inválido", 400, enviar({**VALIDO, "email": "no-es-un-correo"})[0])
    r.check("nada de lo anterior se guardó", 0, guardados())

    r.seccion("Envío válido")
    st, cuerpo = enviar(VALIDO)
    r.check("mensaje aceptado", 200, st, cuerpo.get("message"))
    fila = sql(f"SELECT nombre, asunto, acepto_privacidad_en IS NOT NULL, atendido + 0 FROM mensajes_contacto "
               f"WHERE ip = '{ip}' ORDER BY id DESC LIMIT 1").split("\t")
    r.check("guardado con consentimiento y pendiente de atender", ["Ana Pérez", "Consulta general", "1", "0"], fila)

    r.seccion("Honeypot")
    st, _ = enviar({**VALIDO, "website": "http://spam.example"})
    r.check("el bot recibe 200 (sin pistas)", 200, st)
    r.check("pero su mensaje no se guarda", 1, guardados())

    r.seccion("Límite de 5 mensajes por hora por IP")
    estados = [enviar(VALIDO)[0] for _ in range(4)]
    r.check("del 2.º al 5.º se aceptan", [200] * 4, estados)
    st, cuerpo = enviar(VALIDO)
    r.check("el 6.º se rechaza con 429", 429, st, cuerpo.get("message"))
    r.check("se guardaron exactamente 5", 5, guardados())
    otra = llamar("POST", "/public/contacto", cuerpo=VALIDO, extra={"X-Forwarded-For": f"198.51.100.{random.randint(1, 254)}"})[0]
    r.check("otra IP no se ve afectada", 200, otra)
