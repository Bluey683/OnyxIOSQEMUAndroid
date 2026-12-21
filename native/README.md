# Native backend

This directory is reserved for Android NDK/CMake components and the QEMU integration.

QEMU is not bundled yet. Before adding it, choose and pin a QEMU release, configure an Android ARM64 cross-build, audit required dependencies and licenses, and add a tested launcher interface. Do not pass untrusted IPSW paths directly into a shell command; use argument arrays and validated file descriptors/paths.


## GPU backend status

The Android app currently probes the host OpenGL ES driver for diagnostics. No QEMU GPU backend is integrated yet. VirtIO-GPU/virgl support on Android and guest-side driver compatibility must be evaluated separately; it cannot be assumed for iOS firmware.
