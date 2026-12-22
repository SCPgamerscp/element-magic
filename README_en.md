# Element Magic

> **Language / 言語:** [日本語](README.md) | **English**

[![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A?logo=minecraft&logoColor=white)](#requirements)
[![Forge](https://img.shields.io/badge/Forge-47.2.0+-2C3E50)](#requirements)
[![Version](https://img.shields.io/badge/Version-1.1.38-8E44AD)](#)
[![License](https://img.shields.io/badge/License-All%20Rights%20Reserved-lightgrey)](#license--credits)

**Element Magic** is a major addon mod for **[Iron's Spells 'n Spellbooks](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks)** on Minecraft Forge `1.20.1`.  
It adds **92 original spells**, **29 custom status effects**, **3 custom enchantments**, and **2 multi-phase custom witch bosses** complete with looping boss BGM, custom GeckoLib models, facial expressions, dialogues, titles, summon spells, and advancements.

---

## Key Features

- **92 Original Spells**: Danmaku barrages, lasers, domain expansion, time stop, black holes, buffs/debuffs, utility magic, and boss summons.
- **2 Three-Phase Witch Bosses**: Custom GeckoLib models, facial expressions, looping custom BGM, chat & title announcements, chase teleportation, and multiplayer HP scaling.
- **3 Custom Enchantments**: *Absolute Unbreakable*, *Immortal Blessing*, and *Mana Regen Multiplier*.
- **Dedicated Creative Tab**: The **Element Magic** tab includes spawn eggs, Astral Elixir, all max-level enchanted books, and all max-level spell scrolls.
- **Configurable Boss Animations**: Toggle Asteria between Iron's Spells 'n Spellbooks animations and her original custom animations via config.

---

## Requirements

| Requirement | Version |
| :--- | :--- |
| **Minecraft** | `1.20.1` |
| **Mod Loader** | Minecraft Forge `47.2.0+` (`[47,)`) |
| **Java** | Java 17 |
| **Required Dependency** | [Iron's Spells 'n Spellbooks](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks) (and its dependencies: GeckoLib 4, Curios API, Caelus API, PlayerAnimator) |

---

## Installation

1. Install Minecraft Forge `47.2.0` or newer for Minecraft `1.20.1`.
2. Place **Iron's Spells 'n Spellbooks** and its required dependencies into your `mods` folder.
3. Extract the release archive (e.g. `elementmagic-1.1.38-jar.zip`) and copy `elementmagic-1.1.38.jar` into your `mods` folder.
4. Launch Minecraft.

---

## Bosses

### 1. Asteria, the Stargazing Witch (`elementmagic:asteria`)
An endgame boss who unleashes Element Magic's combat spells nonstop across three escalating phases.

- **Stats**: **7,000 HP × 3 phases** (scales +50% per additional nearby player in multiplayer), **300 Armor**, **1.0 Knockback Resistance**, constant **95% damage reduction**, per-hit damage cap (5% of max HP), **4 HP/sec** regeneration.
- **Spells & AI**: Randomly casts **76 Element Magic combat spells** (`Lv10` in Phase 1 → `Lv15` in Phase 2 → `Lv20` in Phase 3), exact **1-second** cooldown after each cast (excluding cast time), and chase teleportation when targets flee or hide behind terrain.
- **Presentation**: Purple BossBar, custom looping boss BGM, intro/phase-shift/defeat dialogues & screen titles, 32 facial expressions, and a 500-entity safety cap for boss spell entities.
- **Aggro**: Hostile to players; neutral to non-player mobs unless provoked.
- **Summoning**: **Summon Asteria** (`elementmagic:summon_asteria`) spell/scroll or Spawn Egg.
- **Drops**:
  - 7–15× random **Level 50 Spell Scrolls**
  - 5–10× **Astral Elixir** (`elementmagic:astral_elixir`)
- **Advancement**: `defeat_asteria`

### 2. Apprentice Witch Lumina (`elementmagic:apprentice_witch`)
An enthusiastic apprentice witch who challenges players using vanilla Iron's Spells 'n Spellbooks magic.

- **Stats**: **3,000 HP × 3 phases** (scales +50% per additional nearby player in multiplayer), **100 Armor**, **1.0 Knockback Resistance**, constant **95% damage reduction**, per-hit damage cap (5% of max HP), **6 HP/sec** regeneration.
- **Spells & AI**: Randomly casts vanilla **Iron's Spells 'n Spellbooks** combat spells (`Lv10` → `Lv15` → `Lv20`), exact **1-second** cooldown after each cast (excluding cast time), and chase teleportation with dialogue.
- **Presentation**: Pink BossBar, custom looping Celtic battle BGM, Iron's Spells casting animations + 21 facial expressions, intro/phase-shift/defeat dialogues & screen titles, and no entity cap.
- **Aggro**: Hostile to players; neutral to non-player mobs unless provoked.
- **Summoning**: **Summon Apprentice Witch Lumina** (`elementmagic:summon_apprentice_witch`) spell/scroll or Spawn Egg.
- **Drops**:
  - 10–20× random **Level 20 Spell Scrolls**
  - 10–20× **Totem of Undying**
  - 10–20× **Enchanted Golden Apple**
- **Advancement**: `defeat_apprentice_witch`

---

## Custom Enchantments

| Enchantment | ID | Description |
| :--- | :--- | :--- |
| **Absolute Unbreakable** | `elementmagic:absolute_unbreakable` | Adds the `Unbreakable` tag and restores full durability every second across the entire player inventory (mainhand, offhand, armor, and slots). When applied to non-damageable consumables (Totem of Undying, food, potions, scrolls, arrows, etc.), prevents them from being consumed. Available from the Enchanting Table and compatible with Unbreaking & Mending. |
| **Immortal Blessing** | `elementmagic:immortal_blessing` | Grants powerful protection against fatal damage. |
| **Mana Regen Multiplier** | `elementmagic:mana_regen_multiplier` | Significantly boosts natural mana regeneration. |

---

## Items & Creative Tab

- **Element Magic Creative Tab**: Houses both boss spawn eggs, **Astral Elixir**, max-level enchanted books for all Element Magic enchantments, and max-level scrolls for all 92 Element Magic spells.
- **Astral Elixir (`elementmagic:astral_elixir`)**: Special high-tier elixir dropped by Asteria.

---

## Spells (92 Total)

<details>
<summary>Expand full list of 92 spells</summary>

- **Danmaku & Touhou-Inspired**: Danmaku Shot, Danmaku Breath, Danmaku Rain, Danmaku Meister, Raise Danmaku, Barrier "Mesh of Light & Darkness", Scarlet Sign "Scarlet Meister", Innate Dream, Fantasy Seal, Love Sign "Master Spark", Secret Arts "Inherited Ritual", Night Sparrow "Midnight Chorus Master", Response "Youkai Polygraph", Barrier "Double Black Death Butterfly", Clownpiece, Crimson Young Moon, Hyahha Bakka
- **High-Power & Area Combat**: Hell Domain Expansion, Railgun, Hyper Black Hole, Super Ionized Plasma, Reincarnation Truck, The World, Apostle Beam, Abyss Blast, Ultimate Eater, Magic Impact, Googol Slash, Slash Barrier, Blazing Star, Sun Storm, Storm Barrage, Blood Rain, Flying Blood Slash, Sea of Fire, Fire Frying Pan, Trident Bomb, Frost Beam, Arrow Storm, True Arrow Volley, Poison Arrow Storm, Acid Storm, Poison Splash Storm, True Blaze Storm, True Starfall, True Chain Lightning, Chain Chain Creeper, Multi Eldritch Blast, Enhanced Dragon Breath, Enhanced Electrocute, Slime Block, Bloom
- **Buffs, Debuffs & Healing**: Sword Dance, Invincibility, Void Strike, Dragon Skin, Divine Blessing, Limit Break, Sure Hit, Damage Multiply, Freeze Multiply, Effect Multiply, Eternal Fire, Accumulating Poison, Lethal Poison, True Blight, Curse of Bleeding, Anti-Heal, Ice Afterimage, True Root Binding, True Predator, True Counterspell, King of Throwing, Shoes of Determination, Healing Determination, Crystal Heal
- **Utility**: Enchant Synthesis, Enchant Separation, Scroll Empower, Potion Empower, Multiply, Mass Break Hammer, Resource Detection, Great Sky Magic: Weather Formula, Great Sky Magic: Sun Reversal Formula, Rare Drop Guarantee, Breeding Blessing, Torch Placement, Glowstone Placement, Archangel's Wings
- **Boss Summons**: Summon Asteria, Summon Apprentice Witch Lumina

</details>

---

## Configuration

Generated at `config/elementmagic-common.toml` on first launch:

```toml
[boss_animations]
    # If true, Asteria uses Iron's Spells 'n Spellbooks' built-in animations (pose-aligned model).
    # If false, Asteria uses her original custom model and animations.
    useIronsSpellsAnimationsForAsteria = true
```

---

## Building from Source

1. Ensure **JDK 17** is installed.
2. Place `irons_spellbooks.jar` (for Minecraft 1.20.1) in the `libs/` directory.
3. Run the Gradle build:
   ```bash
   # Linux / macOS
   ./gradlew build

   # Windows
   gradlew.bat build
   ```
4. The compiled mod JAR will be output to `build/libs/elementmagic-1.1.38.jar`.

---

## License & Credits

- **Author**: ecrea
- **License**: All Rights Reserved (per `mods.toml`)
- **Dependencies**: [Iron's Spells 'n Spellbooks](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks), GeckoLib 4, Minecraft Forge
