from __future__ import annotations

import ipaddress
import json
import os
import re
import subprocess
import threading
import time
import uuid
from pathlib import Path
from typing import Any

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

app = FastAPI(title="PRIME AI OSINT Gateway", version="1.0.0")
DATA = Path(os.getenv("DATA_DIR", "/data"))
RUNS = DATA / "runs"
RUNS.mkdir(parents=True, exist_ok=True)
API_KEY = os.getenv("PRIME_OSINT_API_KEY", "")
TIMEOUT = max(30, min(int(os.getenv("PRIME_OSINT_SCAN_TIMEOUT", "240")), 900))
LOCK = threading.Lock()
SCANS: dict[str, dict[str, Any]] = {}

THEHARVESTER = os.getenv("THEHARVESTER_BIN", "/opt/theHarvester/.venv/bin/theHarvester")
SPIDERFOOT_PY = os.getenv("SPIDERFOOT_PYTHON", "/opt/venvs/spiderfoot/bin/python")
RECONNG_PY = os.getenv("RECONNG_PYTHON", "/opt/venvs/reconng/bin/python")


def auth(authorization: str | None = Header(default=None)) -> None:
    if not API_KEY or API_KEY.startswith("REPLACE_"):
        raise HTTPException(503, "Gateway API key is not configured on the server")
    if authorization != f"Bearer {API_KEY}":
        raise HTTPException(401, "Invalid gateway token")


def tool_status() -> dict[str, dict[str, Any]]:
    return {
        "theHarvester": {"installed": Path(THEHARVESTER).exists(), "scope": "domain"},
        "SpiderFoot": {"installed": Path(SPIDERFOOT_PY).exists(), "scope": "domain,email,phone,ip,username"},
        "recon-ng": {"installed": Path(RECONNG_PY).exists(), "scope": "domain"},
    }


class ScanRequest(BaseModel):
    target: str = Field(min_length=3, max_length=253)
    target_type: str = Field(pattern="^(domain|email|phone|ip|username)$")
    engines: list[str] = Field(min_length=1, max_length=3)
    consent_confirmed: bool
    scope: str = "self_or_consented"
    mode: str = "passive"


def validate_target(value: str, kind: str) -> str:
    value = value.strip()
    if kind == "domain":
        candidate = value.lower().rstrip(".")
        if len(candidate) > 253 or not re.fullmatch(r"(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}", candidate):
            raise HTTPException(422, "Enter a valid domain name")
        return candidate
    if kind == "email":
        if not re.fullmatch(r"[^\s@]{1,64}@[^ \s@]+\.[A-Za-z]{2,63}", value):
            raise HTTPException(422, "Enter a valid email address")
        return value.lower()
    if kind == "phone":
        compact = re.sub(r"[\s().-]", "", value)
        if not re.fullmatch(r"\+[1-9][0-9]{6,14}", compact):
            raise HTTPException(422, "Enter an international phone number, e.g. +380...")
        return compact
    if kind == "ip":
        try:
            return str(ipaddress.ip_address(value))
        except ValueError:
            raise HTTPException(422, "Enter a valid IP address")
    if not re.fullmatch(r"[A-Za-z0-9_.-]{2,64}", value):
        raise HTTPException(422, "Username may contain letters, digits, dot, underscore and hyphen")
    return value


def run_process(args: list[str], cwd: str | None = None) -> tuple[int, str]:
    result = subprocess.run(
        args, cwd=cwd, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT, text=True, timeout=TIMEOUT, check=False,
        env={**os.environ, "PYTHONUNBUFFERED": "1"}
    )
    return result.returncode, result.stdout[-60000:]


def normalize_spiderfoot(raw: str) -> list[dict[str, Any]]:
    try:
        parsed = json.loads(raw)
    except Exception:
        return [{"type": "engine_output", "title": "SpiderFoot output", "value": raw[-8000:],
                 "source": "SpiderFoot", "url": "", "confidence": "unverified"}] if raw.strip() else []
    rows = parsed if isinstance(parsed, list) else parsed.get("data", []) if isinstance(parsed, dict) else []
    out = []
    for row in rows[:500]:
        if isinstance(row, dict):
            value = str(row.get("data") or row.get("value") or row.get("result") or "").strip()
            if value:
                out.append({
                    "type": str(row.get("type") or row.get("eventType") or "finding"),
                    "title": str(row.get("module") or row.get("type") or "SpiderFoot finding")[:180],
                    "value": value[:3000],
                    "source": str(row.get("module") or "SpiderFoot")[:120],
                    "url": str(row.get("source") or "")[:1000],
                    "confidence": "unverified"
                })
    return out


def run_spiderfoot(target: str, kind: str) -> tuple[list[dict[str, Any]], str]:
    event_types = {"domain": "DOMAIN_NAME", "email": "EMAILADDR", "phone": "PHONE_NUMBER",
                   "ip": "IP_ADDRESS", "username": "USERNAME"}
    command = [SPIDERFOOT_PY, "/opt/spiderfoot/sf.py", "-s", target, "-t", event_types[kind],
               "-u", "passive", "-o", "json", "-q"]
    code, output = run_process(command, cwd="/opt/spiderfoot")
    return normalize_spiderfoot(output), f"exit={code}; {output[-1200:]}"


