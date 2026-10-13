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
# EDUTRACK_DB_URL: otra base para las suites (p. ej. una copia limpia con el seeder), sin tocar la de .env
if os.environ.get("EDUTRACK_DB_URL"):
    ENV["DB_URL"] = os.environ["EDUTRACK_DB_URL"]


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


def multipart(ruta, token, partes, metodo="POST"):
    """POST multipart con varias partes: (nombre, nombre_archivo|None, contenido, mime). Devuelve (status, json)."""
    limite = "----edutrack-verificacion"
    cuerpo = []
    for nombre, archivo, contenido, mime in partes:
        disp = f'form-data; name="{nombre}"' + (f'; filename="{archivo}"' if archivo else "")
        datos = contenido if isinstance(contenido, bytes) else contenido.encode()
        cuerpo.append(f"--{limite}\r\nContent-Disposition: {disp}\r\nContent-Type: {mime}\r\n\r\n".encode() + datos + b"\r\n")
    cuerpo.append(f"--{limite}--\r\n".encode())
    req = urllib.request.Request(API + ruta, method=metodo, data=b"".join(cuerpo), headers={
        "Content-Type": f"multipart/form-data; boundary={limite}", "Authorization": "Bearer " + token,
        "X-Forwarded-For": IP_EJECUCION})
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


def existe_en_cloudinary(public_id, formato="pdf", recurso="image"):
    """Consulta a Cloudinary (con las credenciales del .env) si un archivo privado sigue existiendo.

    Usa la descarga firmada de la API, igual que el SDK (privateDownload): 200 = existe, 404 = borrado.
    """
    import hashlib, time
    nube, clave, secreto = ENV.get("CLOUDINARY_CLOUD_NAME"), ENV.get("CLOUDINARY_API_KEY"), ENV.get("CLOUDINARY_API_SECRET")
    # En "raw" (Word, Excel) la extensión ya forma parte del public_id
    params = {"public_id": public_id, "type": "private",
              "timestamp": str(int(time.time())), "expires_at": str(int(time.time()) + 60)}
    if recurso != "raw":
        params["format"] = formato
    a_firmar = "&".join(f"{k}={params[k]}" for k in sorted(params)) + secreto
    params.update(api_key=clave, signature=hashlib.sha1(a_firmar.encode()).hexdigest())
    url = f"https://api.cloudinary.com/v1_1/{nube}/{recurso}/download?" + urllib.parse.urlencode(params)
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

TABLAS_NUEVAS = ["incidencias", "ofertas_practica", "constancias", "informes_semanales", "planes_practica", "adjuntos", "conversacion_lecturas", "mensajes", "conversaciones", "aviso_destinatarios", "avisos",
                 "notificaciones", "log_auditoria", "codigos_verificacion", "registro_horas",
                 "documentos", "evaluaciones", "asistente_config", "curriculums", "mensajes_contacto", "solicitudes", "convenios",
                 "empresas", "usuarios", "instituciones"]


def _filas(consulta):
    salida = sql(consulta)
    return [linea.split("\t") for linea in salida.splitlines()] if salida else []


def foto():
    return {
        "max": {t: int(sql(f"SELECT COALESCE(MAX(id), 0) FROM {t}")) for t in TABLAS_NUEVAS},
        "solicitudes": _filas("SELECT id, estado, COALESCE(supervisor_id, 'NULL'), COALESCE(HEX(motivo_estado), '-') FROM solicitudes"),
        "convenios": _filas("SELECT id, activo + 0, estado, fecha_fin FROM convenios"),
        "usuarios": _filas("SELECT id, activo + 0, HEX(nombre) FROM usuarios"),
        "instituciones": _filas("SELECT id, HEX(nombre), horas_requeridas, activa + 0 FROM instituciones"),
    }


