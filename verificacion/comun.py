"""Utilidades compartidas por las suites de verificación de EduTrack.

Las suites llaman a la API real (backend corriendo) y consultan MySQL para preparar datos
y leer códigos de invitación. Solo usan la librería estándar de Python.
"""
import json
import random
import os
import re
import subprocess
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent          # edutrack-backend/
API = os.environ.get("EDUTRACK_API", "http://localhost:8081/api")
# IP de prueba propia de cada ejecución: los límites por IP del backend viven en memoria durante 1 hora
IP_EJECUCION = f"192.0.2.{random.randint(1, 254)}"
MYSQL_BIN = os.environ.get("MYSQL_BIN", "mysql")


# ── Configuración desde edutrack-backend/.env ─────────────────────────────────

def _leer_env():
    valores = {}
    archivo = RAIZ / ".env"
    if archivo.exists():
        for linea in archivo.read_text(encoding="utf-8").splitlines():
            if "=" in linea and not linea.lstrip().startswith("#"):
                clave, valor = linea.split("=", 1)
                valores[clave.strip()] = valor.strip()
    return valores


ENV = _leer_env()


def _conexion_bd():
    url = ENV.get("DB_URL", "jdbc:mysql://localhost:3308/edutrack_db")
    m = re.match(r"jdbc:mysql://([^:/?]+)(?::(\d+))?/([^?]+)", url)
    if not m:
        raise SystemExit(f"No se pudo interpretar DB_URL: {url}")
    host, puerto, bd = m.group(1), m.group(2) or "3306", m.group(3)
    # En Windows "localhost" usa named pipes; por TCP es más predecible
    return ("127.0.0.1" if host == "localhost" else host), puerto, bd


def sql(consulta):
    """Ejecuta SQL en la BD del .env y devuelve la salida (sin cabeceras, tabulada)."""
    host, puerto, bd = _conexion_bd()
    env = {**os.environ, "MYSQL_PWD": ENV.get("DB_PASSWORD", "")}
    r = subprocess.run(
        [MYSQL_BIN, "--default-character-set=utf8mb4", "-N", "-B",
         "-h", host, "-P", puerto, "-u", ENV.get("DB_USER", "root"), bd, "-e", consulta],
        capture_output=True, text=True, encoding="utf-8", env=env)
    if r.returncode != 0:
        raise RuntimeError(f"Error de MySQL: {r.stderr.strip()}")
    return r.stdout.strip()


# ── API ───────────────────────────────────────────────────────────────────────

def llamar(metodo, ruta, token=None, cuerpo=None, extra=None):
    """Devuelve (status, cuerpo_json). Los errores HTTP no lanzan excepción. extra: cabeceras adicionales."""
    cabeceras = {"Content-Type": "application/json", "X-Forwarded-For": IP_EJECUCION, **(extra or {})}
    if token:
        cabeceras["Authorization"] = "Bearer " + token
    req = urllib.request.Request(API + ruta, method=metodo, headers=cabeceras)
    datos = json.dumps(cuerpo).encode() if cuerpo is not None else None
    try:
        with urllib.request.urlopen(req, datos) as resp:
            return resp.status, json.loads(resp.read() or b"{}")
    except urllib.error.HTTPError as e:
        crudo = e.read()
        try:
            return e.code, json.loads(crudo or b"{}")
        except ValueError:
            return e.code, {}


def subir(ruta, token, campos, nombre_archivo, contenido, mime, campo_archivo="archivo"):
    """POST multipart/form-data con un archivo. Devuelve (status, cuerpo_json)."""
    limite = "----edutrack-verificacion"
    partes = []
    for clave, valor in campos.items():
        partes.append(f'--{limite}\r\nContent-Disposition: form-data; name="{clave}"\r\n\r\n{valor}\r\n'.encode())
    partes.append(f'--{limite}\r\nContent-Disposition: form-data; name="{campo_archivo}"; '
                  f'filename="{nombre_archivo}"\r\nContent-Type: {mime}\r\n\r\n'.encode() + contenido + b"\r\n")
    partes.append(f"--{limite}--\r\n".encode())
    req = urllib.request.Request(API + ruta, method="POST", data=b"".join(partes), headers={
        "Content-Type": f"multipart/form-data; boundary={limite}", "Authorization": "Bearer " + token})
    try:
        with urllib.request.urlopen(req) as resp:
            return resp.status, json.loads(resp.read() or b"{}")
    except urllib.error.HTTPError as e:
        crudo = e.read()
        try:
            return e.code, json.loads(crudo or b"{}")
        except ValueError:
            return e.code, {}


