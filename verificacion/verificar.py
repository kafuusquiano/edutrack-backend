"""Ejecuta las suites de verificación de EduTrack contra el backend local.

Uso:   python verificacion/verificar.py                 (todas)
       python verificacion/verificar.py permisos admin  (solo esas)

Cada suite modifica la BD local (cambia estados, crea cuentas...) y al terminar se restaura
el estado anterior, aunque la suite falle. Ver verificacion/README.md.
"""
import sys
import urllib.request

import comun
import suite_admin
import suite_aislamiento
import suite_archivos
import suite_ciclo
import suite_ofertas
import suite_plataforma
import suite_comunicacion
import suite_contacto
import suite_cv
import suite_dtos
import suite_permisos
import suite_seguridad
import suite_supervisor
import suite_modulos

SUITES = [suite_aislamiento, suite_permisos, suite_dtos, suite_supervisor, suite_admin, suite_archivos, suite_cv, suite_contacto, suite_seguridad, suite_comunicacion, suite_ciclo, suite_plataforma, suite_ofertas, suite_modulos]

USUARIOS_SEEDER = ["admin@edutrack.com", "coordinador@edutrack.com", "empresa1@test.com", "empresa2@test.com",
                   "estudiante1@test.com", "estudiante2@test.com", "estudiante3@test.com"]
SOLICITUDES_SEEDER = "1:PENDIENTE,2:EN_CURSO,3:FINALIZADA,4:RECHAZADA"


def precondiciones():
    """Devuelve la lista de problemas que impiden ejecutar las suites."""
    problemas = []
    salud = comun.API.removesuffix("/api") + "/actuator/health"
    try:
        urllib.request.urlopen(salud, timeout=5)
    except Exception:
        problemas.append(f"El backend no responde en {salud}. Arráncalo como indica verificacion/README.md.")
        return problemas
    try:
        version = comun.sql("SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1")
    except Exception as e:
        return problemas + [f"No se pudo consultar MySQL ({e}). Revisa DB_URL/DB_USER/DB_PASSWORD en .env y MYSQL_BIN."]
    if not version or int(version) < 4:
        problemas.append(f"La BD está en la migración V{version}; se necesita V4 o superior (arranca el backend una vez).")
    existentes = set(comun.sql("SELECT email FROM usuarios").splitlines())
    faltan = [u for u in USUARIOS_SEEDER if u not in existentes]
    if faltan:
        problemas.append(f"Faltan usuarios del seeder: {', '.join(faltan)}. "
                         "Reinicia la BD local (ver README del backend) o crea admin@edutrack.com.")
    solicitudes = comun.sql("SELECT GROUP_CONCAT(id, ':', estado ORDER BY id) FROM solicitudes WHERE id <= 4")
    if solicitudes != SOLICITUDES_SEEDER:
        problemas.append(f"Las solicitudes 1-4 no están en el estado del seeder ({solicitudes}).")
    return problemas


def main():
    pedidas = set(sys.argv[1:])
    suites = [s for s in SUITES if not pedidas or s.NOMBRE in pedidas]
    if pedidas - {s.NOMBRE for s in SUITES}:
        sys.exit(f"Suites disponibles: {', '.join(s.NOMBRE for s in SUITES)}")

    problemas = precondiciones()
    if problemas:
        print("No se puede verificar:")
        for p in problemas:
            print(f"  - {p}")
        sys.exit(2)

    resumen = []
    for suite in suites:
        print(f"\n════ {suite.NOMBRE}: {suite.__doc__.strip()}")
        foto = comun.foto()
        r = comun.Resultados()
        try:
            if hasattr(suite, "preparar"):
                suite.preparar()
            suite.ejecutar(r)
        except Exception as e:
            r.check("la suite terminó sin errores", "sin excepción", f"{type(e).__name__}: {e}")
        finally:
            comun.restaurar(foto)
        resumen.append((suite.NOMBRE, r.ok, r.total))

    print("\n════ Resumen")
    for nombre, ok, total in resumen:
        print(f"  {'OK   ' if ok == total else 'FALLA'} {nombre:<12} {ok}/{total}")
    total_ok, total = sum(x[1] for x in resumen), sum(x[2] for x in resumen)
    print(f"  {total_ok}/{total} comprobaciones OK")
    sys.exit(0 if total_ok == total else 1)


if __name__ == "__main__":
    main()
