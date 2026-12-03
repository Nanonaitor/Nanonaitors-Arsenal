# Nanonaitor's Arsenal 2.0.37 — Minecraft 1.12.2

Covers 2.0.27 to 2.0.37 (since the last CurseForge file, 2.0.26).

## New
- Custom materials: add your own weapon materials in the config (Custom Materials), one line each, up to 8. Each adds every enabled weapon in that material, named after it ("Copper Morning Star"), crafted with your ingredient, with the metal tinted your colour. Restart required.
- Reskillable: with Reskillable installed, Arsenal adds level requirements for its weapons itself. Edit them in Config > Reskillable Requirements or switch them off; a pack's own reskillable.cfg lock for an item always wins.
- The config menu is split into short pages that fit the screen, with readable names: Weapons (a page each), Shields, Enchantments, Looks and Sounds and more. Hover any option for its explanation. Old settings carry over automatically.
- New settings: damage and attack speed for every weapon, and Battering Ram > Break Blocks to turn its block breaking off.
- Enchantment explanations show under each Arsenal enchantment's name on items and books.

## Morning Star
- Tap to hit: a quick click is a normal hit on what you aim at, at any attack cooldown.
- Hold to charge, release to smash where you look, up or down: on the enemy you aim at, on the floor or a wall (a ground slam with dust and a thud), or a weaker blast in open air. The blast grows with the charge and never passes through walls.
- A landed smash throws up debris of the blocks it hit, rolling out to the edge of the blast, and leaves the weapon's star stamped in the ground or wall for a few seconds (Morning Star > starImprint turns the star off; no blocks change).
- Prefer the old smash? Set Morning Star > aimedSmash to false for the classic flat sweep in front of you (taps and wall checks stay).
- A full charge now doubles the smash's damage (it added 40%). Smashes now follow the attack cooldown, so rapid short charges are weaker.
- Right-click works while holding it: chests, doors, levers and villagers can be used, and Ancient Tomes apply. Offhand items such as food are still not used mid-fight.

## Other weapons
- Blade Staff: 1 less damage, and an item in the offhand no longer halves its attack speed.
- Flail: a soft trail follows the head instead of a ring of slashes. Looks and Sounds > Flail Reach Ring (off by default) shows your reach on the ground.
- Scimitars: the shield bash plays in full and is the click's only hit; ordinary swings leave air-slash streaks.
- Battering Ram: normal attacks swing back to front and push like Knockback II at full charge (I otherwise), on top of the enchantment; charge hits use Knockback too. Crashing into a wall it can't break thumps, bounces you back and shakes the camera. Right-clicking a door, chest, villager or other usable thing uses it instead of starting a charge.
- Ball and Chain, new controls: attack throws the ball at once, with no winding up, and holding attack throws it again as soon as it returns. Holding use spins the ball in front of you and needs an empty offhand; each turn charges the next throw for more reach and damage. Spinning still blocks attacks (Ball and Chain > spinBlocks turns that off). The crouch guard is gone, and an item in the offhand no longer slows your throws. Gold now needs its matching armor set to reach full charge a turn sooner, as silver does.
- Ball and Chain: full-charge hits crack armour with a new sound, show the Armor Fracture icon over the target and jolt the camera; smashing a projectile plays the same crack.
- Enchanted Flails and Balls and Chains glint on their 3D parts and chain.
- The iron chain block and item are 3D interlocking links, with a new sprite.

## Fixes
- No more hits through walls: the Blade Staff sweep, Ball and Chain wind-up and throws, Battering Ram charge, Sun-War Bulwark bash and Tartsy dash now need a clear line to each target.
- Arsenal's own hits (flail whirl, ball throws, Morning Star smash, ram charge, bashes, linked claw) now count as attacks for other mods: the Pendant of Wrath's Sinful effect, Critical Strike and other crit enchantments, Charm curses, quest attack tasks and more. A protection mod that blocks attacks also blocks these.
- The free-hand Sun-War Bulwark punch hit at about a fifth of its strength; it now hits at full strength.
- Callable Horses: holding a Flail, Ball and Chain, Morning Star or paired Scimitars no longer stops you calling your horse.
- Other mods being missing, incomplete or a different version no longer stops the game from loading: only the feature that needs them is skipped, with a note in the log.

## Notes
- Replace any older Arsenal jar with this one; restart Minecraft and back up worlds first.
- Use the same version on client and server.
- Custom material IDs become item IDs: keep a material's line once a world uses it.
- The armour-crack sounds are cut from a CC0 recording supplied by Nanonaitor.