def restaurar(f):
    m = f["max"]
    s = [
        # Primero lo que referencia a filas nuevas
        f"DELETE FROM incidencias WHERE id > {m['incidencias']}",
        # Seguimiento y constancias (V10)
        f"DELETE FROM constancias WHERE id > {m['constancias']}",
        f"DELETE FROM informes_semanales WHERE id > {m['informes_semanales']}",
        f"DELETE FROM planes_practica WHERE id > {m['planes_practica']}",
        # Comunicación (V9): de las tablas hijas a las padres
        f"DELETE FROM adjuntos WHERE id > {m['adjuntos']}",
        f"DELETE FROM conversacion_lecturas WHERE id > {m['conversacion_lecturas']}",
        f"DELETE FROM mensajes WHERE id > {m['mensajes']}",
        f"DELETE FROM conversaciones WHERE id > {m['conversaciones']}",
        f"DELETE FROM aviso_destinatarios WHERE id > {m['aviso_destinatarios']}",
        f"DELETE FROM avisos WHERE id > {m['avisos']}",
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
        f"DELETE FROM ofertas_practica WHERE id > {m['ofertas_practica']}",
        f"DELETE FROM convenios WHERE id > {m['convenios']}",
        f"UPDATE usuarios SET empresa_id = NULL WHERE id > {m['usuarios']}",
        f"DELETE FROM empresas WHERE id > {m['empresas']}",
        f"DELETE FROM usuarios WHERE id > {m['usuarios']}",
        f"DELETE FROM instituciones WHERE id > {m['instituciones']}",
    ]
    for id_, estado, supervisor, motivo_hex in f["solicitudes"]:
        # '-' = sin motivo (una columna vacía al final de la fila se perdería al leerla)
        motivo = f"CONVERT(UNHEX('{motivo_hex}') USING utf8mb4)" if motivo_hex != "-" else "NULL"
        s.append(f"UPDATE solicitudes SET estado = '{estado}', supervisor_id = {supervisor}, motivo_estado = {motivo} WHERE id = {id_}")
    for id_, activo, estado, fecha_fin in f["convenios"]:
        s.append(f"UPDATE convenios SET activo = {activo}, estado = '{estado}', fecha_fin = '{fecha_fin}' WHERE id = {id_}")
    for id_, activo, nombre_hex in f["usuarios"]:
        s.append(f"UPDATE usuarios SET activo = {activo}, nombre = CONVERT(UNHEX('{nombre_hex}') USING utf8mb4) WHERE id = {id_}")
    for id_, nombre_hex, horas, activa in f["instituciones"]:
        s.append(f"UPDATE instituciones SET nombre = CONVERT(UNHEX('{nombre_hex}') USING utf8mb4), "
                 f"horas_requeridas = {horas}, activa = {activa} WHERE id = {id_}")
    sql("; ".join(s) + ";")


# ── Tiempo real: cliente STOMP mínimo sobre WebSocket ─────────────────────────

