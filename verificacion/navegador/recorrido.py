"""Prepara sesiones de todos los roles (con un supervisor temporal), recorre la app en Chrome y restaura la BD.

Uso: python recorrido.py <salida.json>
Requiere: backend en 8081 y frontend (build con VITE_API_URL=http://localhost:8081/api) en 5173.
"""
import json
import os
import re
import subprocess
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(AQUI))  # verificacion/ (comun.py)
from comun import codigo_invitacion, foto, llamar, login, restaurar  # noqa: E402

# Repositorio del frontend (por defecto, junto al del backend)
FRONT = os.environ.get("FRONTEND_DIR", os.path.join(AQUI, "..", "..", "..", "edutrack-frontend-")) + "/src/"
salida = sys.argv[1]


def menu_por_rol():
    """Rutas del menú lateral de cada rol (se busca el Sidebar donde esté)."""
    for r, _, fs in os.walk(FRONT):
        if "Sidebar.jsx" in fs:
            t = open(os.path.join(r, "Sidebar.jsx"), encoding="utf-8").read()
            break
    menus = {}
    for bloque in re.finditer(r"\[ROLES\.([A-Z_]+)\]: \[(.*?)\n  \]", t, re.S):
        menus[bloque.group(1)] = re.findall(r"to: '([^']+)'", bloque.group(2))
    return menus


def rutas_extra(rol):
    base = {"ESTUDIANTE": "estudiante", "EMPRESA": "empresa", "SUPERVISOR_EMPRESA": "supervisor",
            "COORDINADOR": "coordinador", "ADMIN_INSTITUCION": "admin", "PLATAFORMA": "plataforma"}[rol]
    extra = [f"/{base}/perfil", "/coordinador/configuracion" if rol == "ADMIN_INSTITUCION" else f"/{base}/configuracion"]
    return [] if rol == "PLATAFORMA" else extra


EMAIL_SUP = "sup.navegador@test.com"
estado = foto()
try:
    emp1 = login("empresa1@test.com", "empresa123")[0]
    llamar("POST", "/empresas/mi-empresa/supervisores", emp1, {"nombre": "Sup Navegador", "email": EMAIL_SUP})
    llamar("POST", "/auth/activar-invitacion", cuerpo={"email": EMAIL_SUP, "codigo": codigo_invitacion(EMAIL_SUP), "password": "Super123!"})
    sup_id = (login(EMAIL_SUP, "Super123!")[1] or {}).get("id")
    llamar("PATCH", f"/solicitudes/2/supervisor", emp1, {"supervisorId": sup_id})

    cuentas = {
        "ESTUDIANTE": ("estudiante1@test.com", "estudiante123"),
        "EMPRESA": ("empresa1@test.com", "empresa123"),
        "SUPERVISOR_EMPRESA": (EMAIL_SUP, "Super123!"),
        "COORDINADOR": ("coordinador@edutrack.com", "admin123"),
        "ADMIN_INSTITUCION": ("admin@edutrack.com", "admin123"),
        "PLATAFORMA": ("plataforma@edutrack.com", "Plataforma123!"),
    }
    menus = menu_por_rol()
    sesiones = {"publico": {"rutas": ["/", "/login", "/register", "/contacto", "/privacidad", "/terminos",
                                      "/recuperar-password", "/verificar/XXXX-XXXX-XXXX"]}}
    for rol, (email, clave) in cuentas.items():
        token = login(email, clave)[0]
        st, me = llamar("GET", "/auth/me", token)
        assert st == 200, (rol, st)
        sesiones[rol] = {"token": token, "user": me["data"], "rutas": menus[rol] + rutas_extra(rol)}
    json.dump(sesiones, open(os.path.join(AQUI, "sesiones.json"), "w", encoding="utf-8"))
    r = subprocess.run(["node", os.path.join(AQUI, "recorrer.mjs"), os.path.join(AQUI, "sesiones.json"), salida], cwd=AQUI)
finally:
    restaurar(estado)
    print("BD restaurada")
