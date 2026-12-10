import asyncio
import html
import logging

from aiogram import Router
from aiogram.filters import Command
from aiogram.types import Message

from handlers.start import CONSENTED_USER_IDS
from modules.harvester import GatewayError, gateway_health, get_scan, start_scan
from utils.safety import parse_scan_command, safe_url

router = Router(name="osint")
log = logging.getLogger(__name__)


@router.message(Command("status"))
async def status(message: Message):
    try:
        data = await gateway_health()
        lines = [
            f"• {html.escape(str(name))}: "
            f"{'встановлено' if info.get('installed') else 'не знайдено'}"
            for name, info in data.get("engines", {}).items()
        ]
        await message.answer("Gateway: " + html.escape(str(data.get("status"))) + "\\n" + "\\n".join(lines))
    except Exception as exc:
        log.warning("Gateway health check failed: %s", type(exc).__name__)
        await message.answer("Gateway недоступний. Перевірте, чи запущений сервер і чи правильна адреса.")


@router.message(Command("scan"))
async def scan(message: Message):
    if not message.from_user or message.from_user.id not in CONSENTED_USER_IDS:
        await message.answer("Перед скануванням підтвердіть власність або дозвіл власника командою /consent.")
        return
    try:
        target_type, target, engines = parse_scan_command(message.text or "")
        scan_id = await start_scan(target_type, target, engines)
        await message.answer(f"Сканування в черзі. ID: <code>{html.escape(scan_id)}</code>")
        for _ in range(18):
            await asyncio.sleep(5)
            result = await get_scan(scan_id)
            if result.get("status") in {"completed", "failed"}:
                break
        else:
            await message.answer(f"Сканування ще триває. ID: <code>{html.escape(scan_id)}</code>")
            return
        lines = ["<b>Результат пасивного OSINT</b>"]
        lines.extend(
            f"• {html.escape(str(name))}: {html.escape(str(state))}"
            for name, state in result.get("engine_status", {}).items()
        )
        findings = result.get("findings", [])
        if findings:
            lines.append("\\n<b>Публічні джерела:</b>")
            for item in findings[:15]:
                url = item.get("url", "")
                if safe_url(url):
                    safe = html.escape(url, quote=True)
                    source = html.escape(str(item.get("source", "OSINT")))
                    lines.append(f'• <a href="{safe}">Відкрити джерело</a> — {source}')
        else:
            lines.append("\\nПублічних URL-джерел не знайдено. Це не доводить відсутність даних.")
        await message.answer("\\n".join(lines), disable_web_page_preview=True)
    except ValueError as exc:
        await message.answer(str(exc))
    except GatewayError as exc:
        await message.answer(f"Помилка Gateway: {html.escape(str(exc)[:400])}")
    except Exception as exc:
        log.exception("OSINT scan failed")
        await message.answer(f"Помилка сканування: {type(exc).__name__}. Перевірте логи сервера.")
