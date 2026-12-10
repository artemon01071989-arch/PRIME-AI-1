FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 PIP_NO_CACHE_DIR=1
WORKDIR /srv/osint

RUN apt-get update && apt-get install -y --no-install-recommends \
    git ca-certificates build-essential libffi-dev libssl-dev libxml2-dev libxslt1-dev \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

# Install upstream tools from their maintained public repositories.
RUN git clone --depth 1 https://github.com/laramies/theHarvester.git /opt/theHarvester \
    && pip install --no-cache-dir -r /opt/theHarvester/requirements/base.txt \
    && git clone --depth 1 https://github.com/smicallef/spiderfoot.git /opt/spiderfoot \
    && pip install --no-cache-dir -r /opt/spiderfoot/requirements.txt \
    && git clone --depth 1 https://github.com/lanmaster53/recon-ng.git /opt/recon-ng \
    && pip install --no-cache-dir -r /opt/recon-ng/REQUIREMENTS \
    && printf '#!/bin/sh\ncd /opt/theHarvester\nexec python theHarvester.py "$@"\n' > /usr/local/bin/theHarvester \
    && printf '#!/bin/sh\nexec python /opt/spiderfoot/sf.py "$@"\n' > /usr/local/bin/sf.py \
    && printf '#!/bin/sh\nexec python /opt/recon-ng/recon-ng "$@"\n' > /usr/local/bin/recon-ng \
    && chmod 755 /usr/local/bin/theHarvester /usr/local/bin/sf.py /usr/local/bin/recon-ng

COPY app.py .
RUN useradd --create-home --uid 10001 osint
USER osint
EXPOSE 8080
CMD ["uvicorn", "app:app", "--host", "0.0.0.0", "--port", "8080"]
