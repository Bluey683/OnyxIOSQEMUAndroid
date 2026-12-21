#!/usr/bin/env bash
set -euo pipefail

: "${ANDROID_NDK_ROOT:?ANDROID_NDK_ROOT must point to an installed Android NDK}"

QEMU_VERSION="10.2.1"
API_LEVEL="30"
HOST_TAG="linux-x86_64"
TOOLCHAIN="$ANDROID_NDK_ROOT/toolchains/llvm/prebuilt/$HOST_TAG"
CC="$TOOLCHAIN/bin/aarch64-linux-android${API_LEVEL}-clang"
CXX="$TOOLCHAIN/bin/aarch64-linux-android${API_LEVEL}-clang++"
AR="$TOOLCHAIN/bin/llvm-ar"
STRIP="$TOOLCHAIN/bin/llvm-strip"

for tool in "$CC" "$CXX" "$AR" "$STRIP"; do
  test -x "$tool" || { echo "Missing NDK tool: $tool" >&2; exit 1; }
done

WORK="$PWD/.qemu-img-build"
SRC="$WORK/qemu-$QEMU_VERSION"
BUILD="$WORK/build"
OUT="$PWD/build-qemu-img-android"
mkdir -p "$WORK" "$OUT"

if [[ ! -d "$SRC" ]]; then
  curl -fL "https://download.qemu.org/qemu-$QEMU_VERSION.tar.xz" -o "$WORK/qemu.tar.xz"
  tar -xJf "$WORK/qemu.tar.xz" -C "$WORK"
fi

export CC CXX AR
export CFLAGS="-O2 -fPIC"
export CXXFLAGS="-O2 -fPIC"
export LDFLAGS=""

cd "$SRC"
./configure \
  --prefix=/usr \
  --cross-prefix="$TOOLCHAIN/bin/aarch64-linux-android-" \
  --cc="$CC" \
  --cxx="$CXX" \
  --host-cc=cc \
  --target-list=x86_64-softmmu \
  --disable-system \
  --enable-tools \
  --disable-docs \
  --disable-guest-agent \
  --disable-user \
  --disable-werror \
  --disable-capstone \
  --disable-slirp \
  --disable-vnc \
  --disable-gtk \
  --disable-sdl \
  --disable-opengl \
  --disable-virglrenderer \
  --disable-spice \
  --disable-usb-redir \
  --disable-libnfs \
  --disable-rbd \
  --disable-glusterfs \
  --disable-iscsi \
  --disable-libssh \
  --disable-curl \
  --disable-zstd \
  --disable-lzo \
  --disable-snappy \
  --disable-bzip2 \
  --disable-libusb \
  --disable-linux-aio \
  --disable-libudev \
  --disable-fdt \
  --disable-kvm \
  --disable-xen \
  --disable-hvf \
  --disable-whpx \
  --disable-hax \
  --disable-hvf

ninja -C build qemu-img
install -m 0755 build/qemu-img "$OUT/qemu-img"
"$STRIP" "$OUT/qemu-img"
echo "Built Android ARM64 qemu-img at $OUT/qemu-img"
