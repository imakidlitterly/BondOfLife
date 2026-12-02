# BondOfLife

Standalone Paper plugin containing the Bond of Life ability.

Build: `gradle build` (or `./gradlew build` after running `gradle wrapper` once). The jar is `build/libs/BondOfLife-1.0.0.jar`; drop it in `plugins/`.

Command: `/bondoflife` (alias `/bond`) activates it on yourself. `/bondoflife <player>` activates it on someone else.

Permissions: `bondoflife.use` (default op), `bondoflife.others` (default op).

## How it works

- While bonded the player cannot heal. Heals are absorbed by the bond instead; healing the bonded amount breaks it.
- Every 2 hits dealt removes one bonded heart; the bond breaks when none are left.
- Bonded hearts depend on players (including yourself, excluding spectators and dead players) within 10 blocks: 1 player = 3 hearts / 1.5x damage, 2-6 players = 6.5 hearts / 2x damage, 7 or more = 10 hearts / 3x damage.
- Small dark red particles drift around the bonded player.

## Locked hearts (resource pack)

With the pack loaded, the bonded hearts are drawn as locked hearts on top of the vanilla health bar, filling from the right end. One hit shows the next heart as half unlocked.
Players without the pack get a text heart bar in the actionbar instead.

1. Host `BondOfLife-pack.zip` somewhere with a direct download link.
2. Get its hash: `sha1sum BondOfLife-pack.zip`
3. Fill in `plugins/BondOfLife/config.yml` under `resource-pack` (`url`, `sha1`, optionally `force`). The plugin sends the pack on join.
   Or put the pack in `server.properties` instead and leave `url` empty; the plugin still detects when it has loaded.

Tuning: the vertical position is the `ascent` value (`-26`) in `assets/bondoflife/font/hud.json`. A smaller number moves the hearts down, a larger one moves them up. Set `fake-hearts: false` to always use the text hearts.

The overlay assumes the standard 10-heart health row (20 max health).
