#!/usr/bin/env bash
# Compile pour Android la bibliothèque WebRTC dont Geyser a besoin (libdatachannel-java, MPL 2.0).
# Usage : construire-natif.sh <arm64-v8a|x86_64> <dossier de sortie>   (NDK : ANDROID_NDK_HOME)
set -euo pipefail
ABI="$1"; SORTIE="$(realpath -m "$2")"; NDK="${ANDROID_NDK_HOME:?}"; API=26
REV=0167dc5          # version utilisée par Geyser (0.24.6.0 du 11/12/2026)
SSL=3.6.3            # celle que demande le projet (jni/conanfile.py)
TRAVAIL="$(mktemp -d)"; cd "$TRAVAIL"
export PATH="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH" ANDROID_NDK_ROOT="$NDK"

curl -fsSL -o ssl.tgz "https://github.com/openssl/openssl/releases/download/openssl-$SSL/openssl-$SSL.tar.gz"
curl -fsSL "https://github.com/openssl/openssl/releases/download/openssl-$SSL/openssl-$SSL.tar.gz.sha256" | awk '{print $1"  ssl.tgz"}' | sha256sum -c
tar xf ssl.tgz
case "$ABI" in arm64-v8a) CIBLE=android-arm64;; x86_64) CIBLE=android-x86_64;; *) echo "ABI inconnue"; exit 1;; esac
(cd "openssl-$SSL" && ./Configure "$CIBLE" -D__ANDROID_API__=$API no-shared no-tests no-apps no-docs --prefix="$TRAVAIL/ssl" >/dev/null \
  && make -s -j"$(nproc)" >/dev/null && make -s install_sw >/dev/null)

git clone -q https://github.com/opencollab-incubator/libdatachannel-java src
cd src && git checkout -q "$REV" && git submodule update -q --init --recursive
./gradlew -q --no-daemon compileJava   # génère le code JNI à partir des classes Java
# Sans cela, CMake lirait l'OpenSSL de la machine de compilation et réclamerait ses dépendances.
export PKG_CONFIG_LIBDIR="$TRAVAIL/ssl/lib/pkgconfig" PKG_CONFIG_PATH=
cmake -S jni -B ../b -G Ninja -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI="$ABI" -DANDROID_PLATFORM=android-$API -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release \
  -DCMAKE_POLICY_VERSION_MINIMUM=3.5 -DPROJECT_VERSION=0.24.6.0 -DENABLE_HARDENING=ON \
  -DOPENSSL_USE_STATIC_LIBS=ON -DOPENSSL_INCLUDE_DIR="$TRAVAIL/ssl/include" \
  -DOPENSSL_SSL_LIBRARY="$TRAVAIL/ssl/lib/libssl.a" -DOPENSSL_CRYPTO_LIBRARY="$TRAVAIL/ssl/lib/libcrypto.a"
cmake --build ../b --target datachannel-java
mkdir -p "$SORTIE/$ABI"
cp ../b/libdatachannel-java.so "$SORTIE/$ABI/"
llvm-readelf -d "$SORTIE/$ABI/libdatachannel-java.so" | grep NEEDED
# Rien d'autre que le système : sinon le chargement échouerait sur le téléphone.
! llvm-readelf -d "$SORTIE/$ABI/libdatachannel-java.so" | grep NEEDED | grep -vE '\[(libc|libm|libdl|liblog|libandroid)\.so\]'
ls -l "$SORTIE/$ABI"
