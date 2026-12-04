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
| `/bondoflife dual 1` | Activates Dual Bond Mode 1 on yourself |
| `/bondoflife dual 2` | Activates Dual Bond Mode 2 on yourself |
| `/bondoflife dash` | Dual Bond: does the dash (Mode 1) or the AoE (Mode 2) |

| Permission | Default | Use |
| --- | --- | --- |
| `bondoflife.use` | op | Activate Bond of Life or Dual Bond on yourself |
| `bondoflife.others` | op | Activate it on other players |

## How this works

- **Tier:** when the bond of life has been activated, any entity within 10 blocks is counted which such are players (including you and if enabled will also include mobs)
  - 1 = 3 bonded hearts and 1.5x damage
  - 2 to 6 = 6.5 bonded hearts and 2x damage
  - 7 or more = 10 bonded hearts and 3x damage
- **Locked hearts:** the bonded hearts are the one you see that have the custom texture and are the last heart at the right end of the health bar. 
which locks the healing of those hearts so they will not regenerate/heal back.
- **Breaking it:** every 2 hits you deal will unlock one bonded heart. The bond will break when there are none left
- **Damage:** while bonded, the damage you will deal is multiplied by the multiplier stated on tiers.
- **Effects:** now this has a small dark red particles radiate from the bonded player, with sounds on activation, on each unlocked heart and when the bond breaks.

## Dual Bond

This is a different ability from the normal Bond of Life, so it doesn't use the tiers or the damage multiplier. It uses the same bonded hearts, so you can't heal them back either. You can't use the normal bond and Dual Bond at the same time.

**Mode 1** (`/bond dual 1`)

- Lasts 25 seconds in total.
- Every strong hit you land (it has to be a fully charged attack, no weak hits or spam) bonds one of your hearts, up to 5 hearts.
- With at least 2 bonded hearts you can use `/bond dash` to dash forward, which damages everything in its path and breaks cobwebs.
- Dash damage depends on the bonded hearts: 2 = 1 heart, 3 = 1.5 hearts, 4 = 2 hearts, 5 = 3.5 hearts.
- Using a dash resets your bonded hearts back to 0, and you can keep dashing until the 25 seconds end.
- The dash leaves a purple particle trail.

**Mode 2** (`/bond dual 2`)

- All 10 hearts are bonded instantly, so you cannot heal.
- A 5 second timer starts, and you cant use your ability again until it is over.
- After the 5 seconds, use `/bond dash` for a big purple AOE circle that spreads out from you (8 blocks) and deals 7 hearts of damage once.
- Using it ends the bond. If you dont use the ability within 15 seconds after the timer ends, it expires.

## Resource pack

The plugin creates a new health bar by using a custom font, so yes the pack is necessary and required. Since the pack hides the vanilla hearts and the plugin creates/makes the red hearts, absorption hearts and the locked hearts in their place. The red, absorption and bonded hearts all use custom art.

Players without the pack loaded keep the normal vanilla hearts and dont see the locked hearts, and they may see missing-character boxes in the action bar. The bond will still work for them and can only see if they type `/bond status`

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
| `dual.mode1.duration-seconds` | `25` | How long Mode 1 lasts |
| `dual.mode1.max-hearts` | `5` | Most hearts Mode 1 can bond |
| `dual.mode1.min-hearts-to-dash` | `2` | Bonded hearts needed to dash |
| `dual.mode1.strong-hit-charge` | `0.9` | How charged an attack must be to count as a strong hit |
| `dual.mode1.dash-ticks` | `6` | How long the dash lasts, in ticks |
| `dual.mode1.dash-speed` | `1.4` | How fast the dash moves you |
| `dual.mode1.dash-damage.2` to `.5` | `1.0`, `1.5`, `2.0`, `3.5` | Dash damage in hearts for 2 to 5 bonded hearts |
| `dual.mode2.charge-seconds` | `5` | Charge time before the AoE can be used |
| `dual.mode2.ready-seconds` | `15` | How long the AoE stays ready before it expires |
| `dual.mode2.radius` | `8` | AoE radius in blocks |
| `dual.mode2.damage-hearts` | `7` | AoE damage in hearts |
