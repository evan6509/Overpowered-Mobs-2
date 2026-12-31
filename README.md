# Overpowered Mobs

A Fabric mod for Minecraft 26.2, 26.3, 26.4, and 26.4.1 that turns hostile mobs into formidable enemies with boosted stats, OP enchanted gear, charged creepers, cavalry mounts, boss bars, and more. It uses vanilla items for client compatibility.

Fabric is the only supported platform. The experimental Paper port is discontinued and will receive no updates or testing.

Giants are excluded from this mod's enhancements and cavalry. Vanilla giants can still be summoned.
Previously enhanced giants are cleaned up on their first active server tick after loading: OPM modifiers, tags, generated names, and gear with OPM drop chances are removed. Unrelated modifiers, custom names, and gear with ordinary drop chances are preserved.

## Features

### Core
- **Mob Boosting** — Most hostile mobs have a 20% chance to receive multiplied health, damage, speed, armor, and follow range (creepers default to 50%, pillagers to 40%, and the Ender Dragon to 100%)
- **Horde Mode** — Mobs that fail the spawn roll get 3× follow range (configurable speed bonus)
- **Dynamic Drop Multiplier** — 1.2× drops without armor, 3× with armor
- **Dimension Multipliers** — Per-dimension stat scaling (e.g., nerf overworld, buff nether)

### Gear & Combat
- **OP Enchanted Gear** — Equippable mobs get full netherite armor (Protection X) + OP weapons — equipped gear never drops, including from elites. Pillagers retain crossbows and illusioners retain bows
- **Custom Weapon Config** — Per-mob weapon + enchantment overrides (Drowned defaults to Trident + Impaling X)
- **Piglin Gold Armor** — Piglins get gold armor instead of netherite; brutes have 50% gear chance
- **Ranged Attack Speed** — Boosted skeletons, strays, bogged, and parched read `rangedAttackSpeedMultiplier` after each shot. Bows retain the vanilla 20-tick draw and at least one cooldown tick. Boosted ghasts use the same multiplier, with a maximum of 30× so the warning and shot occupy separate ticks.
- **Shield Gear** — Equippable hostile mobs can roll a vanilla shield in the off hand
- **Second Life** — A rare totem roll lets a hostile mob survive one lethal hit

### Mobs
- **Charged Creepers** — Configurable chance (default 100%) for creepers to spawn visually charged
- **Cavalry Mounts** — Hostile mobs can spawn riding mounts (zombie on chicken, creeper on phantom, wither skeleton on ghast, skeleton types on skeleton horses). New automatically generated skeleton horsemen count toward the normal hostile cap. Unclaimed horses can despawn after their rider disappears. Riding, saddling, naming, equipping or leashing a horse protects it. Horses from older saves without the new origin marker and `/opm cavalry` mounts are exempt.
- **Skeleton Horsemen** — Skeletons, strays, bogged, and parched can spawn on skeleton horses (20%)
- **Zombie Piñata** — Zombies explode into baby zombies on player kill (1% base, 75% when densely packed)
- **Evil Bunnies** — Spawned, bred and previously saved rabbits become the killer variant when enabled.
- **Silverfish Speed** — Configurable extra speed for silverfish (default 1.0×, disabled)
- **Shulker Levitation** — Doubled levitation duration from shulker bullets
- **Parched** — Desert skeleton variant gets a bow like other skeletons

### Aggression & Awareness
- **Distance Speed System** — Boosted mobs use configurable close/far speed targets (5.6/8.4 nominal m/s), with stat multipliers and potion effects applied on top; actual movement also depends on navigation and physics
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
- **Stronghold Mob Wave** — Entering a stronghold (follow_ender_eye advancement) spawns a wave of boosted mobs
- **Elite Mobs** — A rare tier layered on boosted mobs has extra stats, a purple elite name, and soul-fire particles

### Commands
- **Test Mode** — Forces configured random mechanics to 100% for testing, including mob boosting, charged creepers, cavalry, piñatas, piglin brute gear, and piglin hive alerts

## Config

`config/overpoweredmobs.json` is auto-generated on first launch.
Invalid config files are preserved. A failed reload keeps the active settings. An invalid file at startup uses in-memory defaults. After either failure, `/opm set` and `/opm test` cannot save until you correct the file and run `/opm reload`. An explicit `/opm reset` replaces the file with defaults. Saves use atomic replacement.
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

