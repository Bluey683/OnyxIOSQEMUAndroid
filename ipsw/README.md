# IPSW module

The first Android prototype currently performs only a four-byte ZIP signature check after the user selects a document.

Planned work:
- enumerate ZIP entries safely;
- parse restore manifests and identify supported product/build metadata;
- validate archive integrity;
- distinguish encrypted payloads from directly inspectable files;
- verify signatures using documented, lawful methods where applicable.

Do not treat an IPSW as a raw disk image or assume extraction alone makes it bootable.
