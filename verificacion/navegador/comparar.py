"""Compara dos recorridos del navegador: misma URL, títulos, menú y cantidad de botones/enlaces/campos; sin errores."""
import json
import sys

base = json.load(open(sys.argv[1], encoding="utf-8"))
nuevo = json.load(open(sys.argv[2], encoding="utf-8"))
diferencias = 0
for pantalla, b in base.items():
    n = nuevo.get(pantalla)
    if n is None:
        print(f"FALTA   {pantalla}")
        diferencias += 1
        continue
    problemas = []
    for campo in ("url", "titulos", "botones", "enlaces", "campos", "menu"):
        if b[campo] != n[campo]:
            problemas.append(f"{campo}: {b[campo]} -> {n[campo]}")
    errores = [e for e in n["errores"] if "GSI_LOGGER" not in e]
    if errores:
        problemas.append(f"errores: {errores}")
    if n["errorPantalla"] or n["vacia"]:
        problemas.append("pantalla de error o vacía")
    if problemas:
        diferencias += 1
        print(f"DIFIERE {pantalla}")
        for p in problemas:
            print("        ", str(p)[:400])
for pantalla in nuevo:
    if pantalla not in base:
        print(f"NUEVA   {pantalla}")
print(f"\n{len(base)} pantallas comparadas · {diferencias} con diferencias")
