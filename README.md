# OnyxIOSQEMUAndroid

Experimental Android front end for researching iOS firmware analysis and QEMU-based device emulation.

> **Important feasibility note:** An IPSW is an Apple restore package, not a directly bootable QEMU disk. Importing and inspecting an IPSW does not make iOS bootable. iOS boot requires compatible Apple hardware emulation, boot-chain support, device-specific firmware and legally obtained firmware. This project does not claim that iOS 1–27 currently boots.

## Project goals

- Android application targeting ARM64 devices; 4 GB RAM is the minimum project target, not a guarantee that every firmware or VM will run.
- Select an IPSW through Android's Storage Access Framework.
- Inspect the ZIP container and report basic package validity without modifying the original file.
- Build a QEMU integration layer separately from IPSW parsing.
- Add version/device compatibility profiles only after each configuration is researched and tested.

## Repository layout

- `app/` — Android application.
- `native/` — native C/C++ components and future QEMU integration.
- `ipsw/` — IPSW inspection and validation.
- `vm/` — virtual machine configuration and lifecycle (planned).
- `docs/` — architecture and compatibility notes.

## Build

Open the repository in Android Studio with Android SDK and JDK 17 or newer. Let Gradle sync, then build the `app` module.

## Current prototype

The Android app uses the Storage Access Framework to select an `.ipsw` file. The read-only inspector scans ZIP entries with entry-count and expanded-data limits, reports whether `BuildManifest.plist` and `Restore.plist` are present, and lists selected kernel/boot/disk image filenames. It does not extract files, parse binary property lists, verify Apple signatures, decrypt firmware, or start iOS. The scan can stop at its safety limits, so an incomplete scan is not a definitive invalid-package result.

## Legal and safety

Use firmware you are authorized to access. Do not bypass device security, activation, signing, or account protections. QEMU integration and iOS boot compatibility remain research tasks.
