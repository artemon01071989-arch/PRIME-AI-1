# PRIME AI OSINT Telegram Bot

Telegram bot that launches passive, source-linked scans through the separate PRIME AI OSINT Gateway.

## Requirements
- Python 3.11+
- Telegram bot token from @BotFather
- Running Gateway from server/osint-stack
- Same random API key (at least 32 characters) configured in both services

## Install and run
1. Enter this directory: `cd osint_bot`
2. Create environment: `python3 -m venv .venv && source .venv/bin/activate`
3. Install: `pip install -r requirements.txt`
4. Copy `.env.example` to `.env` and fill it on the server.
5. Run: `python bot.py`

Set TELEGRAM_BOT_TOKEN, OSINT_GATEWAY_URL and OSINT_GATEWAY_API_KEY in the server-side .env. Never commit the real .env or send the token in chat. If both services share one VPS, use http://127.0.0.1:8080. For separate hosts, use a private VPN or authenticated HTTPS; do not expose port 8080 directly.

## Commands
- `/start` help
- `/consent` confirm own or consented scope
- `/status` check Gateway
- `/scan domain example.com SpiderFoot,theHarvester,recon-ng`
- `/scan email name@example.com SpiderFoot`
- `/scan phone +380XXXXXXXXX SpiderFoot`

TheHarvester and recon-ng are domain-only here. Results are unverified public source URLs, not identity proof. No private-account access, hidden-profile discovery, private-photo aggregation, or home-address enrichment is provided.

For production, run under a dedicated unprivileged Linux account with a private .env file and a systemd service. Do not run as root.
