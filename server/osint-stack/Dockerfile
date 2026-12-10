FROM python:3.14-slim

ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 PIP_NO_CACHE_DIR=1
WORKDIR /srv/osint

RUN apt-get update && apt-get install -y --no-install-recommends \
    git ca-certificates build-essential libffi-dev libssl-dev libxml2-dev libxslt1-dev \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt \
    && pip install --no-cache-dir uv

# Install theHarvester using its current supported uv/pyproject workflow.
# SpiderFoot and recon-ng remain optional and are reported as unavailable
# until their Python 3.14 compatibility is verified independently.
RUN git clone --depth 1 https://github.com/laramies/theHarvester.git /opt/theHarvester \
    && cd /opt/theHarvester \
    && uv sync --no-dev \
    && printf '#!/bin/sh\nexec uv run --project /opt/theHarvester theHarvester "$@"\n' > /usr/local/bin/theHarvester \
    && chmod 755 /usr/local/bin/theHarvester

COPY app.py .
RUN useradd --create-home --uid 10001 osint
USER osint
EXPOSE 8080
CMD ["uvicorn", "app:app", "--host", "0.0.0.0", "--port", "8080"]
