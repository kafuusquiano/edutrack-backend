"""CV del estudiante: formato, acceso por relación o visibilidad, talento, notificación y borrado real.

Usa la cuenta real de Cloudinary del .env: sube un PDF mínimo de prueba y lo elimina al terminar.
"""
from comun import (PDF_MINIMO, PNG_MINIMO, crear_institucion_prueba, descargar, existe_en_cloudinary,
                   llamar, login, sql, subir)

NOMBRE = "cv"


def _talento(token):
    st, cuerpo = llamar("GET", "/cv/talento", token)
    return [t["estudianteId"] for t in (cuerpo.get("data") or [])] if st == 200 else st


def ejecutar(r):
    est1, u_est1, _, _ = login("estudiante1@test.com", "estudiante123")   # postuló a empresa1 (solicitud 2)
    est2, _, _, _ = login("estudiante2@test.com", "estudiante123")
    emp1, _, _, _ = login("empresa1@test.com", "empresa123")
    emp2, _, _, _ = login("empresa2@test.com", "empresa123")
    coord, _, _, _ = login("coordinador@edutrack.com", "admin123")
    id_est1 = u_est1.get("id")
    archivo_cv = f"/cv/estudiante/{id_est1}/archivo"

    # La suite reemplaza y luego borra el CV (también en Cloudinary): la restauración de la BD no puede
    # devolver un archivo real borrado. Si la cuenta ya tiene uno subido a mano, no se toca.
    previos = sql(f"SELECT COUNT(*) FROM curriculums WHERE usuario_id = {id_est1}")
    if previos != "0":
        r.check("precondición: estudiante1 sin CV (bórralo desde su perfil o usa otra cuenta para probar)",
                "0", previos)
        return

    r.seccion("Subida y formato")
    r.check("sin CV todavía", (200, None), (llamar("GET", "/cv/mio", est1)[0], llamar("GET", "/cv/mio", est1)[1].get("data")))
    r.check("HTML disfrazado de PDF", 400, subir("/cv", est1, {}, "cv.pdf", b"<html></html>", "application/pdf")[0])
    r.check("imagen en lugar de PDF", 400, subir("/cv", est1, {}, "cv.png", PNG_MINIMO, "image/png")[0])
    r.check("más de 5 MB", 400, subir("/cv", est1, {}, "cv.pdf", PDF_MINIMO + b"0" * (5 * 1024 * 1024), "application/pdf")[0])
    r.check("una empresa no puede subir CV", 403, subir("/cv", emp1, {}, "cv.pdf", PDF_MINIMO, "application/pdf")[0])
    st, cuerpo = subir("/cv", est1, {}, "CV Ana García.pdf", PDF_MINIMO, "application/pdf")
    cv = cuerpo.get("data") or {}
    r.check("estudiante1 sube su CV (oculto por defecto)", (200, "CV Ana García.pdf", False),
            (st, cv.get("nombreArchivo"), cv.get("visibleEmpresas")))
    r.check("la respuesta no expone URL ni publicId", (False, False), ("url" in cv, "publicId" in cv))
    public_id = sql(f"SELECT public_id FROM curriculums WHERE usuario_id = {id_est1}")
    r.check("guardado privado en Cloudinary", True, existe_en_cloudinary(public_id), public_id)

    r.seccion("Quién puede ver el CV (oculto)")
    st, contenido, tipo = descargar(archivo_cv, est1)
    r.check("el propio estudiante (PDF íntegro)", (200, True), (st, contenido == PDF_MINIMO))
    r.check("coordinación", 200, descargar(archivo_cv, coord)[0])
    r.check("empresa a la que postuló", 200, descargar(archivo_cv, emp1)[0])
    r.check("otra empresa (no postuló y está oculto)", 403, descargar(archivo_cv, emp2)[0])
    r.check("otro estudiante", 403, descargar(archivo_cv, est2)[0])
    descargar(archivo_cv, emp1)
    # Solo los de empresa1: puede haber avisos previos de otras empresas (pruebas a mano)
    avisos = sql(f"SELECT COUNT(*) FROM notificaciones WHERE usuario_id = {id_est1} AND mensaje = 'Tech Solutions SAC vio tu CV'")
    r.check("el estudiante recibe 1 aviso (no uno por visita)", "1", avisos)
    st, cuerpo = llamar("GET", "/solicitudes/mis-solicitudes", emp1)
    sol2 = next((s for s in (cuerpo.get("data") or []) if s["id"] == 2), {})
    r.check("la solicitud indica que tiene CV", True, (sol2.get("estudiante") or {}).get("tieneCv"))

    r.seccion("Directorio de talento y visibilidad")
    r.check("oculto: no aparece en talento", [], _talento(emp2))
    r.check("solo las empresas ven talento", (403, 403), (_talento(est1), _talento(coord)))
    st, cuerpo = llamar("PATCH", "/cv/visibilidad", est1, {"visible": True})
    r.check("el estudiante lo hace visible (con fecha de consentimiento)", (200, True, True),
            (st, (cuerpo.get("data") or {}).get("visibleEmpresas"), bool((cuerpo.get("data") or {}).get("consentimientoEn"))))
    r.check("aparece en talento", [id_est1], _talento(emp2))
    r.check("ahora otra empresa puede verlo", 200, descargar(archivo_cv, emp2)[0])
    r.check("otro estudiante sigue sin poder", 403, descargar(archivo_cv, est2)[0])

    crear_institucion_prueba("empresa.prueba@test.com", "Empresa Prueba", "EMPRESA")
    emp_otra, _, _, _ = login("empresa.prueba@test.com", "admin123")
    r.check("empresa de otra institución: no lo ve en talento", [], _talento(emp_otra))
    r.check("empresa de otra institución: no puede abrirlo", 404, descargar(archivo_cv, emp_otra)[0])

    llamar("PATCH", "/cv/visibilidad", est1, {"visible": False})
    r.check("oculto otra vez: desaparece de talento", [], _talento(emp2))
    r.check("y la otra empresa pierde el acceso", 403, descargar(archivo_cv, emp2)[0])

    r.seccion("Reemplazar y eliminar")
    st, _ = subir("/cv", est1, {}, "CV nuevo.pdf", PDF_MINIMO, "application/pdf")
    r.check("reemplazar mantiene un solo CV", (200, "1"), (st, sql(f"SELECT COUNT(*) FROM curriculums WHERE usuario_id = {id_est1}")))
    r.check("eliminar", 200, llamar("DELETE", "/cv", est1)[0])
    r.check("ya no existe en Cloudinary", False, existe_en_cloudinary(public_id))
    r.check("ni en la BD", (200, None), (llamar("GET", "/cv/mio", est1)[0], llamar("GET", "/cv/mio", est1)[1].get("data")))
    r.check("la empresa ya no puede abrirlo", 404, descargar(archivo_cv, emp1)[0])