def descargar(ruta, token):
    """GET de un archivo. Devuelve (status, bytes, content_type)."""
    req = urllib.request.Request(API + ruta, headers={"Authorization": "Bearer " + token})
    try:
        with urllib.request.urlopen(req) as resp:
            return resp.status, resp.read(), resp.headers.get("Content-Type", "")
    except urllib.error.HTTPError as e:
        return e.code, e.read(), e.headers.get("Content-Type", "")


def existe_en_cloudinary(public_id, formato="pdf"):
    """Consulta a Cloudinary (con las credenciales del .env) si un archivo privado sigue existiendo.

    Usa la descarga firmada de la API, igual que el SDK (privateDownload): 200 = existe, 404 = borrado.
    """
    import hashlib, time
    nube, clave, secreto = ENV.get("CLOUDINARY_CLOUD_NAME"), ENV.get("CLOUDINARY_API_KEY"), ENV.get("CLOUDINARY_API_SECRET")
    params = {"public_id": public_id, "format": formato, "type": "private",
              "timestamp": str(int(time.time())), "expires_at": str(int(time.time()) + 60)}
    a_firmar = "&".join(f"{k}={params[k]}" for k in sorted(params)) + secreto
    params.update(api_key=clave, signature=hashlib.sha1(a_firmar.encode()).hexdigest())
    url = f"https://api.cloudinary.com/v1_1/{nube}/image/download?" + urllib.parse.urlencode(params)
    try:
        with urllib.request.urlopen(url) as resp:
            return resp.status == 200
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return False
        raise RuntimeError(f"Cloudinary respondió HTTP {e.code} al verificar {public_id}")


# Archivos mínimos válidos para las pruebas de subida
PDF_MINIMO = (b"%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj 2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>"
              b"endobj 3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF")
PNG_MINIMO = bytes.fromhex("89504e470d0a1a0a0000000d4948445200000001000000010806000000"
                           "1f15c4890000000d49444154789c6360000002000154a24f5d0000000049454e44ae426082")


def login(email, password):
    """Devuelve (token, usuario, status, mensaje)."""
    st, cuerpo = llamar("POST", "/auth/login", cuerpo={"email": email, "password": password})
    datos = cuerpo.get("data") or {}
    return datos.get("token"), datos.get("user") or {}, st, cuerpo.get("message")


def ids(token, ruta):
    """IDs ordenados de una lista, o el status si la llamada falló."""
    st, cuerpo = llamar("GET", ruta, token)
    return sorted(x["id"] for x in (cuerpo.get("data") or [])) if st == 200 else st


def codigo_invitacion(email):
    return sql("SELECT codigo FROM codigos_verificacion "
               f"WHERE email='{email}' AND tipo='INVITACION' AND usado=0 ORDER BY id DESC LIMIT 1")


# ── Resultados ────────────────────────────────────────────────────────────────

class Resultados:
    def __init__(self):
        self.ok = 0
        self.total = 0

    def check(self, nombre, esperado, obtenido, extra=""):
        """esperado puede ser un valor o una función que recibe 'obtenido' y devuelve bool."""
        correcto = esperado(obtenido) if callable(esperado) else obtenido == esperado
        self.total += 1
        self.ok += bool(correcto)
        print(("  OK    " if correcto else "  FALLA ") + f"| {nombre} -> {obtenido}" + (f" | {extra}" if extra else ""))

    def seccion(self, titulo):
        print(f"── {titulo}")


# ── Datos de prueba: institución adicional ────────────────────────────────────

