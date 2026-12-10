import asyncio
import logging
from aiogram import Bot, Dispatcher
from config import settings
from handlers.start import router as start_router
from handlers.osint import router as osint_router

async def main() -> None:
    if not settings.telegram_bot_token:
        raise RuntimeError('TELEGRAM_BOT_TOKEN is missing; configure it in the server .env file.')
    logging.basicConfig(level=logging.INFO)
    bot = Bot(token=settings.telegram_bot_token)
    dp = Dispatcher()
    dp.include_router(start_router)
    dp.include_router(osint_router)
    try:
        await dp.start_polling(bot)
    finally:
        await bot.session.close()

if __name__ == '__main__':
    asyncio.run(main())
