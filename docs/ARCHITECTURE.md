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
