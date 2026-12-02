# BondOfLife

Standalone Paper plugin containing the Bond of Life ability. Requires Paper 1.21.4 or newer and the resource pack.

Build: `gradle build`. The jar is `build/libs/BondOfLife-1.0.0.jar` and the pack is `build/generated/pack/BondOfLife-pack.zip`. Drop the jar in `plugins/`.

Command: `/bondoflife` (alias `/bond`) activates it on yourself. `/bondoflife <player>` activates it on someone else. `/bondoflife status` shows your bond.

Permissions: `bondoflife.use` (default op), `bondoflife.others` (default op).

## How it works

- While bonded the player cannot heal. Natural regeneration is simply blocked and never counts against the bond, so taking damage does not break it. Other healing (golden apples, potions, regeneration effects, other plugins) is absorbed by the bond instead, and healing the bonded amount breaks it. Set `natural-regen-counts: true` to make natural regeneration count as healing too.
- Every 2 hits dealt removes one bonded heart; the bond breaks when none are left.
- Bonded hearts depend on players (including yourself, excluding spectators and dead players) within 10 blocks: 1 player = 3 hearts / 1.5x damage, 2-6 players = 6.5 hearts / 2x damage, 7 or more = 10 hearts / 3x damage.
- Small dark red particles radiate outward from the bonded player.

## Locked hearts (resource pack)

Each bonded heart is a locked heart item model that orbits the player. One hit turns the last heart into a half heart. The models are pack-defined (`bondoflife:locked_full` and `bondoflife:locked_half`), so the pack is required: players without it see missing-texture blocks.

Set the pack in `server.properties` and restart:

```
resource-pack=https://github.com/imakidlitterly/BondOfLife/releases/download/<tag>/BondOfLife-pack.zip
resource-pack-sha1=<SHA-1 from the release notes>
require-resource-pack=true
```

The plugin no longer hosts or sends the pack itself. Players who decline are kicked when `require-resource-pack` is true.

Tuning (`config.yml`): `orbs.radius` is the orbit distance in blocks and `orbs.scale` is the size of each heart.

## GitHub Actions

- `Build` runs on every push and pull request. It builds the plugin with Gradle on Java 21 and uploads the jar and the resource pack zip as artifacts.
- `Release` runs when you push a tag like `v1.0.1`. It builds with that version and attaches the jar and `BondOfLife-pack.zip` to a GitHub release. The release notes include the pack's SHA-1.
- Dependabot checks for Gradle and Actions updates weekly.

Release: `git tag v1.0.1 && git push origin v1.0.1`
