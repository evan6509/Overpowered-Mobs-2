# Overpowered Mobs

A Fabric mod for Minecraft 26.2 that turns hostile mobs into formidable enemies with boosted stats, OP enchanted gear, charged creepers, cavalry mounts, boss bars, and more — all using vanilla items and enchantments. Clients can join a modded server without installing this mod; an optional client installation stabilizes cavalry rider rendering.

Fabric is the only supported platform. The experimental Paper port is discontinued and will receive no updates or testing.

Giants are excluded from this mod's enhancements and cavalry. Vanilla giants can still be summoned.
Previously enhanced giants are cleaned up on their first active server tick after loading: OPM modifiers, tags, generated names, and gear with OPM drop chances are removed. Unrelated modifiers, custom names, and gear with ordinary drop chances are preserved.

## Features

These descriptions follow the current `codex/development` source. See [Downloads](#downloads) for the published release and the unreleased change.

### Core
- **Mob Boosting** — Most hostile mobs have a 20% chance to receive multiplied health, damage, speed, armor, and follow range (creepers default to 50%, pillagers to 40%, and the Ender Dragon to 100%)
- **Horde Mode** — Mobs that fail the spawn roll get 3× follow range (configurable speed bonus)
- **Dynamic Drop Multiplier** — Monster loot-table drops average 1.2× without armor and 3× with armor; elites get 3× even without armor. Piñata babies are excluded
- **Dimension Multipliers** — Per-dimension stat scaling (e.g., nerf overworld, buff nether)

### Gear & Combat
- **OP Enchanted Gear** — Equippable mobs get full netherite armor (Protection X) + OP weapons — equipped gear never drops, including from elites. Pillagers retain crossbows and illusioners retain bows
- **Custom Weapon Config** — Per-mob weapon + enchantment overrides (Drowned defaults to Trident + Impaling X)
- **Piglin Gold Armor** — Piglins get gold armor instead of netherite; brutes have 50% gear chance
- **Ranged Attack Speed** — Boosted skeletons, strays, bogged, and parched shoot faster
- **Shield Gear** — Equippable hostile mobs can roll a vanilla shield in the off hand
- **Second Life** — A rare totem roll lets a hostile mob survive one lethal hit

### Mobs
- **Charged Creepers** — Creepers that pass the boost roll have a configurable charging chance (default 100%); horde creepers skip charging
- **Cavalry Mounts** — Hostile mobs can spawn riding mounts (zombie on chicken, creeper on phantom, wither skeleton on ghast, skeleton types on skeleton horses)
- **Skeleton Horsemen** — Boosted skeletons, strays, bogged, and parched have a 20% mount roll, subject to safe placement
- **Zombie Piñata** — Zombies explode into baby zombies on player kill (1% base, 75% when densely packed)
- **Evil Bunnies** — All rabbits spawn as the killer variant
- **Silverfish Speed** — Configurable extra speed for silverfish (default 1.0×, disabled)
- **Shulker Levitation** — Doubled levitation duration from shulker bullets
- **Parched** — Desert skeleton variant gets a bow like other skeletons

### Aggression & Awareness
- **Distance Speed System** — Boosted equippable mobs and creepers use configurable close/far speed targets (5.6/8.4 nominal m/s), with stat multipliers and potion effects applied on top; actual movement also depends on navigation and physics
- **Alert Sound** — Wither spawn sound plays when a boosted equippable mob spawns near a player
- **Boss Bar** — Per-player boss bar tracking the nearest boosted mob's HP (color-coded)
- **Mob Name Tags** — Boosted mobs display a red `⚡ Overpowered {MobName}` name tag
- **Zombified Piglin Hivemind** — Zombified piglins periodically anger nearby piglins (10% chance per second)
- **Angry Wolves** — Wild wolves remain angry at nearby survival/adventure players, including wolves from newly generated chunks
- **Angry Endermen** — All Endermen automatically attack nearby visible survival/adventure players within their follow range, without requiring eye contact or provocation (even with a carved pumpkin). Applies to existing and unboosted Endermen; set `enableAngryEndermen` to `false` and use `/opm reload` to restore vanilla targeting.
- **Water-resistant Endermen** — Endermen no longer take damage from water or rain
- **Enderman Teleport Strike** — Endermen can blink near their combat target and strike on a cooldown
- **Creeper Chain Detonation** — Charged creeper explosions prime nearby charged creepers in sequence
- **Phantom Packs** — Night-time phantom spawning uses configurable pack sizes
- **Boosted Wardens** — Boosted Wardens have an extended sculk vibration listener range

### Events
- **Stronghold Mob Wave** — Entering a stronghold (follow_ender_eye advancement) attempts to spawn eight boosted mobs by default, subject to safe placement
- **Elite Mobs** — A rare tier layered on boosted mobs has extra stats, a purple elite name, and soul-fire particles

### Commands
- **Test Mode** — Forces configured random mechanics to 100% for testing, including mob boosting, charged creepers, cavalry, piñatas, piglin brute gear, and piglin hive alerts

## Config

`config/overpoweredmobs.json` is auto-generated on first launch.
Invalid config files are preserved. Failed reloads retain the current settings and report an error; an invalid file at startup uses defaults in memory until the file is corrected. Saves require atomic replacement; if the filesystem does not support it, saving fails and preserves the original file.
Per-mob entries inherit the stat multipliers in `defaults` unless they specify an override.
Explicit per-mob multipliers in older configs are preserved, even when they match shipped defaults. Remove a per-mob field to make it inherit the global value.
The global `spawnChance` defaults to `0.2` (20%). Existing configs keep their saved value; set the top-level `spawnChance` to `0.2` and run `/opm reload` to apply the new rate. Per-mob `spawnChance` overrides still take precedence.
Default per-mob boost chances are 50% for creepers, 40% for pillagers, and 100% for the Ender Dragon. To update an existing config, use `/opm set creeper spawnchance 0.5`, `/opm set pillager spawnchance 0.4`, and `/opm set ender_dragon spawnchance 1.0`.

### Default multipliers

| Attribute       | Default |
|-----------------|---------|
| Health          | 2.0×    |
| Damage          | 2.0×    |
| Speed           | 1.0×    |
| Armor           | 2.0×    |
| Follow Range    | 2.0×    |
| XP              | 3.0×    |

### Default config example

The example below matches shipped defaults. Dimension scaling is neutral unless you add entries to `dimensions` (for example, `"minecraft:the_nether": 0.5`).

```json
{
  "configFormatVersion": 2,
  "enableGear": true,
  "testMode": false,
  "enableCavalry": true,
  "enablePinata": true,
  "enableBossBar": true,
  "bossBarRange": 32.0,
  "enableMobNames": true,
  "enableAlertSound": true,
  "enableAggro": true,
  "aggroFollowRange": 128.0,
  "enableDistanceSpeed": true,
  "aggroCloseSpeed": 5.6,
  "aggroFarSpeed": 8.4,
  "aggroSlowRange": 10.0,
  "rangedAttackSpeedMultiplier": 2.0,
  "ghastExplosionMultiplier": 3.0,
  "piglinBruteGearChance": 0.5,
  "silverfishSpeedMultiplier": 1.0,
  "shulkerLevitationDurationMultiplier": 2.0,
  "enableEvilBunnies": true,
  "enablePiglinHive": true,
  "piglinHiveChance": 0.1,
  "piglinHiveRange": 32.0,
  "enableStrongholdMobs": true,
  "strongholdMobCount": 8,
  "enableAngryWolves": true,
  "enableAngryEndermen": true,
  "enableWaterEndermen": true,
  "chargedCreeperChance": 1.0,
  "spawnChance": 0.2,
  "hordeSpeedMultiplier": 1.0,
  "hordeFollowRangeMultiplier": 3.0,
  "enableEndermanTeleportStrike": true,
  "endermanTeleportCooldown": 100,
  "endermanTeleportMinRange": 4.0,
  "endermanTeleportMaxRange": 16.0,
  "enableCreeperChainDetonation": true,
  "creeperChainRadius": 12.0,
  "enablePhantomPacks": true,
  "phantomPackMinSize": 2,
  "phantomPackMaxSize": 4,
  "enableWardenSensorBoost": true,
  "wardenSensorRange": 32.0,
  "enableShieldGear": true,
  "shieldChance": 0.25,
  "enableTotemSecondLife": true,
  "totemChance": 0.03,
  "enableEliteMobs": true,
  "eliteChance": 0.05,
  "eliteHealthMultiplier": 3.0,
  "eliteDamageMultiplier": 2.0,
  "eliteSpeedMultiplier": 1.25,
  "eliteArmorMultiplier": 2.0,
  "eliteFollowRangeMultiplier": 1.5,
  "defaults": {
    "healthMultiplier": 2.0,
    "damageMultiplier": 2.0,
    "speedMultiplier": 1.0,
    "armorMultiplier": 2.0,
    "followRangeMultiplier": 2.0,
    "xpMultiplier": 3.0
  },
  "mobs": {
    "minecraft:pillager": { "spawnChance": 0.4 },
    "minecraft:creeper": { "spawnChance": 0.5 },
    "minecraft:ender_dragon": { "spawnChance": 1.0 },
    "minecraft:drowned": {
      "weapon": "minecraft:trident",
      "weaponEnchantments": { "minecraft:impaling": 10 }
    }
  },
  "dimensions": {},
  "cavalry": [
    { "rider": "minecraft:zombie", "mount": "minecraft:chicken", "chance": 0.15, "baby": true },
    { "rider": "minecraft:creeper", "mount": "minecraft:phantom", "chance": 0.03, "baby": false },
    { "rider": "minecraft:wither_skeleton", "mount": "minecraft:ghast", "chance": 0.03, "baby": false },
    { "rider": "minecraft:skeleton", "mount": "minecraft:skeleton_horse", "chance": 0.2, "baby": false },
    { "rider": "minecraft:stray", "mount": "minecraft:skeleton_horse", "chance": 0.2, "baby": false },
    { "rider": "minecraft:bogged", "mount": "minecraft:skeleton_horse", "chance": 0.2, "baby": false },
    { "rider": "minecraft:parched", "mount": "minecraft:skeleton_horse", "chance": 0.2, "baby": false }
  ],
  "zombiePiñataChance": 0.01,
  "zombiePiñataCount": 2
}
```

## Commands

All `/opm` commands require **operator** permission.

| Command                                | Description                      |
|----------------------------------------|----------------------------------|
| `/opm status`                          | Show current multipliers         |
| `/opm set <mob> <attr> <value>`        | Set a multiplier                 |
| `/opm reload`                          | Reload config from disk          |
| `/opm reset`                           | Reset config to defaults         |
| `/opm test`                            | Toggle test mode (100% odds)     |
| `/opm testsword`                       | Give yourself a powerful sword for testing mob kills |
| `/opm cavalry <rider> <mount>`         | Spawn a rider on a mount for testing |

`<attr>` may be `health`, `damage`, `speed`, `armor`, `followRange`, `xp`, or `spawnchance`. Multipliers accept `0.1`–`100.0`; `spawnchance` accepts `0.0`–`1.0`. Mob IDs accept an optional `minecraft:` prefix. These settings are per-mob overrides; edit `defaults` or the top-level `spawnChance` in the JSON for global changes, then reload.

Run `/opm testsword` as a player to receive an unbreakable netherite **OPM Test Sword**, with +2,040 bonus attack damage and a fast attack cooldown. It has no Looting enchantment, so it preserves normal kill-drop behavior. If your inventory is full, the sword drops at your feet for you to pick up.

Drops remain dynamic: supported monster loot-table drops average 1.2× without armor and 3× with armor, with fractional extras rolled randomly. Elites always get 3×; piñata babies are excluded. Equipped gear is excluded, and boosted mobs' armor and weapons never drop, including from elites.

## Downloads

The latest published release, checked on 2026-10-24, is [v0.3.4](https://github.com/evan6509/Overpowered-Mobs-2/releases/tag/v0.3.4) (2026-10-11). Its installable asset is [`overpoweredmobs-0.3.4+mc26.2-b128.jar`](https://github.com/evan6509/Overpowered-Mobs-2/releases/download/v0.3.4/overpoweredmobs-0.3.4%2Bmc26.2-b128.jar).

Current development adds safer Enderman teleport-strike destinations (loaded chunks, world border, floor support, collision and liquid checks); that fix is not included in v0.3.4. Both the published artifact and current build target Minecraft 26.2. The metadata predicate `>=26.2` does not establish support for 26.3 or later.

For a dedicated server, install Fabric Loader and put Fabric API plus the mod JAR in the server’s `mods` directory. Clients do not need this mod. For single-player or the optional client rendering fix, use a Fabric client with Fabric API and this JAR in its `mods` directory.

Changes are developed on `codex/development` and reviewed in a PR into `main`. Successful pushes to `main` publish a patch release and its JAR; rerunning an already published commit keeps its existing release. Development pushes, PRs into `main`, and manual workflow runs only build and verify the mod. Successful builds upload the installable JAR as the `fabric-mod` Actions artifact with 30-day retention.

Release numbering follows GitHub release history; `mod_version` in `gradle.properties` sets the local version and can request a higher release version. For custom release notes, add `.github/release-notes/v<version>.md`; otherwise, notes list the commits since the previous version.

## Build

```bash
./gradlew build
```

Output: `build/libs/overpoweredmobs-<version>+mc26.2-b<build_number>.jar`

Local builds use `mod_version=0.3.2` unless `OPM_VERSION` overrides it; this local default is separate from the latest published release. The JAR includes a build number from the git commit count. To deploy it to a local test server and remove older Overpowered Mobs JARs there, run:

```bash
./gradlew deployToTestServer -PtestServerModsDir="/path/to/server/mods"
```

## Requirements

- Minecraft 26.2
- Fabric Loader 0.19.3+
- Fabric API 0.154.2+
- Java 25

## Validation

The repository has no committed test suite or test dependencies. The release workflow builds the mod and verifies the installable JAR with `python3 scripts/verify_mod_jar.py`; this checks packaging, not gameplay. The [October 10 audit](docs/bug-fixes-2026-10-10.md#validation) records temporary automated probes and startup checks, with explicit limits: no running world or connected-client gameplay validation. This README audit did not run a build, tests, Minecraft, deployment, or release publication.
