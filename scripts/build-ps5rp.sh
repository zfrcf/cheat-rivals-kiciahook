#!/usr/bin/env bash
# Compile ps5rp hors Docker (Linux ou macOS). Résultat : bridge/build/ps5rp
#
# Dépendances :
#   Debian/Ubuntu/Raspberry Pi OS : sudo apt install git cmake build-essential pkg-config python3-protobuf \
#       protobuf-compiler libssl-dev libopus-dev libjson-c-dev libminiupnpc-dev libevent-dev zlib1g-dev
#   macOS (Homebrew) : brew install cmake pkg-config protobuf openssl@3 opus json-c miniupnpc libevent
#                      && pip3 install protobuf
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
COMMIT="${CHIAKI_NG_COMMIT:-43728af2e639fecb8a7af1cd68c29820a40de973}"
SRC="$ROOT/bridge/third_party/chiaki-ng"

if [ ! -d "$SRC/.git" ]; then
  git init -q "$SRC"
  git -C "$SRC" remote add origin https://github.com/streetpea/chiaki-ng.git
fi
git -C "$SRC" fetch -q --depth 1 origin "$COMMIT"
git -C "$SRC" checkout -q FETCH_HEAD
git -C "$SRC" submodule update -q --init --depth 1 third-party/nanopb third-party/jerasure third-party/gf-complete third-party/curl

EXTRA=()
if [ "$(uname)" = "Darwin" ]; then
  EXTRA+=("-DOPENSSL_ROOT_DIR=$(brew --prefix openssl@3)")
fi
cmake -S "$ROOT/bridge/native" -B "$ROOT/bridge/build" -DCHIAKI_NG_DIR="$SRC" -DCMAKE_BUILD_TYPE=Release "${EXTRA[@]}" >/dev/null
cmake --build "$ROOT/bridge/build" --target ps5rp -j"$( (nproc || sysctl -n hw.ncpu) 2>/dev/null )"
echo "✅ ps5rp compilé : $ROOT/bridge/build/ps5rp"
