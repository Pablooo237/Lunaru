#!/usr/bin/env python3
"""
Migra clientas y citas de la app vieja de Nikitas Nails (proyecto
`nikitas-nails`) al negocio nuevo en Control Financiero (`control-financiero-saas`).

- Clientas: solo las que tienen teléfono.
- Citas: solo desde el 1 de diciembre de 2026 en adelante.
- Reutiliza los IDs originales para que se pueda correr más de una vez.
- Sin fecha de nacimiento.
- Teléfonos normalizados a +593 99 999 9999.

Uso:
    python3 scripts/migrate_nikitas_clientes_citas.py            # dry-run
    python3 scripts/migrate_nikitas_clientes_citas.py --apply    # escribe
"""

from __future__ import annotations

import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter
from datetime import date, datetime
from pathlib import Path

OLD_PROJECT = "nikitas-nails"
NEW_PROJECT = "control-financiero-saas"
NEW_TENANT = "K8Aq3uU4LgNn24XtqfwkXEFTgMN2"
NEW_KAROL_STAFF_ID = "LDC3C3dKPI3Dne29OBbw"
SELECT_FROM = date(2026, 12, 1)

FIREBASE_CONFIG = Path.home() / ".config/configstore/firebase-tools.json"
BACKUP_DIR = Path("/home/pablo/Documentos/backups")

APPLY = "--apply" in sys.argv


def refresh_firebase_token() -> str:
    # Un comando de Firebase renueva el access token en la configuración del CLI.
    try:
        subprocess.run(
            ["firebase", "projects:list", "--json"],
            cwd=Path(__file__).resolve().parent.parent,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            timeout=90,
            check=False,
        )
    except Exception:
        pass

    config = json.loads(FIREBASE_CONFIG.read_text())
    token = config.get("tokens", {}).get("access_token", "")
    if not token:
        raise SystemExit("No hay access token de Firebase. Ejecuta `firebase login`.")
    return token


def api(method: str, url: str, token: str, body: dict | None = None) -> dict:
    data = None
    headers = {"Authorization": f"Bearer {token}"}
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        headers["Content-Type"] = "application/json"

    request = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=90) as response:
            raw = response.read()
            return json.loads(raw) if raw else {}
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        raise SystemExit(
            f"Error HTTP {error.code} en {url}\n{detail}\n"
            "Si es 401, ejecuta `firebase projects:list` y vuelve a correr el script."
        )


def fetch_collection(token: str, project: str, document_path: str) -> list[dict]:
    documents: list[dict] = []
    page_token = ""
    while True:
        url = (
            f"https://firestore.googleapis.com/v1/projects/{project}/databases/(default)/"
            f"documents/{document_path}?pageSize=500"
        )
        if page_token:
            url += f"&pageToken={urllib.parse.quote(page_token)}"
        payload = api("GET", url, token)
        documents.extend(payload.get("documents", []))
        page_token = payload.get("nextPageToken", "")
        if not page_token:
            break
    return documents


def string_field(fields: dict, name: str) -> str:
    return str(fields.get(name, {}).get("stringValue", "") or "")


def doc_id(document: dict) -> str:
    return document["name"].split("/")[-1]


def clean_text(value: str) -> str:
    return " ".join((value or "").split())


def normalize_phone(raw: str) -> str:
    digits = re.sub(r"\D", "", raw or "")
    if not digits:
        return ""

    national = ""
    if digits.startswith("593") and len(digits) == 12:
        national = digits[3:]
    elif digits.startswith("0") and len(digits) == 10:
        national = digits[1:]
    elif len(digits) == 9:
        national = digits

    if len(national) == 9:
        return f"+593 {national[0:2]} {national[2:5]} {national[5:]}"
    return (raw or "").strip()


def parse_old_date(raw: str) -> date | None:
    value = (raw or "").strip()
    for fmt in ("%d/%m/%Y", "%Y-%m-%d"):
        try:
            return datetime.strptime(value, fmt).date()
        except ValueError:
            continue
    return None


def normalize_time(raw: str) -> str | None:
    value = " ".join((raw or "").split()).upper()
    if not value:
        return None
    for fmt in ("%I:%M %p", "%H:%M"):
        try:
            parsed = datetime.strptime(value, fmt)
            return parsed.strftime("%I:%M %p")
        except ValueError:
            continue
    return None


def make_fields_strings(values: dict[str, str]) -> dict:
    return {key: {"stringValue": value} for key, value in values.items()}


def make_write(project: str, path: str, fields: dict) -> dict:
    return {
        "update": {
            "name": f"projects/{project}/databases/(default)/documents/{path}",
            "fields": fields,
        },
        "updateMask": {"fieldPaths": list(fields.keys())},
    }