class ClienteStomp:
    """Conecta a /ws, autentica con el JWT en el CONNECT y recibe los eventos de /user/queue/eventos."""

    def __init__(self, token=None, origen=None, suscribir="/user/queue/eventos"):
        import base64, socket
        partes = urllib.parse.urlparse(API)
        self.sock = socket.create_connection((partes.hostname, partes.port or 80), timeout=5)
        clave = base64.b64encode(os.urandom(16)).decode()
        cabeceras = (f"GET /ws HTTP/1.1\r\nHost: {partes.hostname}:{partes.port}\r\nUpgrade: websocket\r\n"
                     f"Connection: Upgrade\r\nSec-WebSocket-Key: {clave}\r\nSec-WebSocket-Version: 13\r\n"
                     f"Sec-WebSocket-Protocol: v12.stomp\r\n" + (f"Origin: {origen}\r\n" if origen else "") + "\r\n")
        self.sock.sendall(cabeceras.encode())
        respuesta = b""
        while b"\r\n\r\n" not in respuesta:
            trozo = self.sock.recv(4096)
            if not trozo:
                break
            respuesta += trozo
        self.estado_http = int(respuesta.split(b" ")[1]) if respuesta else 0
        self.resto = respuesta.split(b"\r\n\r\n", 1)[1] if b"\r\n\r\n" in respuesta else b""
        self.conectado = False
        self.error = None
        self.eventos = []
        if self.estado_http != 101:
            return
        cab = {"accept-version": "1.2", "heart-beat": "0,0", "host": partes.hostname}
        if token:
            cab["Authorization"] = "Bearer " + token
        self.enviar_frame("CONNECT", cab)
        frame = self._siguiente_frame(5)
        if frame and frame[0] == "CONNECTED":
            self.conectado = True
            if suscribir:
                self.enviar_frame("SUBSCRIBE", {"id": "sub-0", "destination": suscribir})
        else:
            self.error = frame

    def enviar_frame(self, comando, cabeceras, cuerpo=""):
        texto = comando + "\n" + "".join(f"{k}:{v}\n" for k, v in cabeceras.items()) + "\n" + cuerpo + "\x00"
        self._enviar_ws(texto.encode())

    def escribir(self, destino, datos):
        self.enviar_frame("SEND", {"destination": destino, "content-type": "application/json"}, json.dumps(datos))

    def recibir(self, segundos=2.0, tipo=None):
        """Eventos recibidos durante unos segundos (o hasta el primero del tipo pedido)."""
        import time
        fin = time.time() + segundos
        nuevos = []
        while time.time() < fin:
            frame = self._siguiente_frame(max(0.05, fin - time.time()))
            if frame is None:
                continue
            comando, _, cuerpo = frame
            if comando == "ERROR":
                self.error = frame
                break
            if comando == "MESSAGE":
                evento = json.loads(cuerpo)
                nuevos.append(evento)
                if tipo and evento.get("tipo") == tipo:
                    break
        self.eventos.extend(nuevos)
        return nuevos

    def cerrar(self):
        try:
            self._enviar_ws(b"", opcode=0x8)
            self.sock.close()
        except OSError:
            pass

    # ── Internos: marcos WebSocket (el cliente siempre enmascara) ──
    def _enviar_ws(self, datos, opcode=0x1):
        import struct
        mascara = os.urandom(4)
        n = len(datos)
        cabecera = bytes([0x80 | opcode])
        if n < 126:
            cabecera += bytes([0x80 | n])
        elif n < 65536:
            cabecera += bytes([0x80 | 126]) + struct.pack(">H", n)
        else:
            cabecera += bytes([0x80 | 127]) + struct.pack(">Q", n)
        self.sock.sendall(cabecera + mascara + bytes(b ^ mascara[i % 4] for i, b in enumerate(datos)))

    def _leer(self, n):
        while len(self.resto) < n:
            trozo = self.sock.recv(65536)
            if not trozo:
                raise ConnectionError("conexión cerrada")
            self.resto += trozo
        datos, self.resto = self.resto[:n], self.resto[n:]
        return datos

    def _mensaje_ws(self, timeout):
        import socket, struct
        self.sock.settimeout(timeout)
        try:
            b1, b2 = self._leer(2)
        except (socket.timeout, TimeoutError):
            return None
        except (ConnectionError, OSError):
            return b"\x00CERRADO"
        self.sock.settimeout(5)
        n = b2 & 0x7F
        if n == 126:
            n = struct.unpack(">H", self._leer(2))[0]
        elif n == 127:
            n = struct.unpack(">Q", self._leer(8))[0]
        datos = self._leer(n)
        opcode = b1 & 0x0F
        if opcode == 0x8:
            return b"\x00CERRADO"
        return datos if opcode in (0x1, 0x2) else b""

    def _siguiente_frame(self, timeout):
        datos = self._mensaje_ws(timeout)
        if datos is None:
            return None
        if datos == b"\x00CERRADO":
            return ("ERROR", {}, "conexión cerrada")
        texto = datos.decode("utf-8", "replace").lstrip("\n")
        if not texto:
            return None
        cabecera, _, cuerpo = texto.partition("\n\n")
        lineas = cabecera.split("\n")
        cab = dict(l.split(":", 1) for l in lineas[1:] if ":" in l)
        return (lineas[0], cab, cuerpo.rstrip("\x00"))
