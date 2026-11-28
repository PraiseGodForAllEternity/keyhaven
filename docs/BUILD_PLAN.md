# Keyhaven Build Plan

The step-by-step version of [RESEARCH.md](RESEARCH.md), which covers the why. Each milestone says
what we build, where in the code it goes, and how we know it's done. Milestones are in build order:
measure first, fix the typing feel, then add features.

**Decisions so far:** base = HeliBoard (GPL-3) · GIFs = Klipy · name = Keyhaven ·
app ID = `io.github.praisegodforalleternity.keyhaven` · swipe typing = later.

**Rules for the whole project**
- The keyboard app never gets the `INTERNET` permission. A CI check fails the build if it appears.
- Nothing typed leaves the phone. Learning data stays in app-private storage and is skipped in
  password and incognito fields.
- One branch per milestone, merged into `main` through a pull request.
- Pull HeliBoard's updates into `main` regularly (`git fetch upstream; git merge upstream/main`).
  Keep our changes in our own files where possible so these merges stay painless.

---

## M0: Foundations
Goal: a build on your phone that updates itself.

- [x] Fork, rename to Keyhaven, new app ID so it installs alongside HeliBoard and Gboard.
- [x] GitHub Actions turned on; debug APK builds in the cloud.
- [ ] **Permanent signing key** (you do this part: it's a password-protected secret). Create a
      keystore and add it as repo secrets. Without it, every build has a different signature and
      can't install over the last one.
- [ ] **Release workflow**: pushing a tag like `v0.1.0` builds a signed APK and attaches it to a
      GitHub Release.
- [ ] **No-internet guard**: a CI step that fails if `INTERNET` shows up in the merged manifest.
- [ ] Install **Obtainium** on your phone and point it at the repo's releases.

**Done when:** you tag a release and your phone offers the update by itself.

## M1: Measure (the typing test)
Goal: turn "feels like Gboard" into numbers before changing anything.

- [ ] A **Typing test** screen in Keyhaven settings: shows a phrase and you type it with whatever
      keyboard is active, so the same screen tests Gboard too.
- [ ] Records words per minute, uncorrected errors, backspace count, autocorrect changes and
      autocorrect undos. Stored on the device only, with an export to a file you can share by hand.
- [ ] Phrase set: our own list of everyday sentences (texts, names, slang, typos people actually
      make), so there's no licensing problem.
- [ ] Baseline runs: Gboard, stock HeliBoard, Keyhaven. At least 3 sessions each.

**Done when:** we have baseline numbers for Gboard and for HeliBoard on your phone.

## M2: Feel (match Gboard)
Goal: close the gap you notice in the first 10 seconds.

- [ ] **Sizing**: screenshot Gboard on your phone, measure row height, key gaps and spacebar width,
      and use those as Keyhaven's defaults. Height and width stay adjustable.
      Code: `keyboard/internal/KeyboardParams.java`, `KeyboardBuilder.kt`, layout files.
- [ ] **Haptics**: a short, crisp tick fired on touch-down, adjustable strength.
      Code: `latin/AudioAndHapticFeedbackManager.java`.
- [ ] **Spacebar**: bigger hit area, forgiving lower edge, and touches between the letter row and
      the spacebar lean toward space. Code: key detection and the `ProximityInfo` setup.
- [ ] **Speed**: key highlight and popup show instantly; check for dropped frames while typing fast.
- [ ] **Autocorrect undo**: HeliBoard already undoes an autocorrect when you press backspace
      (`revertCommit` in `latin/inputlogic/InputLogic.java`). Make it the default and test it.
- [ ] **Coding layout** (quick win): a layout with Tab, Esc, Ctrl, arrows, brackets and a symbol
      row. HeliBoard supports custom layouts (see `layouts.md`), so this is mostly layout files.

**Done when:** your typing test numbers on Keyhaven match or beat stock HeliBoard, and the gap to
Gboard is smaller.

## M3: Accuracy
Goal: fewer wrong words. This is the hardest milestone.

- [ ] **Learn your touch pattern**: when you accept a word, record where each tap landed relative
      to the key's center. Over time, shift each key's "sweet spot" toward where you actually hit
      it. HeliBoard already passes per-key sweet spots to its typing engine
      (`keyboard/internal/TouchPositionCorrection.java`, `com/android/inputmethod/keyboard/ProximityInfo.java`),
      so we feed our learned values into that path. Includes a reset button, and skips password and
      incognito fields.
- [ ] **Hidden hit-area boost**: a mild, capped boost for the next letter the dictionary expects.
- [ ] **Autocorrect tuning**: adjust how confident the keyboard must be before it changes a word,
      checked against M1's numbers.
- [ ] **Stretch goal**: an on-device AI word model (small transformer, llama.cpp style) trained only
      on public text. Big job: prototype it separately before committing to it.

**Done when:** the wrong-word rate in the typing test is close to Gboard's.

## M4: Themes
Goal: the "fully customizable" look.

- [ ] Extend the theme system (`latin/common/Colors.kt`, `keyboard/KeyboardTheme.kt`,
      `settings/screens/ColorsScreen.kt`): key shape and corner radius, borders, shadows, key
      spacing, fonts, gradient or image backgrounds, and colors for individual keys.
- [ ] A theme editor with a live keyboard preview.
- [ ] Import and export themes as files, so you can share them.
- [ ] Several built-in themes, including a Gboard-like default.

**Done when:** you can recreate any keyboard look you like from inside the app.

## M5: GIF add-on (Klipy)
Goal: Gboard-style GIFs without the keyboard ever going online.

- [ ] **New add-on app** (its own Gradle module, ID `…keyhaven.gifs`). It's the only part with
      `INTERNET`. It calls Klipy's search, trending and categories, using an API key you enter in
      its settings, so no key is shipped in the code.
- [ ] **Locked-down link between the two apps**: the add-on only accepts requests from Keyhaven,
      checked by Keyhaven's signing certificate. It receives only the GIF search words and returns
      results plus the GIF files. Note: F-Droid normally signs each app with its own key, which
      would break a "same signer" check. Pinning Keyhaven's certificate fingerprint avoids that
      problem; decide when we get here.
- [ ] **GIF tab** in the emoji panel (`keyboard/emoji/`): search bar, Recent, Trending and
      category chips, and a scrolling grid. Long-press to save a favorite, stored locally.
- [ ] **Insert**: tapping a GIF drops it into the chat using the existing
      `RichInputConnection.commitContent`. If the app doesn't accept images, the keyboard copies the
      link instead and says so.
- [ ] Without the add-on installed, the GIF tab shows a "Get the GIF add-on" button.

**Done when:** you search, tap and send a GIF in WhatsApp, Messages and Discord from inside the
keyboard, and Keyhaven's permission list still shows no internet access.

## M6: Extras
- [ ] Swipe typing: check the license on FUTO Swipe's model weights, and HeliBoard's open gesture
      data project, for a fully open option.
- [ ] Emoji: search, skin tones, recents (HeliBoard has most of this; check and polish).
- [ ] Clipboard: history that clears itself after a set time.
- [ ] Languages: confirm the ones you use most have good dictionaries.

## M7: F-Droid release
- [ ] Update the `fastlane/metadata` text and screenshots for Keyhaven.
- [ ] Make sure the build uses no closed-source parts (the optional gesture library stays
      user-supplied, as in HeliBoard).
- [ ] Reproducible builds (optional, but lets people verify the APK matches the code).
- [ ] Open a merge request to F-Droid's `fdroiddata` repo on GitLab, once for Keyhaven and once
      for the GIF add-on (which will carry the "NonFreeNet" label because Klipy isn't open source).
      Review can take weeks; Obtainium covers you meanwhile.

**Done when:** Keyhaven installs from F-Droid.

---

## Next three steps
1. You: create the signing key and add the repo secrets (I'll walk you through it).
2. Me: release workflow plus the no-internet CI guard.
3. Me: the typing test screen (M1), then you run your baselines with Gboard.
