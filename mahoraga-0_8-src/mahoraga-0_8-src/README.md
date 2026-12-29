# Mahoraga (Forge 1.7.10) - first version

**Not yet compiled or tested in game.** Please send me the build log or crash report if something fails.

## Build
Easiest: put this folder in a GitHub repository, open Actions > build, download `mahoraga-jar`.
(The `.github` folder is hidden on some systems; make sure it is uploaded.)

On your PC: install JDK 17, JDK 8 and Gradle 8.5, then run `gradle build`. The jar is in `build/libs`
(use the one WITHOUT `-dev`). Put it in `.minecraft/mods` with Forge 10.13.4.1614.

## Play
Get the Ten Shadows Talisman (creative: Combat tab) and right-click while standing on open ground.
Test damage and adaptation in **survival**: creative players take no damage.
Keys can be changed in Options > Controls > Mahoraga. Hold X for 1 second to desummon.
Settings: `config/mahoraga.cfg`.

## Included
Original GLB geometry with 17 jointed parts, 14 s summoning, desummoning, all attacks, blocking,
World Slash, adaptation, 900 HP bar, HUD, third-person lock, target lock, combo counter.

## Simplified or missing
- The model has no separate fingers, so no finger animation.
- Sounds are vanilla ones (no custom growls or breathing).
- HUD icons are text boxes, not textures. No Mahoraga death icon or category icons.
- The player's collision box stays player-sized, although the model is about 3.3 blocks tall.
- Arms of the normal player do not rise during the summon.
- Turning lags as a whole body plus head and torso.
- Camera does not emphasise the wheel during adaptation.
- "Thrown object" is an instant hit with a trail, not a flying block.
- Combo finisher is a 25% damage bonus.
- Desummoning keeps your current position. Your health, inventory, armor and XP are never changed.
- Dying as Mahoraga returns you to normal form and resets adaptations.

## 0.4 (not compiled or tested yet)
- 900 HP, all attack damage halved (World Slash 150).
- Settings moved to `config/mahoraga-0.4.cfg`, so old values are not reused.
- Run: hold Left Shift (2x, 2.5 damage on collision). Fast walk: hold Left Alt (1.5x). High jump: 2.75x.
- World Slash travels in 0.25 s, ignores armour and blocking, and hits each target once.

## 0.5 (not compiled with Forge yet)
- Normal adaptation: +5% per hit, 70% max (then 95% resistance). Special uses 0-8: one at 70%, then one every 14 further hits.
- Unsummon: progress to 0%, every special -1. Death: everything reset.
- Keys: J Infernal Fist, K Seismic Impact, L Devastating Charge, N panel mode, M panel corner.
- Talisman: only at the Ten Shadows Altar (9x9), found in shrines in newly generated overworld chunks.

## 0.6 (not compiled with Forge yet)
- A full bar (70%) only makes its ability available. Modes: physical, sword, maximum adaptation (TAB or 2).
- Using an ability: +1 use (max 8) and that bar returns to 0%. J, K, L removed.
- Keys in maximum mode: F fire, R explosion, V strength, G vitality, Z reflection, B transmutation, C charge, T breathing, H survival.
- Buffs: the wheel spins, stops dead, and the name and effect appear.

## 0.7 (not compiled with Forge yet)
- Normal adaptation: +5% per hit, max 50%. Resistance equals the percentage.
- World Slash: golden burst, wind swirl, glints, black and white impact frames and a wide white crescent. Its hit area is now 5 blocks wide.
- New summoning: chant, converging threads, cocoon of light, eight blades, title. Still 14 s.
- Infernal Fist, Seismic Impact and Devastating Charge: new animations, effects and higher damage/range.
- Maximum adaptation (in the mode and 20 s after using an ability): +35% damage, 30% damage reduction, 4x regeneration, +20% speed.
- Song while transformed; wheel sound on completed adaptation and new ability use.
- Settings are now in `config/mahoraga-0.7.cfg` (volumes, impact frames, boosts). Old 0.4 settings are not read.

## 0.8
- Fixed: grey screen covering the summoning (effects left GL lighting enabled).
- Healing: 2 HP per second (was 3); 5 in maximum adaptation (was 12).
- Settings are now in `config/mahoraga-0.8.cfg`.
