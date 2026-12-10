from __future__ import annotations

import ipaddress
import os
import re
import shutil
import subprocess
import tempfile
import threading
import time
import uuid
from concurrent.futures import ThreadPoolExecutor
from typing import Any
from urllib.parse import urlparse

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field, field_validator

app = FastAPI(title="PRIME AI OSINT Gateway", version="0.1.0")
API_KEY = os.environ.get("PRIME_OSINT_API_KEY", "")
MAX_SECONDS = max(30, min(int(os.environ.get("PRIME_OSINT_MAX_SECONDS", "240")), 600))
POOL = ThreadPoolExecutor(max_workers=2)
LOCK = threading.Lock()
SCANS: dict[str, dict[str, Any]] = {}
TOOLS = {
    "theHarvester": ("/opt/theHarvester/theHarvester.py", "theHarvester"),
    "SpiderFoot": ("/opt/spiderfoot/sf.py", "sf.py"),
    "recon-ng": ("/opt/recon-ng/recon-ng", "recon-ng"),
}
PASSIVE_SPIDERFOOT_MODULES = "sfp_dnsresolve,sfp_whois,sfp_crt,sfp_search_engine_web"


def tool_path(name: str) -> str | None:
    for candidate in TOOLS[name]:
        if os.path.isfile(candidate) and os.access(candidate, os.X_OK):
            return candidate
    return shutil.which(TOOLS[name][1])


def engine_report() -> dict[str, dict[str, Any]]:
    return {
        "theHarvester": {"installed": tool_path("theHarvester") is not None, "scope": "пасивні доменні джерела; тільки domain"},
        "SpiderFoot": {"installed": tool_path("SpiderFoot") is not None, "scope": "пасивний allowlist; domain/email/phone/ip/username"},
        "recon-ng": {"installed": tool_path("recon-ng") is not None, "scope": "пасивні доменні модулі; тільки domain"},
    }


def auth(authorization: str | None = Header(default=None)) -> None:
    if not API_KEY or len(API_KEY) < 32:
        raise HTTPException(status_code=503, detail="Gateway admin has not configured a 32+ character API key.")
    supplied = (authorization or "").removeprefix("Bearer ").strip()
    import hmac
    if not hmac.compare_digest(supplied, API_KEY):
        raise HTTPException(status_code=401, detail="Invalid bearer token")


class ScanRequest(BaseModel):
    target: str = Field(min_length=2, max_length=253)
    target_type: str
    engines: list[str] = Field(min_length=1, max_length=3)
    consent_confirmed: bool
    scope: str = "self_or_consented"
    mode: str = "passive"

    @field_validator("target_type")
    @classmethod
    def valid_type(cls, value: str) -> str:
        if value not in {"domain", "email", "phone", "ip", "username"}:
            raise ValueError("Unsupported target type")
        return value

    @field_validator("engines")
    @classmethod
    def valid_engines(cls, value: list[str]) -> list[str]:
        allowed = set(TOOLS)
        if not value or any(x not in allowed for x in value) or len(set(value)) != len(value):
            raise ValueError("Unknown or duplicate engine")
        return value


def validate_target(value: str, kind: str) -> str:
    value = value.strip()
    if kind == "domain":
        domain = value.lower().rstrip(".")
        if len(domain) > 253 or not re.fullmatch(r"(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}", domain):
            raise HTTPException(400, "Enter a public fully-qualified domain name.")
        return domain
    if kind == "ip":
        try:
            address = ipaddress.ip_address(value)
        except ValueError:
            raise HTTPException(400, "Invalid IP address.")
        if not address.is_global:
            raise HTTPException(400, "Only public global IP addresses are accepted.")
        return str(address)
    if kind == "email":
        if not re.fullmatch(r"[^\s@]{1,64}@[^\s@]{1,190}\.[A-Za-z]{2,63}", value):
            raise HTTPException(400, "Invalid email format.")
        return value
    if kind == "phone":
        if not re.fullmatch(r"\+?[0-9 ()-]{7,24}", value):
            raise HTTPException(400, "Enter a phone number in international format.")
        return re.sub(r"[ ()-]", "", value)
    if not re.fullmatch(r"[A-Za-z0-9_.@-]{2,80}", value):
        raise HTTPException(400, "Username contains unsupported characters.")
    return value


def command_run(command: list[str], timeout: int) -> tuple[int, str]:
    completed = subprocess.run(command, capture_output=True, text=True, timeout=timeout, check=False,
                               env={**os.environ, "HOME": "/tmp", "PYTHONUNBUFFERED": "1"}, cwd="/tmp")
    output = (completed.stdout or "") + "\n" + (completed.stderr or "")
    return completed.returncode, output[-120000:]