### Full config structure

```json
{
  "configFormatVersion": 2,
  "enableGear": true,
  "enableCavalry": true,
  "enablePinata": true,
  "testMode": false,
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
  "rangedAttackSpeedMultiplier": 2.0,
  "ghastExplosionMultiplier": 3.0,
  "piglinBruteGearChance": 0.5,
  "silverfishSpeedMultiplier": 1.0,
  "shulkerLevitationDurationMultiplier": 2.0,
  "hordeSpeedMultiplier": 1.0,
  "hordeFollowRangeMultiplier": 3.0,
  "spawnChance": 0.2,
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

`<attr>` may be `health`, `damage`, `speed`, `armor`, `followRange`, `xp`, or `spawnchance`.

Run `/opm testsword` as a player to receive an unbreakable netherite **OPM Test Sword**, with +2,040 bonus attack damage and a fast attack cooldown. It has no Looting enchantment, so it preserves normal kill-drop behavior. If your inventory is full, the sword drops at your feet for you to pick up.

Drops remain dynamic: monster loot-table drops are multiplied by 1.2× without armor and 3× with armor. Equipped gear is excluded, and boosted mobs' armor and weapons never drop, including from elites.

Curing a zombie villager returns picked-up equipment. Older elite saves used the same guaranteed drop chance for generated gear and pickups. Cures return ambiguous shields and ordinary configured weapons from those saves, even if the mod originally supplied them. Newly generated gear, identifiable legacy armor and weapons with above-limit enchantments, and legacy offhand totems stay out of cure drops.

## Downloads

Choose the Fabric JAR matching your exact Minecraft version from [GitHub Releases](https://github.com/evan6509/Overpowered-Mobs-2/releases). Install only one Overpowered Mobs JAR. If your target has no published asset yet, build it locally.

Changes are developed on `codex/development` and reviewed in a PR into `main`. Every successful push to `main` publishes a patch release with one verified JAR per Minecraft version. Development pushes, PRs, and manual workflow runs only build and verify the mod.

Release numbering follows GitHub release history; `mod_version` in `gradle.properties` sets the local version and can request a higher release version. For custom release notes, add `.github/release-notes/v<version>.md`; otherwise, notes list the commits since the previous version.

## Build

Use Java 25. Running `./gradlew build` keeps the original Minecraft 26.2 default. Select a different target with `-Pminecraft_version`. The matching Fabric dependencies come from `versions/<minecraft>.properties`.

```bash
./gradlew build -Pminecraft_version=26.3
./gradlew build -Pminecraft_version=26.4
./gradlew build -Pminecraft_version=26.4.1
```

Installable JARs appear in `build/libs/overpoweredmobs-<version>+mc<minecraft>-b<build_number>.jar`. The build number is the Git commit count. The `-sources.jar` files contain source code only.

To run the packaged mod in an isolated Fabric GameTest world, use the smoke test. It checks permissions, sword delivery, invalid config recovery, real horde initialization, cavalry cleanup, piglin gear, conversions, Enderman targeting, ranged attack timing, Warden vibrations and path-cache correctness. The recovery cases intentionally log config errors. Each invocation uses a new disposable world and config under `build/smoke-run/<minecraft>/<run-id>`.

```bash
./gradlew runBench -Pbench -PbenchSmoke -Pminecraft_version=26.3
```

To deploy to a local test server and remove older Overpowered Mobs JARs there, specify the target version and the server's mods directory.

```bash
./gradlew deployToTestServer -Pminecraft_version=26.3 -PtestServerModsDir="/path/to/server/mods"
```

## Requirements

All builds require Java 25. Use the Fabric API build for your Minecraft version.

| Minecraft | Minimum Fabric Loader | Fabric API used for the build |
|---|---|---|
| 26.2 | 0.19.3 | 0.154.2+26.2 |
| 26.3 | 0.20.1 | 0.170.0+26.3 |
| 26.4 | 0.20.1 | 0.169.4+26.4 |
| 26.4.1 | 0.20.1 | 0.170.1+26.4.1 |
