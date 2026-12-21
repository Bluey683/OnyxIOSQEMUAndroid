# IPSW module

The Android prototype imports an IPSW through the Storage Access Framework and performs a bounded, read-only ZIP stream scan.

Current behavior:
- counts ZIP entries, with a maximum of 10,000;
- limits scanned uncompressed data to 512 MiB;
- detects paths ending in `BuildManifest.plist` and `Restore.plist`;
- lists selected kernel cache, iBoot and disk image entry names;
- does not extract or alter the source IPSW.

The safety limits mean a large archive may produce an incomplete scan. A positive manifest filename match is not cryptographic validation and does not prove that the package is genuine or compatible.

Planned work:
- parse XML and binary property-list manifests;
- identify product type, board configuration, product version and build;
- validate ZIP integrity and Apple signatures using documented, lawful methods;
- add a controlled extraction workflow with path traversal and decompression-bomb protections.

Do not treat an IPSW as a raw disk image or assume extraction alone makes it bootable.
