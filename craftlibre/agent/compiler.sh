#!/usr/bin/env bash
# Compile l'agent playit.gg pour Android et le range dans l'APK (jniLibs).
set -euo pipefail
cd "$(dirname "$0")"
NDK="${ANDROID_NDK_HOME:?ANDROID_NDK_HOME doit pointer vers le NDK}"
OUTILS="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
for couple in aarch64:arm64-v8a x86_64:x86_64; do
  arch="${couple%%:*}"; abi="${couple##*:}"; cible="$arch-linux-android"
  maj="$(echo "$cible" | tr 'a-z-' 'A-Z_')"
  export "CARGO_TARGET_${maj}_LINKER=$OUTILS/${cible}26-clang"
  export "CC_${cible//-/_}=$OUTILS/${cible}26-clang" "AR_${cible//-/_}=$OUTILS/llvm-ar"
  cargo build --release --locked --target "$cible"
  mkdir -p "../app/src/main/jniLibs/$abi"
  cp "target/$cible/release/craftlibre-agent" "../app/src/main/jniLibs/$abi/libplayit.so"
done
ls -l ../app/src/main/jniLibs/*/
