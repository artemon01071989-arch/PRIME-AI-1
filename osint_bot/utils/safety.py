import ipaddress
import re

TARGET_TYPES = {"domain", "email", "phone", "ip", "username"}
ENGINES = {"theHarvester", "SpiderFoot", "recon-ng"}


def validate_target(target_type: str, raw: str) -> str:
    value = raw.strip()
    if target_type == "domain":
        value = value.lower().rstrip(".")
        if not re.fullmatch(r"(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}", value):
            raise ValueError("Вкажіть повний публічний домен, наприклад example.com.")
        return value
    if target_type == "email":
        if not re.fullmatch(r"[^\\s@]{1,64}@[^\\s@]{1,190}\\.[A-Za-z]{2,63}", value):
            raise ValueError("Некоректний формат email.")
        return value
    if target_type == "phone":
        if not re.fullmatch(r"\\+?[0-9 ()-]{7,24}", value):
            raise ValueError("Вкажіть номер у міжнародному форматі.")
        return re.sub(r"[ ()-]", "", value)
    if target_type == "ip":
        try:
            address = ipaddress.ip_address(value)
        except ValueError as exc:
            raise ValueError("Некоректна IP-адреса.") from exc
        if not address.is_global:
            raise ValueError("Дозволені лише публічні глобальні IP-адреси.")
        return str(address)
    if target_type == "username":
        if not re.fullmatch(r"[A-Za-z0-9_.@-]{2,80}", value):
            raise ValueError("Username містить непідтримувані символи.")
        return value
    raise ValueError("Тип цілі не підтримується.")


def parse_scan_command(text: str):
    parts = text.strip().split()
    if len(parts) not in {3, 4}:
        raise ValueError("Формат: /scan тип ціль [інструменти через кому].")
    target_type = parts[1].lower()
    if target_type not in TARGET_TYPES:
        raise ValueError("Тип: domain, email, phone, ip або username.")
    target = validate_target(target_type, parts[2])
    engines = [x.strip() for x in (parts[3].split(",") if len(parts) == 4 else ["SpiderFoot"])]
    if not engines or any(x not in ENGINES for x in engines) or len(set(engines)) != len(engines):
        raise ValueError("Інструменти: theHarvester, SpiderFoot, recon-ng.")
    if target_type != "domain" and any(x in engines for x in {"theHarvester", "recon-ng"}):
        raise ValueError("theHarvester і recon-ng доступні лише для доменів.")
    return target_type, target, engines


def safe_url(value: str) -> bool:
    return bool(re.fullmatch(r"https?://[^\\s<>\\"']+", value, re.IGNORECASE))
