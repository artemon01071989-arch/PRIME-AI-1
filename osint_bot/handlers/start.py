from aiogram import Router
from aiogram.filters import Command, CommandStart
from aiogram.types import Message

router = Router(name='start')

@router.message(CommandStart())
async def start(message: Message):
    await message.answer('🤖 <b>PRIME AI OSINT</b>\n\n'
        'Пасивний пошук посилань на відкриті джерела через OSINT Gateway.\n\n'
        '/consent — підтвердити перевірку власних даних або даних людини, яка дала згоду.\n'
        '/status — стан Gateway та інструментів.\n'
        '/scan domain example.com SpiderFoot,theHarvester,recon-ng\n'
        '/scan email name@example.com SpiderFoot\n'
        '/scan phone +380XXXXXXXXX SpiderFoot\n\n'
        'Результати є неперевіреними підказками. Бот не шукає приховані профілі, приватні фото чи домашні адреси.')

@router.message(Command('consent'))
async def consent(message: Message):
    await message.answer('Підтвердження отримано для цієї розмови. Запускай перевірку лише власних даних або даних людини, яка дала згоду.')
