# GriefPreventionDenyAddon

A GriefPrevention addon that lets claim owners and players with `permissiontrust` deny a player access to a specific claim, even when that player has an existing trust grant or public access is enabled.

## Requirements

- Spigot 26.1 or later
- Java 25 or later
- GriefPrevention 18 or later installed (the public claim permission check API is required)

## Build

```text
mvn clean verify
```

The test suite downloads GriefPrevention 16.18.8 from Modrinth and uses its
plugin metadata to register the dependency in MockBukkit. Network access is
required when running the tests.

The plugin JAR is created at `target/GriefPreventionDenyAddon.jar`.

## Install

Copy the JAR into the server's `plugins` directory and restart the server. GriefPrevention must also be installed. Deny entries are stored in `plugins/GriefPreventionDenyAddon/denied-players.yml`.

## Language

The default language is English (`en`). Set the server-wide language in
`plugins/GriefPreventionDenyAddon/config.yml`:

```yaml
language: en
```

Japanese is bundled and can be selected with:

```yaml
language: ja
```

Restart the server after changing the language. Bundled language files are stored
in `plugins/GriefPreventionDenyAddon/languages/` and may be customized.

## Commands

- `/denytrust <player>` adds the player to the deny list for the claim where the command is run.
- `/undenytrust <player>` removes the player from that claim's deny list.

When `/trustlist` is run in a claim, denied player names are shown after GriefPrevention's trust list in red as `>name1 name2`, followed by `Deny`. Names come from the server's cached player profiles; a UUID is shown if a name is not cached.

The target must be online or have joined the server before. The executor must be the claim owner or have `permissiontrust` in that claim. Denial takes precedence over public access and individual trust levels for actions checked by GriefPrevention. A parent claim's deny list also applies to its subclaims, including nested subclaims, unless a subclaim has `restrictsubclaim` enabled; that subclaim then uses only its own deny list. It does not prevent walking through a claim. Claim owners and GriefPrevention's normal administrator bypasses remain effective.
