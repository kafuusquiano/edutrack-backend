"""Forma de las respuestas JSON (punto 5): campos que usa el frontend presentes, datos sensibles ausentes."""
from comun import llamar, login

NOMBRE = "dtos"

# Siempre sensibles; "usuario" y "solicitud" solo como objeto anidado (en auditoría "usuario" es el email del autor)
# "url": los documentos y el CV son privados; nunca debe aparecer una URL de archivo
SENSIBLES = {"password", "authorities", "publicId", "institucionId", "username", "url"}
ANIDADOS_PROHIBIDOS = {"usuario", "solicitud"}


def _claves(valor, prefijo=""):
    """Rutas de campos del primer elemento; los objetos anidados llevan sufijo '{}'."""
    salida = set()
    valor = valor[0] if isinstance(valor, list) and valor else valor
    if isinstance(valor, dict):
        for k, x in valor.items():
            salida.add(prefijo + k + ("{}" if isinstance(x, dict) else ""))
            if isinstance(x, (dict, list)):
                salida |= _claves(x, prefijo + k + ".")
    return salida


def ejecutar(r):
    coord, _, _, _ = login("coordinador@edutrack.com", "admin123")
    est2, _, _, _ = login("estudiante2@test.com", "estudiante123")
    emp2, _, _, _ = login("empresa2@test.com", "empresa123")

    casos = [
        ("/convenios", coord, {"id", "descripcion", "fechaInicio", "fechaFin", "estado", "activo", "empresa.id", "empresa.nombre"}),
        ("/convenios/por-vencer", coord, {"id", "empresa.nombre", "fechaFin"}),
        ("/empresas", coord, {"id", "nombre", "ruc", "sector", "direccion", "telefono", "contactoNombre", "contactoEmail"}),
        ("/empresas/mi-empresa", emp2, {"id", "nombre", "ruc", "sector", "direccion", "telefono", "contactoNombre", "contactoEmail"}),
        ("/horas/solicitud/3", est2, {"id", "fecha", "horas", "descripcion"}),
        ("/documentos/solicitud/3", est2, {"id", "tipo", "nombre", "fechaSubida"}),
        ("/evaluaciones/solicitud/3", est2, {"id", "tipo", "puntajePromedio", "comentario"}),
        ("/notificaciones", est2, {"id", "titulo", "mensaje", "tipo", "leida", "creadoEn"}),
        ("/auditoria", coord, set()),
    ]
    r.seccion("Campos requeridos y datos sensibles")
    for ruta, token, requeridos in casos:
        claves = _claves(llamar("GET", ruta, token)[1].get("data"))
        sensibles = {c for c in claves
                     if c.split(".")[-1].removesuffix("{}") in SENSIBLES
                     or c.split(".")[-1].removesuffix("{}") in ANIDADOS_PROHIBIDOS and c.endswith("{}")}
        planas = {c.removesuffix("{}") for c in claves}
        faltan = (requeridos - planas) if planas else set()
        r.check(f"GET {ruta}", (set(), set()), (faltan, sensibles), f"{len(planas)} campos")

    r.seccion("Evaluación relativa a quien consulta (solicitud 3 tiene ambas)")
    for nombre, token in [("estudiante2", est2), ("empresa2", emp2)]:
        s3 = next(s for s in llamar("GET", "/solicitudes/mis-solicitudes", token)[1]["data"] if s["id"] == 3)
        r.check(f"solicitud 3 vista por {nombre}", True,
                s3["evaluada"] is True and s3["puntajePromedio"] is not None,
                f"evaluada={s3['evaluada']} puntaje={s3['puntajePromedio']}")