def crear_institucion_prueba(email, nombre, rol):
    """Crea la institución PRUEBA (360 h) con una cuenta activa de contraseña 'admin123'."""
    sql("SET @inst = (SELECT MAX(id) + 1 FROM instituciones); "
        "INSERT INTO instituciones (id, nombre, codigo, horas_requeridas, activa, creado_en) "
        "VALUES (@inst, 'Universidad Prueba', 'PRUEBA', 360, b'1', NOW(6)); "
        "INSERT INTO usuarios (activo, dos_factores, email_verificado, creado_en, email, nombre, password, proveedor, rol, institucion_id) "
        f"SELECT b'1', b'0', b'1', NOW(6), '{email}', '{nombre}', password, 'LOCAL', '{rol}', @inst "
        "FROM usuarios WHERE email = 'coordinador@edutrack.com';")


# ── Foto y restauración de la BD ──────────────────────────────────────────────
# Los textos se guardan y restauran en HEX: así nunca pasan por la codificación de la consola.

TABLAS_NUEVAS = ["notificaciones", "log_auditoria", "codigos_verificacion", "registro_horas",
                 "documentos", "evaluaciones", "asistente_config", "curriculums", "mensajes_contacto", "solicitudes", "convenios",
                 "empresas", "usuarios", "instituciones"]


def _filas(consulta):
    salida = sql(consulta)
    return [linea.split("\t") for linea in salida.splitlines()] if salida else []


def foto():
    return {
        "max": {t: int(sql(f"SELECT COALESCE(MAX(id), 0) FROM {t}")) for t in TABLAS_NUEVAS},
        "solicitudes": _filas("SELECT id, estado, COALESCE(supervisor_id, 'NULL') FROM solicitudes"),
        "convenios": _filas("SELECT id, activo + 0, estado FROM convenios"),
        "usuarios": _filas("SELECT id, activo + 0, HEX(nombre) FROM usuarios"),
        "instituciones": _filas("SELECT id, HEX(nombre), horas_requeridas, activa + 0 FROM instituciones"),
    }


def restaurar(f):
    m = f["max"]
    s = [
        # Primero lo que referencia a filas nuevas
        f"UPDATE solicitudes SET supervisor_id = NULL WHERE supervisor_id > {m['usuarios']}",
        f"DELETE FROM notificaciones WHERE id > {m['notificaciones']}",
        f"DELETE FROM log_auditoria WHERE id > {m['log_auditoria']}",
        f"DELETE FROM codigos_verificacion WHERE id > {m['codigos_verificacion']}",
        f"DELETE FROM registro_horas WHERE id > {m['registro_horas']}",
        f"DELETE FROM documentos WHERE id > {m['documentos']}",
        f"DELETE FROM evaluaciones WHERE id > {m['evaluaciones']}",
        f"DELETE FROM asistente_config WHERE id > {m['asistente_config']}",
        f"DELETE FROM curriculums WHERE id > {m['curriculums']}",
        f"DELETE FROM mensajes_contacto WHERE id > {m['mensajes_contacto']}",
        f"DELETE FROM solicitudes WHERE id > {m['solicitudes']}",
        f"DELETE FROM convenios WHERE id > {m['convenios']}",
        f"UPDATE usuarios SET empresa_id = NULL WHERE id > {m['usuarios']}",
        f"DELETE FROM empresas WHERE id > {m['empresas']}",
        f"DELETE FROM usuarios WHERE id > {m['usuarios']}",
        f"DELETE FROM instituciones WHERE id > {m['instituciones']}",
    ]
    for id_, estado, supervisor in f["solicitudes"]:
        s.append(f"UPDATE solicitudes SET estado = '{estado}', supervisor_id = {supervisor} WHERE id = {id_}")
    for id_, activo, estado in f["convenios"]:
        s.append(f"UPDATE convenios SET activo = {activo}, estado = '{estado}' WHERE id = {id_}")
    for id_, activo, nombre_hex in f["usuarios"]:
        s.append(f"UPDATE usuarios SET activo = {activo}, nombre = CONVERT(UNHEX('{nombre_hex}') USING utf8mb4) WHERE id = {id_}")
    for id_, nombre_hex, horas, activa in f["instituciones"]:
        s.append(f"UPDATE instituciones SET nombre = CONVERT(UNHEX('{nombre_hex}') USING utf8mb4), "
                 f"horas_requeridas = {horas}, activa = {activa} WHERE id = {id_}")
    sql("; ".join(s) + ";")