def run_theharvester(target: str, run_dir: Path) -> tuple[list[dict[str, Any]], str]:
    output_base = run_dir / "theharvester"
    command = [THEHARVESTER, "-d", target, "-b", "crtsh,certspotter,commoncrawl", "-f", str(output_base)]
    code, output = run_process(command, cwd="/opt/theHarvester")
    findings: list[dict[str, Any]] = []
    for file in run_dir.glob("theharvester*"):
        try:
            raw = file.read_text(errors="replace")
            if file.suffix == ".jsonl":
                rows = [json.loads(line) for line in raw.splitlines() if line.strip()]
            elif file.suffix == ".json":
                doc = json.loads(raw)
                rows = []
                if isinstance(doc, dict):
                    for key, values in doc.items():
                        if isinstance(values, list):
                            rows.extend({"type": key, "value": v} for v in values)
            else:
                continue
            for row in rows[:500]:
                value = str(row.get("value") or row.get("data") or row.get("host") or "").strip() if isinstance(row, dict) else str(row).strip()
                if value:
                    findings.append({"type": str(row.get("type", "domain_artifact")) if isinstance(row, dict) else "artifact",
                                     "title": "theHarvester finding", "value": value[:3000],
                                     "source": "theHarvester", "url": "", "confidence": "unverified"})
        except Exception:
            continue
    return findings, f"exit={code}; {output[-1200:]}"


def run_reconng(target: str, run_dir: Path) -> tuple[list[dict[str, Any]], str]:
    workspace = "prime_" + uuid.uuid4().hex[:10]
    script = run_dir / "reconng.rc"
    script.write_text(
        "marketplace install recon/domains-hosts/hackertarget\n"
        "modules load recon/domains-hosts/hackertarget\n"
        f"options set SOURCE {target}\n"
        "run\nshow hosts\nexit\n",
        encoding="utf-8"
    )
    command = [RECONNG_PY, "/opt/recon-ng/recon-ng", "-w", workspace, "-r", str(script),
               "--no-version", "--no-analytics"]
    code, output = run_process(command, cwd="/opt/recon-ng")
    findings = []
    if output.strip():
        findings.append({"type": "recon_report", "title": "recon-ng passive domain module output",
                         "value": output[-10000:], "source": "recon-ng", "url:": "",
                         "confidence": "unverified"})
    return findings, f"exit={code}; {output[-1200:]}"


def execute_scan(scan_id: str, target: str, kind: str, engines: list[str]) -> None:
    run_dir = RUNS / scan_id
    run_dir.mkdir(parents=True, exist_ok=True)
    findings: list[dict[str, Any]] = []
    diagnostics: dict[str, str] = {}
    with LOCK:
        SCANS[scan_id]["status"] = "running"
    runners = {
        "SpiderFoot": lambda: run_spiderfoot(target, kind),
        "theHarvester": lambda: run_theharvester(target, run_dir),
        "recon-ng": lambda: run_reconng(target, run_dir),
    }
    for engine in engines:
        if engine not in runners:
            diagnostics[engine] = "unknown engine"
            continue
        if engine in ("theHarvester", "recon-ng") and kind != "domain":
            diagnostics[engine] = "This engine supports domain targets only; skipped."
            continue
        if not tool_status()[engine]["installed"]:
            diagnostics[engine] = "Engine executable is missing in the server image."
            continue
        try:
            rows, note = runners[engine]()
            findings.extend(rows)
            diagnostics[engine] = note
        except subprocess.TimeoutExpired:
            diagnostics[engine] = f"Stopped after {TIMEOUT}s timeout"
        except Exception as exc:
            diagnostics[engine] = f"{type(exc).__name__}: {str(exc)[:400]}"
    unique = {}
    for item in findings:
        key = (item.get("type"), item.get("value"))
        unique[key] = item
    with LOCK:
        SCANS[scan_id].update({"status": "completed", "findings": list(unique.values())[:1000],
                               "engine_status": diagnostics, "completed_at": int(time.time())})


@app.get("/health")
def health() -> dict[str, Any]:
    return {"service": "prime-osint-gateway", "status": "ok", "engines": tool_status()}


@app.get("/v1/capabilities", dependencies=[Depends(auth)])
def capabilities() -> dict[str, Any]:
    return {"engines": tool_status(), "target_types": ["domain", "email", "phone", "ip", "username"],
            "mode": "passive"}


@app.post("/v1/scans", dependencies=[Depends(auth)])
def create_scan(request: ScanRequest) -> dict[str, Any]:
    if not request.consent_confirmed or request.scope != "self_or_consented":
        raise HTTPException(403, "Confirm that the target is yours or you have explicit consent")
    if request.mode != "passive":
        raise HTTPException(403, "Only passive collection is enabled in this mobile integration")
    allowed = {"theHarvester", "SpiderFoot", "recon-ng"}
    if any(engine not in allowed for engine in request.engines):
        raise HTTPException(422, "Unknown engine")
    if "SpiderFoot" not in request.engines and request.target_type != "domain":
        raise HTTPException(422, "Phone/email/IP/username scans require SpiderFoot")
    target = validate_target(request.target, request.target_type)
    scan_id = uuid.uuid4().hex
    with LOCK:
        SCANS[scan_id] = {"scan_id": scan_id, "target": target, "target_type": request.target_type,
                          "status": "queued", "created_at": int(time.time()), "findings": [],
                          "engine_status": {}, "scope": "self_or_consented", "mode": "passive"}
    threading.Thread(target=execute_scan, args=(scan_id, target, request.target_type, request.engines),
                     daemon=True).start()
    return {"scan_id": scan_id, "status": "queued", "target": target, "target_type": request.target_type}


@app.get("/v1/scans/{scan_id}", dependencies=[Depends(auth)])
def get_scan(scan_id: str) -> dict[str, Any]:
    with LOCK:
        scan = SCANS.get(scan_id)
        if not scan:
            raise HTTPException(404, "Scan not found or gateway restarted")
        return dict(scan)