def build_migration(token: str) -> tuple[list[dict], list[dict], dict]:
    old_client_docs = fetch_collection(token, OLD_PROJECT, "Clientes")
    old_cita_docs = fetch_collection(token, OLD_PROJECT, "Citas")
    new_client_docs = fetch_collection(
        token, NEW_PROJECT, f"negocios/{NEW_TENANT}/clientes"
    )
    new_cita_docs = fetch_collection(
        token, NEW_PROJECT, f"negocios/{NEW_TENANT}/citas"
    )

    imported_clients: dict[str, dict] = {}
    clients_by_phone: dict[str, str] = {}
    skipped_no_phone: list[dict] = []

    for document in old_client_docs:
        fields = document.get("fields", {})
        old_id = doc_id(document)
        nombre = clean_text(string_field(fields, "nombre"))
        apellido = clean_text(string_field(fields, "apellido"))
        celular = normalize_phone(string_field(fields, "telefono"))

        if not celular:
            skipped_no_phone.append(
                {"id": old_id, "nombre": nombre, "apellido": apellido}
            )
            continue

        imported_clients[old_id] = {
            "id": old_id,
            "nombre": nombre,
            "apellido": apellido,
            "celular": celular,
        }
        clients_by_phone.setdefault(celular, old_id)

    selected_citas: list[dict] = []
    skipped_old_dates: list[dict] = []
    invalid_dates: list[dict] = []
    invalid_times: list[dict] = []
    unlinked_citas = 0
    staff_counts: Counter[str] = Counter()

    for document in old_cita_docs:
        fields = document.get("fields", {})
        old_id = doc_id(document)
        fecha = parse_old_date(string_field(fields, "fecha"))
        if fecha is None:
            invalid_dates.append({"id": old_id, "fecha": string_field(fields, "fecha")})
            continue
        if fecha < SELECT_FROM:
            skipped_old_dates.append({"id": old_id, "fecha": fecha.isoformat()})
            continue

        hora = normalize_time(string_field(fields, "hora"))
        if hora is None:
            invalid_times.append({"id": old_id, "hora": string_field(fields, "hora")})
            continue

        old_client_id = string_field(fields, "cliente_id").strip()
        appointment_phone = normalize_phone(string_field(fields, "cliente_telefono"))
        linked_client_id = ""
        if old_client_id in imported_clients:
            linked_client_id = old_client_id
        elif appointment_phone and appointment_phone in clients_by_phone:
            linked_client_id = clients_by_phone[appointment_phone]

        linked_client = imported_clients.get(linked_client_id)
        cliente_nombre = clean_text(string_field(fields, "cliente_nombre"))
        if not cliente_nombre and linked_client:
            cliente_nombre = clean_text(
                f"{linked_client['nombre']} {linked_client['apellido']}"
            )
        if not cliente_nombre:
            cliente_nombre = "Cliente"

        cliente_celular = appointment_phone
        if not cliente_celular and linked_client:
            cliente_celular = linked_client["celular"]

        staff_name = clean_text(string_field(fields, "colaborador_nombre"))
        staff_key = staff_name.lower()
        if staff_key == "karol guerra":
            empleado_id = NEW_KAROL_STAFF_ID
            empleado_nombre = "Karol Guerra"
        else:
            empleado_id = ""
            empleado_nombre = staff_name
        staff_counts[empleado_nombre or "(sin personal)"] += 1

        if not linked_client_id:
            unlinked_citas += 1

        selected_citas.append(
            {
                "id": old_id,
                "clienteId": linked_client_id,
                "clienteNombre": cliente_nombre,
                "clienteCelular": cliente_celular,
                "servicio": clean_text(string_field(fields, "servicio")) or "Cita",
                "empleadoId": empleado_id,
                "empleadoNombre": empleado_nombre,
                "fecha": fecha.isoformat(),
                "hora": hora,
                "duracion": 60,
                "timestamp": int(datetime.now().timestamp() * 1000),
            }
        )

    warnings = {
        "old_clients": len(old_client_docs),
        "imported_clients": len(imported_clients),
        "skipped_no_phone": skipped_no_phone,
        "old_citas": len(old_cita_docs),
        "selected_citas": len(selected_citas),
        "skipped_old_dates": len(skipped_old_dates),
        "invalid_dates": invalid_dates,
        "invalid_times": invalid_times,
        "unlinked_citas": unlinked_citas,
        "staff_counts": dict(staff_counts),
        "new_clients_before": len(new_client_docs),
        "new_citas_before": len(new_cita_docs),
        "existing_client_ids": {doc_id(doc) for doc in new_client_docs},
        "existing_cita_ids": {doc_id(doc) for doc in new_cita_docs},
        "client_samples": list(imported_clients.values())[:8],
    }

    writes: list[dict] = []
    for client in imported_clients.values():
        writes.append(
            make_write(
                NEW_PROJECT,
                f"negocios/{NEW_TENANT}/clientes/{client['id']}",
                make_fields_strings(
                    {
                        "id": client["id"],
                        "nombre": client["nombre"],
                        "apellido": client["apellido"],
                        "celular": client["celular"],
                    }
                ),
            )
        )

    for cita in selected_citas:
        writes.append(
            make_write(
                NEW_PROJECT,
                f"negocios/{NEW_TENANT}/citas/{cita['id']}",
                {
                    "id": {"stringValue": cita["id"]},
                    "clienteId": {"stringValue": cita["clienteId"]},
                    "clienteNombre": {"stringValue": cita["clienteNombre"]},
                    "clienteCelular": {"stringValue": cita["clienteCelular"]},
                    "servicio": {"stringValue": cita["servicio"]},
                    "empleadoId": {"stringValue": cita["empleadoId"]},
                    "empleadoNombre": {"stringValue": cita["empleadoNombre"]},
                    "fecha": {"stringValue": cita["fecha"]},
                    "hora": {"stringValue": cita["hora"]},
                    "duracion": {"integerValue": str(cita["duracion"])},
                    "timestamp": {"integerValue": str(cita["timestamp"])},
                },
            )
        )

    return writes, selected_citas, warnings


