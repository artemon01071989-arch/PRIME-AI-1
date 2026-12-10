import asyncio
import logging
from aiogram import Router
from aiogram.filters import Command
from aiogram.types import Message
from modules.harvester import GatewayError, gateway_health, get_scan, start_scan
from utils.safety import parse_scan_command, safe_url

router = Router(name='osint')
log = logging.getLogger(__name__)

@router.message(Command('status'))
async def status(message: Message):
    try:
        data = await gateway_health()
        lines = [f"• {name}: {'встановлено' if info.get('installed') else 'не знайдено'}" for name, info in data.get('engines', {}).items()]
        await message.answer('Gateway: ' + str(data.get('status')) + '\n' + '\n'.join(lines))
    except Exception as exc:
        log.exception('Gateway health check failed')
        await message.answer(f'Gateway недоступний: {str(exc)[:250]}')

@router.message(Command('scan'))
async def scan(message: Message):
    try:
        target_type, target, engines = parse_scan_command(message.text or '')
        scan_id = await start_scan(target_type, target, engines)
        await message.answer(f'Сканування в черзі. ID: <code>{scan_id}</code>')
        for _ in range(18):
            await asyncio.sleep(5)
            result = await get_scan(scan_id)
            if result.get('status') in {'completed', 'failed'}:
                break
        else:
            await message.answer(f'Сканування ще триває. ID: <code>{scan_id}</code>')
            return
        lines = ['<b>Результат пасивного OSINT</b>']
        lines.extend(f'• {name}: {state}' for name, state in result.get('engine_status', {}).items())
        findings = result.get('findings', [])
        if findings:
            lines.append('\n<b>Публічні джерела:</b>')
            for item in findings[:15]:
                url = item.get('url', '')
                if safe_url(url):
                    lines.append(f"• <a href='{url}'>Відкрити джерело</a> — {item.get('source', 'OSINT')}")
        else:
            lines.append('\nПублічних URL-джерел не знайдено. Це не доводить відсутність даних.')
        await message.answer('\n'.join(lines), disable_web_page_preview=True)
    except ValueError as exc:
        await message.answer(str(exc))
    except GatewayError as exc:
        await message.answer(f'Помилка Gateway: {str(exc)[:400]}')
    except Exception as exc:
        log.exception('OSINT scan failed')
        await message.answer(f'Помилка сканування: {type(exc).__name__}. Перевір логи сервера.')
