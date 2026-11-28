# CurseForge upload — Forge 1.20.1 v0.1.11

## Upload settings

| Field | Value |
| --- | --- |
| File | `nanonaitors-arsenal-1.20.1-0.1.11.jar` from `build/libs` |
| Display name | Nanonaitor's Arsenal - 1.20.1 - 0.1.11 |
| Release type | Release |
| Minecraft version | 1.20.1 only |
| Mod loader | Forge only |
| Java version | Java 17 |
| Environment | Client and server |
| Minimum Forge | 47.4.18 |
| Required external mods | None beyond Forge |
| Changelog format | Markdown |

## Ready-to-paste changelog

### Nanonaitor's Arsenal 0.1.11 — Minecraft 1.20.1

Requires Minecraft Java 1.20.1, Forge 47.4.18 or newer 47.x, and Java 17.
Install Arsenal on both client and server for multiplayer.

#### Morning Star

- Tap to hit: releasing within a quarter second is a normal hit on what you aim at, scaled by your attack cooldown like a vanilla swing. You no longer have to wait for a full cooldown before charging.
- Hold attack to charge a smash that lands where you look, up or down: on an enemy, the ground or a wall. Aimed into open air, it is smaller and weaker.
- Each charge quarter adds +10% damage and a bigger blast (up to 3 blocks, more with Luna). The blast doesn't pass through blocks.
- While you charge, a marker shows where the smash will land and how big the blast is: orange, turning red and pulsing at full charge, fainter in open air.
- A ground or wall slam kicks up dust from the block with a heavy thud.
- Full charge still applies Armor Fracture and a 20% Stun chance.
- Prefer the old smash? Set Morning Star > aimedSmash to false for the classic flat sweep in front of you (taps and wall checks stay). landingMarker turns the ring off.

#### Fixes

- Ball and Chain wind-up and throw hits, Battering Ram charges, Sun-War Bulwark bashes and Tartsy dashes no longer hit through walls.
- Arsenal's special hits now count as attacks for other mods: protection mods (claims, safe zones) can block them, and mods that force critical hits work on them.
- The Battering Ram no longer charges when you right-click a chest, door, bed, crafting table, villager or other usable thing; it uses it instead. Press again to charge.
- The Blade Staff's splash no longer hits through walls: you need to see the enemy you strike, and the splash only reaches enemies with no solid block between them and it.
- Bountiful Baubles' Pendant of Wrath (and other mods that react to player hits the same way) now works with Arsenal's special hits: Ball and Chain throws, Battering Ram charges, linked claw strikes, Flail whirls, Morning Star smashes, Scimitar bashes and off-hand strikes, Sun-War Bulwark punches and bashes, and Tartsy dashes. Damage is unchanged.
- With a shield or Defender in your offhand and an Arsenal weapon in your main hand, right-clicking chests, doors, villagers and other blocks or mobs uses them again. Right-clicking anything else still raises the shield.
- A free-hand Sun-War Bulwark punch keeps the full strength it was swung with.

#### Contributed by Flankrat

Thank you, Flankrat, for these additions!

- Loot: plain swords and axes in chests and other loot can become a same-tier Arsenal weapon (25% by default), keeping their enchantments and wear. Named or customized loot is never swapped. Set with `worldEquipment.lootIntegration` and `lootReplacementChance`.
- Heavy weapon recipes: the Silver, Bronze, Steel, Umbrium, Dragonbone, Myrmex and Living Battering Ram and Ball and Chain now use their own material's block instead of an iron block, so they no longer clash with the iron recipes.
- Recycling: Silver, Bronze, Steel and Umbrium weapons smelt back into ingots or nuggets, and the Blade Staff now smelts back in every tier.
- JEI: hides Linked Claws, switched-off weapons, tiers whose material no installed mod provides, and books of disabled enchantments.
- Talents: supported as a level-requirement mod (its Attack skill), alongside JustLevelingFork. Machines and deployers are never level-locked.
- Mo' Bends: Arsenal's weapon poses (scimitar guard, ram carry, staff, Ball and Chain guard) now show with Mo' Bends installed.
- RLCombat: a lone off-hand Scimitar no longer hits twice per right-click.
- Fungal Infection: Spore counts as a parasite mod: its mobs evolve Living weapons, Living Morning Stars and Claws add Spore's Corrosion and Hemorrhage, and a Symbiotic Core turns diamond weapons into Living ones. Set with `compatibility.parasiteMods`.

#### Updating

Replace the previous Arsenal JAR and restart Minecraft. Do not keep multiple Arsenal versions installed. Multiplayer clients and servers must use the same version.
