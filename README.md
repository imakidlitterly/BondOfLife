# BondOfLife

Standalone Paper plugin containing the Bond of Life ability.

Build: `gradle build` (or `./gradlew build` after running `gradle wrapper` once). The jar is `build/libs/BondOfLife-1.0.0.jar`; drop it in `plugins/`. The resource pack is built from `resource-pack/` and bundled inside the jar.

Command: `/bondoflife` (alias `/bond`) activates it on yourself. `/bondoflife <player>` activates it on someone else. `/bondoflife pack` re-sends the resource pack to you.

Permissions: `bondoflife.use` (default op), `bondoflife.others` (default op).

## How it works

- While bonded the player cannot heal. Heals are absorbed by the bond instead; healing the bonded amount breaks it.
- Every 2 hits dealt removes one bonded heart; the bond breaks when none are left.
- Bonded hearts depend on players (including yourself, excluding spectators and dead players) within 10 blocks: 1 player = 3 hearts / 1.5x damage, 2-6 players = 6.5 hearts / 2x damage, 7 or more = 10 hearts / 3x damage.
- Small dark red particles radiate outward from the bonded player.

## Locked hearts (resource pack)

With the pack loaded, the bonded hearts are drawn as locked hearts on top of the vanilla health bar, filling from the right end. One hit shows the next heart as half unlocked.
Players without the pack get a text heart bar in the actionbar instead, so if you only see text hearts the pack has not loaded.

The plugin serves the pack itself:

1. Open the TCP port set in `resource-pack.host.port` (default `8123`) on your server or host firewall.
2. Start the server. Players are sent `http://<address they joined with>:8123/BondOfLife-pack.zip` when they join. If that address is wrong (proxies, odd setups), set `resource-pack.host.public-address`.
3. If a player declined or it failed, they can run `/bondoflife pack`. Failures are logged to the console with the URL that was used.

Other options: set `resource-pack.url` (and `sha1`) to a pack you host elsewhere, such as the GitHub release asset, or set `resource-pack.host.enabled: false` and use `server.properties`.

Tuning: the vertical position is the `ascent` value (`-26`) in `resource-pack/assets/bondoflife/font/hud.json`. A smaller number moves the hearts down, a larger one moves them up. Set `fake-hearts: false` to always use the text hearts.

The overlay assumes the standard 10-heart health row (20 max health). The actionbar draws a faint dark backdrop behind its text; this layout keeps it to a few pixels wide, and setting Text Background Opacity to 0% removes it.

## GitHub Actions

- `Build` runs on every push and pull request. It builds the plugin with Gradle on Java 21 and uploads the jar and the resource pack zip as artifacts.
- `Release` runs when you push a tag like `v1.0.1`. It builds with that version and attaches the jar and `BondOfLife-pack.zip` to a GitHub release. The release notes include the pack's SHA-1.
- Dependabot checks for Gradle and Actions updates weekly.

Release: `git tag v1.0.1 && git push origin v1.0.1`
