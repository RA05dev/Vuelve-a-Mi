"""Carga la credencial únicamente en Secrets de Supabase, sin mostrarla."""
import argparse
import base64
import json
import os
from pathlib import Path
import subprocess
import tempfile

PROJECT_REF = "obqvmdvrxhgdijktvfqz"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--credential", type=Path, required=True)
    parser.add_argument("--cli", required=True, help="Ruta al ejecutable oficial de Supabase")
    args = parser.parse_args()
    account = json.loads(args.credential.read_text())
    if account.get("project_id") != "vuelve-a-mi" or account.get("type") != "service_account":
        raise SystemExit("La credencial no pertenece al proyecto esperado.")
    if not account.get("private_key") or not account.get("client_email"):
        raise SystemExit("Credencial incompleta.")
    encoded = base64.b64encode(json.dumps(account, ensure_ascii=True).encode()).decode()
    # NamedTemporaryFile creates a private 0600 file and deletes it on exit.
    with tempfile.NamedTemporaryFile(mode="w", suffix=".secrets.env") as envfile:
        os.chmod(envfile.name, 0o600)
        envfile.write("FIREBASE_SERVICE_ACCOUNT_B64=" + encoded + "\n")
        envfile.flush()
        result = subprocess.run(
            [args.cli, "secrets", "set", "--project-ref", PROJECT_REF, "--env-file", envfile.name],
            capture_output=True, text=True,
        )
        if result.returncode:
            # Raw CLI output is intentionally not printed when handling a secret.
            raise SystemExit("No se guardó el secreto. Comprueba el login de Supabase y los permisos del proyecto.")
    print("Secreto de Firebase configurado en Supabase. Archivo temporal eliminado.")


if __name__ == "__main__":
    main()
