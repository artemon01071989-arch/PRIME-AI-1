FROM python:3.14-slim
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 UV_LINK_MODE=copy
RUN apt-get update && apt-get install -y --no-install-recommends git curl ca-certificates build-essential libxml2-dev libxslt1-dev libffi-dev libssl-dev libmagic1 libpq-dev && rm -rf /var/lib/apt/lists/*
RUN pip install --no-cache-dir uv && uv python install 3.11
WORKDIR /opt
RUN git clone --depth 1 https://github.com/laramies/theHarvester.git /opt/theHarvester && cd /opt/theHarvester && uv sync --python 3.14
RUN git clone --depth 1 https://github.com/smicallef/spiderfoot.git /opt/spiderfoot && uv venv --python 3.11 /opt/venvs/spiderfoot && uv pip install --python /opt/venvs/spiderfoot/bin/python -r /opt/spiderfoot/requirements.txt
RUN git clone --depth 1 https://github.com/lanmaster53/recon-ng.git /opt/recon-ng && uv venv --python 3.11 /opt/venvs/reconng && uv pip install --python /opt/venvs/reconng/bin/python -r /opt/recon-ng/REQUIREMENTS
WORKDIR /srv
COPY requirements.txt /srv/requirements.txt
RUN pip install --no-cache-dir -r /srv/requirements.txt
COPY app.py /srv/app.py
RUN useradd --create-home --uid 10001 prime && mkdir -p /data/runs /home/prime/.recon-ng /home/prime/.spiderfoot && chown -R prime:prime /data /home/prime /opt/recon-ng /opt/spiderfoot
USER prime
ENV HOME=/home/prime DATA_DIR=/data
EXPOSE 8765
CMD ["uvicorn", "app:app", "--host", "0.0.0.0", "--port", "8765"]
