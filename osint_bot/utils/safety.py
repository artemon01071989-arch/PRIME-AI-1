import re

TARGET_TYPES = {'domain', 'email', 'phone', 'ip', 'username'}
ENGINES = {'theHarvester', 'SpiderFoot', 'recon-ng'}

def parse_scan_command(text: str):
    parts = text.strip().split()
    if len(parts) < 3:
        raise ValueError('Формат: /scan тип ціль [інструменти через кому].')
    target_type, target = parts[1].lower(), parts[2]
    if target_type not in TARGET_TYPES:
        raise ValueError('Тип: domain, email, phone, ip або username.')
    engines = [x.strip() for x in (parts[3].split(',') if len(parts) > 3 else ['SpiderFoot'])]
    if not engines or any(x not in ENGINES for x in engines) or len(set(engines)) != len(engines):
        raise ValueError('Інструменти: theHarvester, SpiderFoot, recon-ng.')
    if target_type != 'domain' and any(x in engines for x in {'theHarvester', 'recon-ng'}):
        raise ValueError('theHarvester і recon-ng доступні лише для доменів.')
    if len(target) > 253 or any(ch in target for ch in '\r\n\0'):
        raise ValueError('Некоректна ціль.')
    return target_type, target, engines

def safe_url(value: str) -> bool:
    return bool(re.match(r'^https?://[^\s<>]+$', value, re.IGNORECASE))
