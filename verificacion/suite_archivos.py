"""Archivos privados en Cloudinary: documentos de práctica (subida, formato, acceso, borrado real).

Usa la cuenta real de Cloudinary del .env: sube archivos mínimos de prueba y los elimina al terminar.
"""
from comun import PDF_MINIMO, descargar, existe_en_cloudinary, llamar, login, sql, subir

NOMBRE = "archivos"


def ejecutar(r):
    est1, _, _, _ = login("estudiante1@test.com", "estudiante123")
    est2, _, _, _ = login("estudiante2@test.com", "estudiante123")
    emp1, _, _, _ = login("empresa1@test.com", "empresa123")
    emp2, _, _, _ = login("empresa2@test.com", "empresa123")
    coord, _, _, _ = login("coordinador@edutrack.com", "admin123")
    campos = {"solicitudId": 2, "tipo": "INFORME_FINAL"}   # solicitud 2: estudiante1 con empresa1

    r.seccion("Validación de formato (por contenido, no por extensión)")
    r.check("HTML disfrazado de PDF", 400, subir("/documentos/subir", est1, campos, "informe.pdf",
            b"<html><script>alert(1)</script></html>", "application/pdf")[0])
    r.check("archivo vacío", 400, subir("/documentos/subir", est1, campos, "vacio.pdf", b"", "application/pdf")[0])

    r.seccion("Subida privada")
    st, cuerpo = subir("/documentos/subir", est1, campos, "Informe final.pdf", PDF_MINIMO, "application/pdf")
    doc = cuerpo.get("data") or {}
    r.check("estudiante1 sube un PDF", 200, st)
    r.check("la respuesta no expone URL ni publicId", (False, False), ("url" in doc, "publicId" in doc))
    fila = sql(f"SELECT privado + 0, url IS NULL, formato FROM documentos WHERE id = {doc.get('id')}").split("\t")
    r.check("guardado como privado, sin URL, formato pdf", ["1", "1", "pdf"], fila)
    r.check("estudiante2 sube a una solicitud ajena", 403, subir("/documentos/subir", est2, campos,
            "x.pdf", PDF_MINIMO, "application/pdf")[0])

    r.seccion("Acceso al contenido")
    st, contenido, tipo = descargar(f"/documentos/{doc.get('id')}/archivo", est1)
    r.check("el dueño lo abre (PDF íntegro)", (200, True, "application/pdf"),
            (st, contenido == PDF_MINIMO, tipo.split(";")[0]))
    r.check("su empresa lo abre", 200, descargar(f"/documentos/{doc.get('id')}/archivo", emp1)[0])
    r.check("coordinación lo abre", 200, descargar(f"/documentos/{doc.get('id')}/archivo", coord)[0])
    r.check("otro estudiante", 403, descargar(f"/documentos/{doc.get('id')}/archivo", est2)[0])
    r.check("otra empresa", 403, descargar(f"/documentos/{doc.get('id')}/archivo", emp2)[0])
    acceso = sql("SELECT usuario FROM log_auditoria WHERE accion = 'descargar' ORDER BY id DESC LIMIT 1")
    r.check("el acceso queda en auditoría", "coordinador@edutrack.com", acceso)

    r.seccion("Borrado real en Cloudinary")
    public_id = sql(f"SELECT public_id FROM documentos WHERE id = {doc.get('id')}")
    r.check("el archivo existe en Cloudinary (privado)", True, existe_en_cloudinary(public_id), public_id)
    r.check("otro estudiante intenta borrarlo", 403, llamar("DELETE", f"/documentos/{doc.get('id')}", est2)[0])
    r.check("el dueño lo borra", 200, llamar("DELETE", f"/documentos/{doc.get('id')}", est1)[0])
    r.check("ya no existe en la BD", "0", sql(f"SELECT COUNT(*) FROM documentos WHERE id = {doc.get('id')}"))
    # El fallo anterior: el archivo quedaba en Cloudinary aunque se borrara de la BD
    r.check("ya no existe en Cloudinary", False, existe_en_cloudinary(public_id))
