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

Open the repository in Android Studio with Android SDK and JDK 17 or newer. Let Gradle sync, then build the `app` module. GitHub Actions also builds the debug APK on pushes to `main`, pull requests, and manual runs (`workflow_dispatch`). The generated `OnyxIOSQEMUAndroid-debug` APK is published as a workflow artifact for 14 days. The CI currently invokes Gradle 8.9 directly; a Gradle wrapper is not included yet.

## Online IPSW downloader

The app queries the IPSW.me v4 device catalog, lets the user choose a device, attempts to display that device's catalog image, and lists firmware builds. The selected firmware's direct Apple CDN URL is passed to Android DownloadManager; the IPSW is saved in the public Downloads folder. The iPhone 2G (iPhone1,1) includes the supplied historical iOS 1.0 build 1A543a Apple URL as a fallback if the catalog does not return it. The downloader needs internet access. Device pictures depend on image metadata published by IPSW.me and may be unavailable for some models.

The app does not install firmware onto a physical iPhone. Downloaded IPSW files can be selected in the local inspector; downloading does not make them bootable in QEMU.

## Current prototype

The Android app uses the Storage Access Framework to select an `.ipsw` file. The read-only inspector scans ZIP entries with entry-count and expanded-data limits, reports whether `BuildManifest.plist` and `Restore.plist` are present, and lists selected kernel/boot/disk image filenames. It does not extract files, parse binary property lists, verify Apple signatures, decrypt firmware, or start iOS. The scan can stop at its safety limits, so an incomplete scan is not a definitive invalid-package result.

## Legal and safety

Use firmware you are authorized to access. Do not bypass device security, activation, signing, or account protections. QEMU integration and iOS boot compatibility remain research tasks.

## QEMU-iOS upstream research

The selected source reference is [samhenrigold/qemu-ios](https://github.com/samhenrigold/qemu-ios). Its M68 documentation describes the original iPhone 2G booting iPhone OS 1.0 build 1A543a with the `iPhone-2G` QEMU machine. A pinned-source fetch/verification script (`native/prepare-qemu-ios.sh`) and GitHub Actions source-check workflow have been added. They validate and archive upstream source only; they do not compile or boot QEMU. The Android NDK/ARM64 port, FirmwareKit preparation port, JNI bridge and device boot tests remain to be done. See [docs/QEMU_IOS_UPSTREAM.md](docs/QEMU_IOS_UPSTREAM.md) and [native/qemu-ios/README.md](native/qemu-ios/README.md).

## RAW virtual disk

The planned default disk is RAW (`.img`). Example: `qemu-img create -f raw iphone-storage.img 16G`. `qemu-img` creates/manages the image container; it does not create partitions or format an iOS filesystem. A separate, device-specific partitioning stage is required. The app now includes a RAW image creator (1–128 GiB) using Android's Storage Access Framework and file truncation. It creates an empty sparse RAW file where the selected provider supports it. This is format-compatible with RAW images, but it does not invoke the qemu-img executable. The Android qemu-img binary and disk partitioning are still pending.
