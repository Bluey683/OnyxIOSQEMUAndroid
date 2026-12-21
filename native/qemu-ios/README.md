# QEMU-iOS Android port: implementation notes

## Locked first target

- Device: original iPhone (iPhone1,1 / M68AP)
- OS: iPhone OS 1.0, build 1A543a
- QEMU machine: `iPhone-2G`
- SoC: Samsung S5L8900
- Upstream: [samhenrigold/qemu-ios](https://github.com/samhenrigold/qemu-ios)
- Pinned revision: `5cf978107abc26e3a5cb60996b964c0ad39424ef`

## Added in this stage

- `native/prepare-qemu-ios.sh` fetches the pinned upstream tree and verifies
  the M68 machine/documentation are present.
- `.github/workflows/qemu-ios-android.yml` runs that source-integrity check
  and publishes a short-lived source snapshot artifact.

This is a **source acquisition and verification stage**, not an Android
emulator build. It does not compile `qemu-system-arm`, port FirmwareKit,
bundle firmware, or boot iPhone OS.

## Required next engineering stages

1. Build QEMU's `arm-softmmu` target for Android `arm64-v8a` with the NDK.
   QEMU's host dependencies (notably GLib and Pixman) must also be built for
   Android; desktop Linux libraries cannot be linked into the APK.
2. Port the upstream FirmwareKit M68 recipe and its guest-tools/catalog inputs.
   The app's ZIP extractor is not a replacement for this preparation pipeline.
3. Add a JNI lifecycle bridge and QMP control channel.
4. Connect QEMU display and touch input to Android.
5. Test the exact M68 1A543a boot path on physical Android hardware.

## Firmware format

The input IPSW is prepared into a device-specific `DEV` directory. Upstream's
M68 recipe expects `iBoot.bin`, `nand/`, `nor.bin`, `device.lock.json`,
and the S5L8900 bootrom. iPod touch `n45ap` or `n72ap` assets are not
interchangeable with the M68 iPhone device data.

## Licensing and firmware

Audit upstream and dependency licenses before redistribution. The build must
not package Apple firmware; users select firmware they are authorized to use.


## M68 firmware preflight validator

After preparing the IPSW with the upstream FirmwareKit workflow, validate the
output and the separately obtained S5L8900 bootrom before attempting to launch
QEMU:

```sh
python3 native/validate-m68-firmware.py DEV --bootrom /path/to/bootrom_s5l8900
```

The validator checks for non-empty `iBoot.bin`, `nor.bin`, NAND files,
`device.lock.json`, and the M68 machine's `imei` and `wifi-mac` values.
It does not extract/decrypt an IPSW, generate FirmwareKit assets, or prove
that the firmware can boot. Keep Apple firmware and bootrom files outside the
repository.
