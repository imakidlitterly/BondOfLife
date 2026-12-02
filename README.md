# BondOfLife

Standalone Paper plugin containing the Bond of Life ability.

Build: `gradle build` (or `./gradlew build` after running `gradle wrapper` once). The jar is `build/libs/BondOfLife-1.0.0.jar`; drop it in `plugins/`.

Command: `/bondoflife` (alias `/bond`) activates it on yourself. `/bondoflife <player>` activates it on someone else.

Permissions: `bondoflife.use` (default op), `bondoflife.others` (default op).

## Fake hearts (resource pack)

With the pack loaded, the bond is shown as a row of custom hearts above the vanilla health and armor bars. Half hearts show the progress towards the next heart being spent. Players without the pack get the old text hearts in the actionbar.

1. Host `BondOfLife-pack.zip` somewhere with a direct download link.
2. Get its hash: `sha1sum BondOfLife-pack.zip`
3. Fill in `plugins/BondOfLife/config.yml` under `resource-pack` (`url`, `sha1`, optionally `force`). The plugin sends the pack on join.
   Or put the pack in `server.properties` instead and leave `url` empty; the plugin still detects when it has loaded.

Tuning: the vertical position is the `ascent` value (`-6`) in `assets/bondoflife/font/hud.json`. A smaller number moves the hearts down, a larger one moves them up. Set `fake-hearts: false` to always use the text hearts.
