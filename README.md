# BondOfLife

Bond Of Life Ability
(Based on command usage currently no Cooldown, Texture(talking about the Actionbar/Timer)
will be updated soon enough.)
## Commands and permissions

| Command | What it does |
| --- | --- |
| `/bondoflife` (alias `/bond`) | Activates Bond of Life on yourself |
| `/bondoflife <player>` | Activates it on another player |
| `/bondoflife status` | Shows your bond: hearts left, damage multiplier and hit progress |

| Permission | Default | Use |
| --- | --- | --- |
| `bondoflife.use` | op | Activate Bond of Life on yourself |
| `bondoflife.others` | op | Activate it on other players |

## How this works

- **Tier:** when the bond of life has been activated, any entity within 10 blocks is counted which such are players (including you and if enabled will also include mobs)
  - 1 = 3 bonded hearts and 1.5x damage
  - 2 to 6 = 6.5 bonded hearts and 2x damage
  - 7 or more = 10 bonded hearts and 3x damage
- **Locked hearts:** the bonded hearts are the one you see that have the custom texture and are the last heart at the right end of the health bar. 
which locks the healing so health will not regenerate/heal back.
- **Breaking it:** every 2 hits you deal will unlock one bonded heart. The bond will break when there is one left
- **Damage:** while bonded, the damage you will deal is multiplied by the multiplier stated on tiers.
- **Effects:** now this has a small dark red particles radiate from the bonded player, with sounds on activation, on each unlocked heart and when the bond breaks.

## Resource pack

The plugin creates a new health bar by using a custom font, so yes the pack is necessary and required. Since the pack hides the vanilla hearts and the plugin creates/makes the red hearts, absorption hearts and the locked hearts in their place. The red and absorption hearts use vanilla art but the bonded hearts do not and are custom.

Players without the pack loaded keep the normal vanilla hearts and don't see the locked hearts. The bond will still work for them and can only see if they type `/bond status`

Set the pack in `server.properties` and restart:

```
resource-pack=https://github.com/imakidlitterly/BondOfLife/releases/download/<tag>/BondOfLife-pack.zip
resource-pack-sha1=<SHA-1 from the release notes>
require-resource-pack=true
```

The SHA-1 (basically its the key) changes every time the pack changes, so you would need to update it after each update i make to the repo/plugin

## Configuration

`plugins/BondOfLife/config.yml`:

| Key | Default | Meaning |
| --- | --- | --- |
| `hud.enabled` | `true` | Draw the heart bar |
| `tier.count-mobs` | `true` | Count nearby mobs when working out the tier |
| `tier.hostile-only` | `false` | Only count hostile mobs |
| `orbs.enabled` | `false` | Show floating locked hearts orbiting the player |
| `orbs.radius` | `1.2` | Orbit distance in blocks |
| `orbs.scale` | `0.4` | Size of each orbiting heart |
