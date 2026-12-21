# Architecture

## Planned layers

1. **Android UI** — Kotlin activity and Storage Access Framework.
2. **IPSW inspection** — ZIP container listing, metadata extraction, integrity checks and (where applicable) signature verification.
3. **VM manager** — saved machine profiles, memory limits, storage and lifecycle.
4. **QEMU backend** — separately built Android/ARM64 QEMU binaries and a controlled command-line interface.
5. **Guest compatibility** — device-specific machine model, boot chain, firmware and kernel support.

## IPSW facts

An IPSW is a ZIP-based restore bundle. It may contain manifests, device-specific images, firmware components and encrypted payloads. A ZIP signature check is not a full IPSW validation. A valid IPSW is not necessarily usable by QEMU.

## Compatibility policy

Track each iOS release and device family independently. Do not mark a version supported until a repeatable boot test succeeds on a documented QEMU machine model. The requested iOS 1–27 range is a long-term research target, not current functionality.

## Android memory

4 GB is a minimum device target for the application, not a promise that a full guest OS can run. QEMU TCG can be slow and memory-intensive; expose conservative configurable guest RAM limits and handle low-memory failures.


## Android GPU diagnostics and acceleration boundary

The app creates an OpenGL ES 2.0 context through Android and reports the GL vendor, renderer and version. This identifies the graphics implementation exposed by the device driver and flags common software renderers.

This is host GPU diagnostics, not direct GPU passthrough into iOS and not proof that QEMU is using hardware acceleration. QEMU acceleration requires a compatible Android QEMU build, a supported renderer/display backend and a guest graphics device with a compatible driver. Generic iOS IPSW guests do not automatically provide a VirtIO-GPU driver. Do not advertise real guest GPU acceleration until the complete path is implemented and tested.


## Vulkan capability detection

The Android UI reads the Vulkan hardware version exposed through PackageManager and distinguishes Vulkan 1.1 from 1.2 or newer. The manifest declares Vulkan 1.1 as an optional device feature so lower-capability phones are not excluded from installing the app.

This is capability reporting only. It does not create a Vulkan instance, enumerate physical-device extensions, or connect Vulkan to QEMU. A future native NDK backend must query the actual Vulkan loader/device at runtime and select a compatible renderer. Devices without Vulkan 1.1+ must use a separately supported fallback or report that accelerated Vulkan mode is unavailable.

## Selected QEMU-iOS backend research

The selected upstream source is [samhenrigold/qemu-ios](https://github.com/samhenrigold/qemu-ios), reviewed at commit `5cf978107abc26e3a5cb60996b964c0ad39424ef`. It reports device-specific machines for legacy iPod touch, iPhone 2G/3GS/4/5 and iPad 1. Android/ARM64 porting and guest boot validation remain outstanding. See [QEMU-iOS upstream integration research](QEMU_IOS_UPSTREAM.md).

## RAW virtual disks

RAW is the planned default image format. `qemu-img` creates/resizes the image container, but does not create a partition table or filesystem. A separate partitioning stage must use a verified device-specific layout. Never modify an image with qemu-img while QEMU has it open.
