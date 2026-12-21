# Android ARM64 qemu-img build

The workflow `.github/workflows/qemu-img-android.yml` attempts to cross-compile
QEMU 10.2.1's `qemu-img` for Android ARM64 (API 30) using the Android NDK.
Run it from GitHub Actions with **Run workflow**, or push changes to the build
script/workflow. The resulting executable is uploaded as the
`qemu-img-10.2.1-android-arm64` artifact.

This is a build pipeline, not yet an app integration. The APK does not currently
bundle or invoke this executable. The workflow must complete and the binary must
be tested on an Android 11 ARM64 device before wiring it into the disk-creation UI.
The Termux executable supplied by the user has a Termux-specific RUNPATH and
dependencies; it is not copied into the APK.

The build intentionally disables optional network, GUI, compression and host
accelerator integrations to reduce dependencies. The produced `qemu-img` is
for creating and inspecting disk image containers; it does not partition,
format, or boot an iOS IPSW.
