import httpx
from config import settings

class GatewayError(RuntimeError):
    pass

def _headers():
    key = settings.osint_gateway_api_key
    if not key or len(key) < 32:
        raise GatewayError('Не налаштовано OSINT_GATEWAY_API_KEY (мінімум 32 символи).')
    return {'Authorization': f'Bearer {key}'}

async def gateway_health():
    async with httpx.AsyncClient(timeout=settings.request_timeout_seconds) as client:
        response = await client.get(f'{settings.gateway_url}/health')
        response.raise_for_status()
        return response.json()

async def start_scan(target_type: str, target: str, engines: list[str]) -> str:
    payload = {'target_type': target_type, 'target': target, 'engines': engines,
               'consent_confirmed': True, 'scope': 'self_or_consented', 'mode': 'passive'}
    async with httpx.AsyncClient(timeout=settings.request_timeout_seconds) as client:
        response = await client.post(f'{settings.gateway_url}/v1/scans', json=payload, headers=_headers())
        if response.is_error:
            raise GatewayError(f'Gateway {response.status_code}: {response.text[:400]}')
        return response.json()['scan_id']

async def get_scan(scan_id: str):
    async with httpx.AsyncClient(timeout=settings.request_timeout_seconds) as client:
        response = await client.get(f'{settings.gateway_url}/v1/scans/{scan_id}', headers=_headers())
        if response.is_error:
            raise GatewayError(f'Gateway {response.status_code}: {response.text[:400]}')
        return response.json()
