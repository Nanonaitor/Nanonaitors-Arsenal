# Nanonaitor's Arsenal 2.0.32 — Minecraft 1.12.2

Covers 2.0.27 to 2.0.32 (since the last CurseForge file, 2.0.26).

## New
- Custom materials: add your own weapon materials in the config (Custom Materials), one line each, up to 8. Each adds every enabled weapon in that material, named after it ("Copper Morning Star"), crafted with your ingredient, with the metal tinted your colour. Restart required.
- Reskillable: with Reskillable installed, Arsenal adds level requirements for its weapons itself. Edit them in Config > Reskillable Requirements or switch them off; a pack's own reskillable.cfg lock for an item always wins.
- The config is split into a titled section per weapon, plus general and Enchantments sections; hover any option for its explanation. Old settings carry over automatically.
- Enchantment explanations show under each Arsenal enchantment's name on items and books.

## Morning Star
- Tap to hit: a quick click is a normal hit on what you aim at, at any attack cooldown.
- Hold to charge, release to smash where you look, up or down: on the enemy you aim at, on the floor or a wall (a ground slam with dust and a thud), or a weaker blast in open air. The blast grows with the charge and never passes through walls.
- While charging, a cracked ring marks where the smash will land and how wide it is.
- Prefer the old smash? Set Morning Star > aimedSmash to false for the classic flat sweep in front of you (taps and wall checks stay). landingMarker turns the ring off.
- Right-click works while holding it: chests, doors, levers and villagers can be used, and Ancient Tomes apply. Offhand items such as food are still not used mid-fight.

## Other weapons
- Scimitars: the shield bash plays in full and is the click's only hit; ordinary swings leave air-slash streaks.
- Battering Ram: normal attacks swing back to front and push like Knockback II at full charge (I otherwise), on top of the enchantment; charge hits use Knockback too. Crashing into a wall it can't break thumps, bounces you back and shakes the camera. Right-clicking a door, chest, villager or other usable thing uses it instead of starting a charge.
- Ball and Chain: full-charge hits crack armour with a new sound, show the Armor Fracture icon over the target and jolt the camera; smashing a projectile plays the same crack. Holding use to spin faster keeps the spin and charge instead of restarting. Shorter tooltip.
- Enchanted Flails and Balls and Chains glint on their 3D parts and chain.
- The iron chain block and item are 3D interlocking links, with a new sprite.

## Fixes
- No more hits through walls: the Blade Staff sweep, Ball and Chain wind-up and throws, Battering Ram charge, Sun-War Bulwark bash and Tartsy dash now need a clear line to each target.
- Arsenal's own hits (flail whirl, ball throws, Morning Star smash, ram charge, bashes, linked claw) now count as attacks for other mods: the Pendant of Wrath's Sinful effect, Critical Strike and other crit enchantments, Charm curses, quest attack tasks and more. A protection mod that blocks attacks also blocks these.
- The free-hand Sun-War Bulwark punch hit at about a fifth of its strength; it now hits at full strength.
- Callable Horses: holding a Flail, Ball and Chain, Morning Star or paired Scimitars no longer stops you calling your horse.

## Notes
- Replace any older Arsenal jar with this one; restart Minecraft and back up worlds first.
- Use the same version on client and server.
- Custom material IDs become item IDs: keep a material's line once a world uses it.
- The armour-crack sounds are cut from a CC0 recording supplied by Nanonaitor.
