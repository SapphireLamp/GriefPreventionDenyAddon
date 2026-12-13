## GriefPreventionDenyAddon
https://github.com/SapphireLamp/GriefPreventionDenyAddon

### v1.0.0
- Promoted the addon to its first stable release.
- Improved player name validation for `/denytrust` and `/undenytrust` to allow Geyser/Bedrock-style names containing symbols.
- Increased the supported player-name length from 16 to 32 characters.
- Updated English and Japanese command messages for clearer validation feedback.

### v0.0.1
- Added `/denytrust <player>` and `/undenytrust <player>` commands for claim-scoped deny lists.
- Added denial enforcement for GriefPrevention claim permission checks.
- Added parent-to-subclaim deny-list inheritance, with `restrictsubclaim` as an override.
- Added denied player names to `/trustlist` output.
- Added English and Japanese message files and server-wide language configuration.
- Added persistent deny-list storage and automatic cleanup when claims are deleted.
- Added owner and GriefPrevention administrator bypass handling.
