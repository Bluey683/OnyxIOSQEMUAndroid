# QEMU-iOS upstream integration research

## Selected upstream

- Source: https://github.com/samhenrigold/qemu-ios
- Reference revision: `5cf978107abc26e3a5cb60996b964c0ad39424ef` (2026-11-29).
- QEMU is predominantly GPL-2.0; individual files may carry compatible licenses. Preserve per-file notices and audit the complete tree before redistribution.

This is a source reference only. It has NOT been vendored, cross-compiled for Android, or tested on an Android device. Its documented build path uses patched FFmpeg and host-oriented helpers; its macOS dylib is not an Android backend.

## Device models listed upstream

| Machine | Device |
|---|---|
| `iPod-Touch-1G` | iPod touch 1G |
| `iPhone-2G` | iPhone 2G |
| `iPod-Touch` | iPod touch 2G |
| `n18` | iPod touch 3G |
| `n88` | iPhone 3GS |
| `iPod-Touch-4G` | iPod touch 4G |
| `iPhone-4` | iPhone 4 GSM |
| `iPhone-5` | iPhone 5 |
| `ipad1` | iPad 1 |

This is not universal iPhone/iOS support. Firmware compatibility is device/build-specific.

## First target: original iPhone / iPhone OS 1.0

The first target is the original iPhone (iPhone1,1 / M68AP), not an iPod
touch. Upstream's `docs/m68/README.md` documents iPhone OS 1.0 build
`1A543a` booting with QEMU machine `iPhone-2G` on the S5L8900 SoC.

- IPSW input: `iPhone1,1_1.0_1A543a_Restore.ipsw`
- Device identifier: `m68ap-1A543a`
- QEMU machine: `iPhone-2G`
- Firmware preparation: upstream FirmwareKit, not direct IPSW boot.

The documented preparation command is:

```sh
firmwarekit create \\
  --catalog LightTouchMac/Resources/firmware-catalog.json \\
  --id m68ap-1A543a \\
  --ipsw iPhone1,1_1.0_1A543a_Restore.ipsw \\
  --out DEV \\
  --guest-tools GUEST_TOOLS
```

This creates device-specific assets such as `DEV/iBoot.bin`, `DEV/nand`,
`DEV/nor.bin` and `DEV/device.lock.json`. QEMU also needs the S5L8900
bootrom. The NAND/NOR/bootrom assets for iPod touch 1G or 2G must not be
substituted for the M68 iPhone's prepared device assets.

The Android app's current IPSW extractor is only a ZIP asset extractor; it is
not FirmwareKit and does not produce a bootable `DEV` directory.

## Android ARM64 port plan

1. Pin the upstream revision and audit all dependencies and licenses.
2. Create a reproducible Android NDK/ARM64 cross-build for the QEMU system ARM target; do not reuse the macOS dylib.
3. Build a JNI bridge around a controlled QEMU entry point. Pass argv arrays; never interpolate IPSW paths into shell commands.
4. Package the arm64-v8a executable and shared libraries with license notices.
5. Expose a machine model only after a repeatable boot test with a documented IPSW build.
6. Test TCG speed, memory pressure, display/input/audio and lifecycle on physical Android devices, including 4 GB RAM devices. Do not assume KVM.

## RAW disk images

RAW is the planned default:

```sh
qemu-img create -f raw iphone-storage.img 16G
qemu-img info iphone-storage.img
qemu-img resize iphone-storage.img 32G
```

`qemu-img` creates/manages the image container; it does not create a partition table or iOS filesystem. Partitioning and formatting require a separate tool and a verified board/firmware-specific layout. Never claim a generic GPT/MBR image is bootable iOS storage. Do not modify an image with qemu-img while QEMU has it open.

## Implementation status

- Android IPSW inspection and online downloader: prototype exists.
- QEMU-iOS source: documented and pinned as a reference only.
- Android/ARM64 QEMU, JNI bridge, Android qemu-img executable, partitioner and guest boot: not implemented or tested.
- RAW disk creation UI: implemented using Android SAF and `Os.ftruncate`; it creates an empty RAW image, not a partitioned/bootable disk.
- RAW is the planned disk format; no bootable iOS disk is claimed.

## References

- https://github.com/samhenrigold/qemu-ios
- https://github.com/devos50/qemu-ios
- https://www.qemu.org/docs/master/tools/qemu-img.html
- https://www.qemu.org/docs/master/system/images.html