def safe_findings(text: str, engine: str) -> list[dict[str, str]]:
    # Keep only source URLs as leads; never surface extracted personal details.
    urls = []
    for candidate in re.findall(r"https?://[^\s\]\[<>\"']+", text):
        candidate = candidate.rstrip(".,);")
        parsed = urlparse(candidate)
        if parsed.scheme in {"http", "https"} and parsed.hostname:
            urls.append(candidate)
    return [
        {"title": f"Публічне джерело {i + 1}", "value": url, "type": "source_url",
         "source": engine, "url": url, "confidence": "unverified"}
        for i, url in enumerate(dict.fromkeys(urls))
    ][:100]


def run_engine(name: str, target: str, kind: str) -> tuple[str, list[dict[str, str]], str]:
    executable = tool_path(name)
    if not executable:
        return name, [], "not_installed"
    if name in {"theHarvester", "recon-ng"} and kind != "domain":
        return name, [], "skipped: domain target required"
    try:
        if name == "theHarvester":
            code, output = command_run([executable, "-d", target, "-b", "crtsh"], MAX_SECONDS)
        elif name == "SpiderFoot":
            code, output = command_run([executable, "-s", target, "-u", "passive", "-o", "json"], MAX_SECONDS)
        else:
            workspace = "prime_ai_" + uuid.uuid4().hex[:8]
            script = (
                f"workspaces create {workspace}\n"
                "marketplace install recon/domains-hosts/hackertarget\n"
                "marketplace install recon/domains-hosts/certificate_transparency\n"
                "modules load recon/domains-hosts/hackertarget\n"
                f"options set SOURCE {target}\nrun\n"
                "modules load recon/domains-hosts/certificate_transparency\n"
                f"options set SOURCE {target}\nrun\nshow hosts\nexit\n"
            )
            with tempfile.NamedTemporaryFile("w", suffix=".rc", delete=False) as handle:
                handle.write(script)
                script_path = handle.name
            try:
                code, output = command_run([executable, "-r", script_path], MAX_SECONDS)
            finally:
                os.unlink(script_path)
        findings = safe_findings(output, name)
        state = "completed" if code == 0 else f"exit_{code}"
        if not findings and state == "completed":
            state = "completed_no_public_source_urls"
        return name, findings, state
    except subprocess.TimeoutExpired:
        return name, [], "timeout"
    except Exception as exc:
        return name, [], f"error: {type(exc).__name__}"


def execute_scan(scan_id: str) -> None:
    with LOCK:
        scan = SCANS.get(scan_id)
        if not scan:
            return
        scan["status"] = "running"
    findings: list[dict[str, str]] = []
    states: dict[str, str] = {}
    for engine in scan["engines"]:
        name, rows, state = run_engine(engine, scan["target"], scan["target_type"])
        findings.extend(rows)
        states[name] = state
    with LOCK:
        scan["findings"] = findings[:200]
        scan["engine_status"] = states
        scan["status"] = "completed" if any(v.startswith("completed") for v in states.values()) else "failed"
        scan["finished_at"] = int(time.time())


@app.get("/health")
def health() -> dict[str, Any]:
    return {"status": "ok", "service": "PRIME AI OSINT Gateway", "engines": engine_report(),
            "mode": "passive", "api_key_configured": bool(API_KEY and len(API_KEY) >= 32)}


@app.get("/v1/capabilities", dependencies=[Depends(auth)])
def capabilities() -> dict[str, Any]:
    return {"engines": engine_report(), "target_types": ["domain", "email", "phone", "ip", "username"],
            "mode": "passive", "finding_policy": "source URLs only; no private identity/address/photo enrichment"}


@app.post("/v1/scans", dependencies=[Depends(auth)])
def start_scan(request: ScanRequest) -> dict[str, str]:
    if not request.consent_confirmed or request.scope != "self_or_consented" or request.mode != "passive":
        raise HTTPException(403, "Explicit self/consented scope and passive mode are required.")
    target = validate_target(request.target, request.target_type)
    if request.target_type != "domain" and any(x in request.engines for x in ("theHarvester", "recon-ng")):
        raise HTTPException(400, "theHarvester and recon-ng are enabled only for domain targets.")
    scan_id = uuid.uuid4().hex
    with LOCK:
        SCANS[scan_id] = {"scan_id": scan_id, "status": "queued", "target": target,
                          "target_type": request.target_type, "engines": request.engines,
                          "findings": [], "engine_status": {}, "created_at": int(time.time())}
    POOL.submit(execute_scan, scan_id)
    return {"scan_id": scan_id}


@app.get("/v1/scans/{scan_id}", dependencies=[Depends(auth)])
def get_scan(scan_id: str) -> dict[str, Any]:
    with LOCK:
        scan = SCANS.get(scan_id)
        if not scan:
            raise HTTPException(404, "Scan not found or Gateway restarted.")
        return dict(scan)
