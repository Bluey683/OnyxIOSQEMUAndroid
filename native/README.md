# Native backend

This directory is reserved for Android NDK/CMake components and the QEMU integration.

QEMU is not bundled yet. Before adding it, choose and pin a QEMU release, configure an Android ARM64 cross-build, audit required dependencies and licenses, and add a tested launcher interface. Do not pass untrusted IPSW paths directly into a shell command; use argument arrays and validated file descriptors/paths.


## GPU backend status

The Android app currently probes the host OpenGL ES driver for diagnostics. No QEMU GPU backend is integrated yet. VirtIO-GPU/virgl support on Android and guest-side driver compatibility must be evaluated separately; it cannot be assumed for iOS firmware.


This directory is reserved for Android NDK/CMake components and QEMU integration.

## Selected QEMU-iOS source

The selected research target is [samhenrigold/qemu-ios](https://github.com/samhenrigold/qemu-ios), pinned for review at `5cf978107abc26e3a5cb60996b964c0ad39424ef`. It contains device-specific Apple hardware models including iPhone 2G, 3GS, 4 and 5.

**It is not bundled, cross-compiled for Android, or tested by this repository yet.** Its documented build flow uses patched FFmpeg and host-oriented helpers; its macOS app dylib is not an Android library. See [QEMU-iOS integration research](../docs/QEMU_IOS_UPSTREAM.md).

Audit all per-file licenses before shipping source or binaries; QEMU is predominantly GPL-2.0. Keep Apple firmware separate.

## Virtual disks

RAW is the planned default:

```sh
qemu-img create -f raw iphone-storage.img 16G
qemu-img info iphone-storage.img
qemu-img resize iphone-storage.img 32G
```

`qemu-img` creates/resizes image containers; it does not partition or format them. A board- and firmware-specific partition layout must be created separately and verified. Never modify an image with qemu-img while QEMU is using it.

The Android app now has a RAW image creation screen. It asks the Storage Access Framework for a destination and uses `Os.ftruncate` to create an empty sparse RAW file (1–128 GiB, subject to the selected storage provider). This creates the same simple RAW container format, but it is **not the qemu-img executable**. The actual Android `qemu-img` binary, partitioner and QEMU JNI launch bridge are still not implemented. Android Open Source Project's QEMU build defines a `qemu-img` target, which is a useful build reference: https://android.googlesource.com/platform/external/qemu/+/refs/heads/emu-main-dev/CMakeLists.txt

## GPU backend status

The Android app probes the host OpenGL ES driver for diagnostics. No QEMU GPU backend is integrated. VirtIO-GPU/virgl support on Android and guest-side driver compatibility must be evaluated separately.
