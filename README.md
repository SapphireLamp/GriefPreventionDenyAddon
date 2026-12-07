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

The plugin JAR is created at `target/GriefPreventionDenyAddon.jar`.

## Install

Copy the JAR into the server's `plugins` directory and restart the server. GriefPrevention must also be installed. Deny entries are stored in `plugins/GriefPreventionDenyAddon/denied-players.yml`.

## Commands

- `/denytrust <player>` adds the player to the deny list for the claim where the command is run.
- `/undenytrust <player>` removes the player from that claim's deny list.

The target must be online or have joined the server before. The executor must be the claim owner or have `permissiontrust` in that claim. Denial takes precedence over public access and individual trust levels for actions checked by GriefPrevention. It does not prevent walking through a claim. Claim owners and GriefPrevention's normal administrator bypasses remain effective.
