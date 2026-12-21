# IPSW module

The Android prototype imports an IPSW through the Storage Access Framework and performs a bounded, read-only ZIP stream scan.

Current behavior:
- counts ZIP entries, with a maximum of 10,000;
- limits scanned uncompressed data to 512 MiB;
- reads XML or binary property lists up to 8 MiB each;
- parses BuildManifest.plist / Restore.plist metadata when available;
- displays ProductVersion, ProductBuildVersion, supported ProductTypes, DeviceClass and BoardConfig values;
- lists selected kernel cache, iBoot and disk image entry names;
- does not extract or alter the source IPSW.

A manifest may describe multiple device variants. The displayed product types and board configurations are candidates contained in that IPSW, not proof that the current Android phone emulates any of them. The safety limits mean a large archive may produce an incomplete scan. Parsing a plist is not cryptographic validation and does not prove that the package is genuine, signed, decryptable or bootable.

Next work:
- validate ZIP integrity and Apple signatures using documented, lawful methods;
- add controlled extraction with path traversal and decompression-bomb protections;
- investigate device-specific boot-chain and hardware emulation requirements before attempting QEMU boot.

Do not treat an IPSW as a raw disk image or assume extraction alone makes it bootable.
