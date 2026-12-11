#!/usr/bin/env bash
set -euo pipefail

destination=${1:?Supply a JNI output directory}/arm64-v8a
packages=https://packages.termux.dev/apt/termux-main
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
patcher=${PATCHELF:-patchelf}

extract_package() {
    local path=$1 digest=$2
    curl --fail --silent --show-error --location --retry 3 --max-time 90 \
        "$packages/$path" -o "$scratch/package.deb"
    printf '%s  %s\n' "$digest" "$scratch/package.deb" | sha256sum --check
    dpkg-deb --extract "$scratch/package.deb" "$scratch/root"
}

extract_package pool/main/d/deno/deno_1:2.9.9_aarch64.deb 85e3a79df11b1f55cfe9ddd5263818086fb0f77168bf243532e3fbd9575bd9f8
extract_package pool/main/libf/libffi/libffi_3.8.3_aarch64.deb b02d4d1ce52c70c621f2c550d4b79b465b5ab4b89a0f29719657ccef946de73b
extract_package pool/main/libs/libsqlite/libsqlite_3.55.0_aarch64.deb 0c8374c392f60b43eb61437dae1b30d1a45807960a6b80f356a398b6b722ea3a
extract_package pool/main/z/zlib/zlib_1.4_aarch64.deb e3027565ae50bcd8ba5113c988b589754ae192c9cc3e6afbe3e4ed7c06b2598e

prefix="$scratch/root/data/data/com.termux/files/usr"
mkdir -p "$destination"
install -m 755 "$prefix/bin/deno" "$destination/libdeno.so"
install -m 755 "$prefix/lib/libffi.so" "$destination/libffi.so"
install -m 755 "$prefix/lib/libsqlite3.so.3.55.0" "$destination/libseal_deno_sqlite.so"
install -m 755 "$prefix/lib/libz.so.1.4" "$destination/libseal_deno_z.so"

# Resolve packaged dependencies beside Deno. libandroid.so comes from Android itself.
"$patcher" --page-size 16384 --set-rpath '$ORIGIN' \
    --replace-needed libsqlite3.so libseal_deno_sqlite.so \
    --replace-needed libz.so.1 libseal_deno_z.so "$destination/libdeno.so"
"$patcher" --page-size 16384 --set-rpath '$ORIGIN' --set-soname libseal_deno_sqlite.so \
    --replace-needed libz.so.1 libseal_deno_z.so "$destination/libseal_deno_sqlite.so"
"$patcher" --page-size 16384 --set-rpath '$ORIGIN' --set-soname libseal_deno_z.so "$destination/libseal_deno_z.so"
"$patcher" --page-size 16384 --set-rpath '$ORIGIN' "$destination/libffi.so"
