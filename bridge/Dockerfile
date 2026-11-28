# syntax=docker/dockerfile:1
# Passerelle PS5 Remote Play -> WebRTC.
# Étape 1 : compile ps5rp contre la librairie de chiaki-ng (version figée).
FROM debian:bookworm-slim AS native
ARG CHIAKI_NG_REPO=https://github.com/streetpea/chiaki-ng.git
# Commit testé le 28/11/2026. Pour mettre à jour : changer ce commit et reconstruire.
ARG CHIAKI_NG_COMMIT=43728af2e639fecb8a7af1cd68c29820a40de973
RUN apt-get update && apt-get install -y --no-install-recommends \
      ca-certificates git cmake build-essential pkg-config python3 python3-protobuf protobuf-compiler \
      libssl-dev libopus-dev libjson-c-dev libminiupnpc-dev libevent-dev zlib1g-dev \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /src
RUN git init chiaki-ng && cd chiaki-ng \
    && git remote add origin "$CHIAKI_NG_REPO" \
    && git fetch --depth 1 origin "$CHIAKI_NG_COMMIT" && git checkout FETCH_HEAD \
    && git submodule update --init --depth 1 third-party/nanopb third-party/jerasure third-party/gf-complete third-party/curl
COPY bridge/native/ /src/native/
RUN cmake -S /src/native -B /src/build -DCHIAKI_NG_DIR=/src/chiaki-ng -DCMAKE_BUILD_TYPE=Release \
    && cmake --build /src/build --target ps5rp -j"$(nproc)" \
    && strip /src/build/ps5rp

# Étape 2 : image d'exécution légère.
FROM python:3.12-slim-bookworm
RUN apt-get update && apt-get install -y --no-install-recommends \
      libssl3 libjson-c5 libminiupnpc17 libevent-2.1-7 zlib1g \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 --home /app passerelle
WORKDIR /app
COPY bridge/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY --from=native /src/build/ps5rp /usr/local/bin/ps5rp
COPY bridge/app/ /app/app/
COPY web/ /app/web/
ENV PYTHONUNBUFFERED=1 BRIDGE_WEB_DIR=/app/web PS5RP_BIN=/usr/local/bin/ps5rp
USER passerelle
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s CMD python -c "import urllib.request,os;urllib.request.urlopen(f'http://127.0.0.1:{os.environ.get(\"BRIDGE_PORT\",\"8080\")}/api/health')" || exit 1
ENTRYPOINT ["python", "-m", "app"]
CMD ["serve"]
