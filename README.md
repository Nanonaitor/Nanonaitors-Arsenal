# Nanonaitor's Arsenal

A Forge 1.12.2 weapon mod focused on specialized weapons with distinct combat
roles, counters, and active abilities rather than interchangeable damage tiers.

The current 1.12.2 release is `2.0.0` for Forge 14.23.5.2860.

This branch contains the Minecraft 1.12.2 port. The repository's default
`main` branch contains the Minecraft 26.1.2 release.

## Weapon families

- Sun-War Bulwark
- Tartsy Shield
- Morning star
- Scimitar
- Flail
- Paired claws
- Battering ram
- Ball and chain
- Blade Staff

## Implemented mechanics

### Sun-War Bulwark

An extremely durable two-handed fortress shield that requires an empty offhand. While
ready it passively reduces non-void damage by 15%. Active guarding works from
all directions and completely stops direct melee, projectiles, magic, and
explosions, but not falling, fire, lava, drowning, starvation, suffocation, or
similar environmental hazards. Movement is reduced by 40% while carried and
75% while guarding. Its extremely slow 0.25-speed strikes deal
`1 + total armor points` damage. Attacking while guarding performs a
server-authoritative four-block-radius bash with armor-scaled damage, strong
knockback, and a 3-second cooldown. Blocked attacks and successful bash
targets consume durability. Normal strikes and bashes scale with the vanilla
attack-cooldown meter.

### Morning Stars

Morning Stars are slower and hit harder than equivalent tier swords. Fully charged 
confirmed hits build Armor Fracture, reducing the target's vanilla armor attribute
20% per level. Wood caps at 40%, stone and gold at 60%, iron at 80%, and diamond at 
100%. The effect lasts 30 seconds on mobs and 10 seconds on players.

### Scimitars

Fast weapons with a large hooked profile. Ordinary tiers inflict Weakness I for 10 
seconds; higher tiers inflict Weakness II and III respectively.

### Claws

Paired weapons that automatically equip a hidden linked claw in an empty
offhand. Hold left-click to auto-attack with the main claw and right-click to
auto-attack with the linked claw on its independent cooldown. Manual attacks
remain available, but only completely charged paired attacks pierce normal
damage invulnerability frames. Both hands share a four-tick minimum between
confirmed piercing hits against the same target for each player. Both claws share
durability and enchantments, and paired strikes use reduced knockback. There is
no guaranteed fourth-hit critical or banked critical counter.

A real offhand item is allowed, but it disables every paired Claw ability until
the offhand is empty again. Linked Claws are deleted immediately if they become 
dropped world entities.

### Flails

Flails are wide-area crowd-control weapons. Hold left-click while aiming anywhere 
to create a full four-block attack sphere every 25 ticks; no primary target is required. 
Every visible, non-allied enemy receives a complete weapon hit. Block breaking is
disabled while spinning. Range is measured between entity hitboxes so elevated,
lowered, tall, and special entities are detected. 

Flails have 0.8 attack speed. A standalone horizontal swing animation shows
an opaque tier-colored ball and repeated iron links orbiting four blocks around
the wielder.

### Battering Rams

Battering Rams are extremely slow, two-handed charge weapons. 
Hold left-click with an empty offhand to rush forward, strike each enemy once per 
uninterrupted charge, and smash a 3x3 face at body level without drilling into the floor. 

Wood breaks soft soil; stone and gold add crafted plank blocks; 
iron adds logs and cobblestone derivatives; 
diamond adds ordinary stone derivatives. 

Gold has Stone-level breaking but a
faster 1.0 attack speed. Each non-wood recipe uses a full material block for its
spike. 

Each enemy hit or block broken consumes one durability.
Charging continuously builds exhaustion, with additional exhaustion for each block or
enemy struck, and cannot start or continue at three visible hunger icons or
less.

### Balls and Chains

Attack throws the ball along your aim, hitting everything in its path on the way
out and again on the way back. Attack again just as it returns to throw it farther:
4, then 8, then 12 blocks. Too early is a miss, and holding attack keeps throwing
at 4 blocks. Solid blocks stop the ball.

With an empty offhand, hold use to spin the ball in front of you. Each turn hits for
half damage and charges the next throw: 100%/150%/200% damage, with more reach and
knockback. Silver and Gold reach full charge a turn sooner with their matching
RLCraft armor set. Only these charges add damage, and one throw spends them. Spinning
also blocks attacks (`ballAndChain.spinBlocks`).

A full-charge throw pierces armor by tier and permanently reduces a mob's armor by at
least two points (or 10%, whichever is greater); players receive ten seconds of
tier-scaled Armor Fracture instead.

## Enchanting

Every Arsenal weapon is damageable, reports the Forge `sword` tool class, and
accepts normal sword enchantments through enchanting tables and enchanted books.
This includes Sharpness, Smite, Bane of Arthropods, Knockback, Fire Aspect,
Looting, Unbreaking, and Mending. Sweeping Edge is restricted to Scimitars.
Modded enchantments that target ordinary swords can use the same compatibility path.

## Optional RLCraft material integration

The mod remains fully standalone. When their source mods and ingredients are
present, all six weapon families also gain Silver, Bronze, Steel, Umbrium,
Dragonbone, Flamed/Iced/Electric Dragonbone, Desert/Jungle Myrmex, Desert/Jungle
Myrmex Stinger, Living, and Sentient tiers. Missing tiers are hidden from the
creative tab and JEI and do not register recipes.

- Silver deals +2 damage to undead.
- Myrmex weapons deal +4 damage to non-arthropods and Death Worms; Stinger
  variants also inflict Poison III for 10 seconds.
- Dragon-blooded weapons retain their fire, ice, or chain-lightning identity,
  knockback, and opposed-dragon bonus damage. Chain lightning triggers at most
  once per attack tick during multi-target attacks.
- Umbrium uses iron-class combat stats with higher enchantability.
- Living weapons gain evolution points only from parasite kills and evolve into
  the corresponding Sentient weapon at SRP's configured health threshold.
  Enchantments, NBT/quality data, and proportional durability are preserved.

Living attacks always apply their family specialty. Sentient attacks apply the
level-II version and retain SRP's normal chance to mark their wielder as Prey:

- Morning Stars inflict Corrosion; Claws inflict Bleeding.
- Flails inflict Immalleable.
- Scimitars guarantee Weakness II/III, extending their existing identity.
- Battering Rams grant Rage I/II while held and cleanse that Rage when unequipped.
- Balls and Chains ignore SRP damage adaptation and inflict Debar I/II against
  parasites only.

## Build

Use Java 8 and the supplied Gradle wrapper:

```powershell
.\gradlew.bat clean build
```

Release JARs are created under `build/libs/`.

## License

Copyright 2026 Nanonaitor. See [LICENSE.md](LICENSE.md).
