# Unicorn Math (קסם החשבון) – progress

Checklist for building the app step by step. A new session can continue from the first unchecked item.
Rules: small steps; after each step that compiles → commit, push to `main`, check GitHub Actions is green, update this file.

## Milestone 1 – pipeline + unicorn + updater
- [x] Wipe the old HoloWindow project; new clean project (`com.unicornmath.app`), new keystore `app/signing/app.jks`
- [x] GitHub Actions: unit tests + `gradle assembleRelease`, artifact + release `latest` (UnicornMath.apk, "build N" in the name)
- [ ] Delete the old HoloWindow releases (the workflow replaces release `latest` on the first run)
- [x] Unicorn drawn in code on a meadow (blink, mane, jumps, sparkles, tap reactions)
- [x] Self-updater (GitHub API check, dialog, download with progress, installer, unknown-sources help)

## Milestone 2 – learning core
- [x] Fraction math + skills + question generators (multiplication, fractions, word problems) + unit tests
- [x] Adaptive difficulty + spaced repetition + review mixing + unit tests
- [x] Persistent game state (DataStore + JSON)

## Milestone 3 – mini-games
- [ ] Shared question UI: stacked fractions, number pad, hint, feedback, confetti, step-by-step explanations
- [ ] המאפייה הקסומה (fractions bakery)
- [ ] גן החיות של הכפל (multiplication zoo)
- [ ] מרוץ חדי הקרן (times-table race, relaxed mode)
- [ ] חנות הממתקים (word problems)
- [ ] Map of islands (levels from easy to hard)

## Milestone 4 – my unicorn
- [x] Hatching + naming + colors
- [ ] Stars economy, shop (food, accessories, colors, furniture, areas), growth stages + celebrations
- [x] Daily goal, streak, daily gift, "missed you"

## Milestone 5 – parents + polish
- [ ] Parents' area: lock, stats, charts, times-table grid, settings, "בדוק עדכונים"
- [x] Synth sound effects + haptics
- [ ] Background music, Hebrew TTS
- [ ] Adaptive icon, animated splash, final polish
- [ ] README (Hebrew) complete
