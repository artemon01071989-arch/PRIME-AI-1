from aiogram import Router
from aiogram.filters import Command, CommandStart
from aiogram.types import Message

router = Router(name="start")
# Consent is intentionally in-memory and expires when the bot process restarts.
CONSENTED_USER_IDS: set[int] = set()


@router.message(CommandStart())
async def start(message: Message):
    await message.answer(
        "🤖 <b>PRIME AI OSINT</b>\\n\\n"
        "Пасивний пошук посилань на відкриті джерела через OSINT Gateway.\\n\\n"
        "/consent — підтвердити, що ціль належить вам або власник надав дозвіл.\\n"
        "/status — стан Gateway та інструментів.\\n"
        "/scan domain example.com SpiderFoot,theHarvester,recon-ng\\n"
        "/scan email name@example.com SpiderFoot\\n"
        "/scan phone +380XXXXXXXXX SpiderFoot\\n"
        "/scan ip 8.8.8.8 SpiderFoot\\n"
        "/scan username public_name SpiderFoot\\n\\n"
        "Бот не обходить авторизацію, не отримує приватні записи, "
        "не шукає приховані домашні адреси та не ідентифікує людей за обличчям."
    )


@router.message(Command("consent"))
async def consent(message: Message):
    if not message.from_user:
        return
    CONSENTED_USER_IDS.add(message.from_user.id)
    await message.answer(
        "Підтвердження діє лише до перезапуску бота. "
        "Запускайте перевірку тільки власних даних або даних, на перевірку яких "
        "власник дав явний дозвіл. Це підтвердження не відкриває приватні дані."
    )
