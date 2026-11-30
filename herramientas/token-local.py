"""Genera un token local (HS256) para probar la API sin pasar por Google. SOLO DESARROLLO.

El backend lo acepta únicamente con el perfil dev y la misma clave (VRI_CLAVE_TOKENS_LOCALES) que este
script lee del entorno o del archivo .env de la raíz del proyecto. El correo debe existir como usuario
activo en la base: el token solo reemplaza a Google, no a los permisos.

Uso:
    python herramientas/token-local.py danielp@unicauca.edu.co          # token de 8 horas
    python herramientas/token-local.py ana@unicauca.edu.co --horas 1
    python herramientas/token-local.py --nueva-clave                    # clave aleatoria para .env

Luego: Authorization: Bearer <token>  (en Postman, variable {{token}} de la colección).
Solo usa la biblioteca estándar de Python.
"""

import argparse
import base64
import hashlib
import hmac
import json
import os
import secrets
import sys
import time
from pathlib import Path

CLIENT_ID_POR_DEFECTO = "25214454046-i2uktrrb8nuo3dqnufnssb3qrfd3769u.apps.googleusercontent.com"
EMISOR_LOCAL = "vri-local"  # ConfiguracionTokens.EMISOR_LOCAL
RAIZ = Path(__file__).resolve().parent.parent


def leer_env(nombre):
    if os.environ.get(nombre):
        return os.environ[nombre]
    archivo = RAIZ / ".env"
    if archivo.exists():
        for linea in archivo.read_text(encoding="utf-8").splitlines():
            linea = linea.strip()
            if linea and not linea.startswith("#") and "=" in linea:
                clave, valor = linea.split("=", 1)
                if clave.strip() == nombre:
                    return valor.strip().strip('"').strip("'")
    return None


def b64(datos):
    return base64.urlsafe_b64encode(datos).rstrip(b"=").decode("ascii")


def token(correo, horas, clave, client_id):
    ahora = int(time.time())
    cabecera = {"alg": "HS256", "typ": "JWT"}
    cuerpo = {
        "iss": EMISOR_LOCAL,
        "aud": client_id,
        "sub": "local:" + correo,
        "email": correo,
        "email_verified": True,
        "hd": correo.split("@", 1)[1],
        "iat": ahora,
        "exp": ahora + int(horas * 3600),
    }
    firmar = b64(json.dumps(cabecera, separators=(",", ":")).encode()) + "." + b64(
        json.dumps(cuerpo, separators=(",", ":")).encode())
    firma = hmac.new(clave.encode("utf-8"), firmar.encode("ascii"), hashlib.sha256).digest()
    return firmar + "." + b64(firma)


def main():
    parser = argparse.ArgumentParser(description="Token local de desarrollo para la API de contratación VRI")
    parser.add_argument("correo", nargs="?", help="correo @unicauca.edu.co de un usuario activo")
    parser.add_argument("--horas", type=float, default=8, help="vigencia en horas (por defecto 8)")
    parser.add_argument("--nueva-clave", action="store_true", help="imprime una clave aleatoria para el .env")
    args = parser.parse_args()

    if args.nueva_clave:
        print("VRI_CLAVE_TOKENS_LOCALES=" + secrets.token_urlsafe(48))
        return
    if not args.correo or "@" not in args.correo:
        parser.error("indique el correo del usuario")
    clave = leer_env("VRI_CLAVE_TOKENS_LOCALES")
    if not clave or len(clave.encode("utf-8")) < 32:
        sys.exit("Falta VRI_CLAVE_TOKENS_LOCALES (32 caracteres o más) en el entorno o en .env; "
                 "genérela con --nueva-clave")
    client_id = leer_env("GOOGLE_CLIENT_ID") or CLIENT_ID_POR_DEFECTO
    print(token(args.correo.strip().lower(), args.horas, clave, client_id))


if __name__ == "__main__":
    main()
