# PRIME AI OSINT Telegram Bot

Telegram bot for launching passive, source-linked scans through the separate PRIME AI OSINT Gateway.

## Commands

- `/start` — help
- `/consent` — confirm that the target is your own data or the owner explicitly authorized the check
- `/status` — check Gateway health and tool installation
- `/scan domain example.com SpiderFoot,theHarvester,recon-ng`
- `/scan email name@example.com SpiderFoot`
- `/scan phone +380XXXXXXXXX SpiderFoot`
- `/scan ip 8.8.8.8 SpiderFoot`
- `/scan username public_name SpiderFoot`

TheHarvester and recon-ng are accepted only for domain targets. Each Telegram user must issue `/consent` before scanning. Consent is held in memory and expires when the bot restarts.

## Requirements

- Python 3.11+
- Telegram bot token from [@BotFather](https://t.me/BotFather)
- Running Gateway from `server/osint-stack`
- Same random API key (at least 32 characters) configured in both services

## Install and run

From the repository root:

```bash
cd osint_bot
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
```

Edit `.env` on the server:

- `TELEGRAM_BOT_TOKEN` — token created with BotFather
- `OSINT_GATEWAY_URL` — Gateway URL reachable from the bot process
- `OSINT_GATEWAY_API_KEY` — same secret as `PRIME_OSINT_API_KEY` in the Gateway
- `REQUEST_TIMEOUT_SECONDS` — HTTP timeout

Run:

```bash
python bot.py
```

Never commit `.env`, publish the Telegram token, or send it in chat. If both services share one VPS, `http://127.0.0.1:8080` works only when the Gateway listens on host loopback and the bot runs directly on that host. For separate containers/hosts, use a private Docker network or VPN address.

## Docker

Build from the repository root:

```bash
docker build -f osint_bot/Dockerfile -t prime-ai-osint-bot osint_bot
```

Run with the private environment file:

```bash
docker run -d --name prime-ai-osint-bot --restart unless-stopped --env-file osint_bot/.env prime-ai-osint-bot
```

Inside a container, `127.0.0.1` refers to that container, not the Gateway container. Set `OSINT_GATEWAY_URL` to the Gateway service name on a shared Docker network, or to its private VPN address.

## Safety and limitations

This bot surfaces only unverified public source URLs. It does not bypass authentication, query subscriber records, access private accounts, enumerate hidden profiles, identify people from faces, aggregate private photos, or discover hidden home addresses. A consent command is a user attestation, not proof of legal authority. Keep scans limited to your own assets or targets for which you have permission.

## Troubleshooting

- `Conflict: terminated by other getUpdates request`: stop other instances using the same bot token.
- Gateway 401: bot and Gateway API keys differ.
- Gateway connection error: use an address reachable from the bot host/container.
- Installed upstream tools may change CLI flags/modules; inspect Gateway engine status and logs before treating a scan as successful.