def save_backup(token: str) -> Path:
    old_client_docs = fetch_collection(token, OLD_PROJECT, "Clientes")
    old_cita_docs = fetch_collection(token, OLD_PROJECT, "Citas")
    BACKUP_DIR.mkdir(parents=True, exist_ok=True)
    stamp = datetime.now().strftime("%Y%m%d-%H%M%S")
    path = BACKUP_DIR / f"nikitas-clientes-citas-{stamp}.json"
    path.write_text(
        json.dumps(
            {
                "source_project": OLD_PROJECT,
                "target_project": NEW_PROJECT,
                "target_tenant": NEW_TENANT,
                "clientes": old_client_docs,
                "citas": old_cita_docs,
            },
            ensure_ascii=False,
            indent=2,
        ),
        encoding="utf-8",
    )
    return path


def main() -> None:
    token = refresh_firebase_token()
    writes, citas, warnings = build_migration(token)

    print("=== DRY RUN / RESUMEN ===")
    print(f"Clientas viejas: {warnings['old_clients']}")
    print(f"Clientas a importar: {warnings['imported_clients']}")
    print(f"Clientas omitidas sin teléfono: {len(warnings['skipped_no_phone'])}")
    for client in warnings["skipped_no_phone"]:
        print(f"  - {client['nombre']} {client['apellido']} ({client['id']})")
    print(f"Citas viejas: {warnings['old_citas']}")
    print(f"Citas a importar (desde {SELECT_FROM}): {warnings['selected_citas']}")
    print(f"Citas omitidas por fecha anterior: {warnings['skipped_old_dates']}")
    print(f"Citas con fecha inválida: {len(warnings['invalid_dates'])}")
    print(f"Citas con hora inválida: {len(warnings['invalid_times'])}")
    print(f"Citas sin clienta vinculada: {warnings['unlinked_citas']}")
    print(f"Documentos existentes en destino: clientes={warnings['new_clients_before']} citas={warnings['new_citas_before']}")
    print("Personal en citas seleccionadas:")
    for name, count in warnings["staff_counts"].items():
        print(f"  - {name}: {count}")

    if warnings["client_samples"]:
        print("\nMuestra de clientas:")
        for client in warnings["client_samples"]:
            print(
                f"  - {client['nombre']} {client['apellido']} | {client['celular']} | {client['id']}"
            )

    if citas:
        print("\nMuestra de citas:")
        for cita in citas[:5]:
            print(
                f"  - {cita['fecha']} {cita['hora']} | {cita['clienteNombre']} | "
                f"{cita['servicio']} | {cita['empleadoNombre'] or '(sin personal)'}"
            )

    backup = save_backup(token)
    print(f"\nBackup guardado en: {backup}")

    if not APPLY:
        print("\nDry-run. No se escribió nada. Ejecuta con --apply para migrar.")
        return

    if not writes:
        print("No hay nada que escribir.")
        return

    print(f"\nEscribiendo {len(writes)} documentos en {NEW_PROJECT}...")
    api(
        "POST",
        f"https://firestore.googleapis.com/v1/projects/{NEW_PROJECT}/databases/(default)/documents:commit",
        token,
        {"writes": writes},
    )
    print("Migración aplicada.")

    final_clients = fetch_collection(
        token, NEW_PROJECT, f"negocios/{NEW_TENANT}/clientes"
    )
    final_citas = fetch_collection(
        token, NEW_PROJECT, f"negocios/{NEW_TENANT}/citas"
    )
    print(f"Verificación: clientes={len(final_clients)} citas={len(final_citas)}")


if __name__ == "__main__":
    main()
