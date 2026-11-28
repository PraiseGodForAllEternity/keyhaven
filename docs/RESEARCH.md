# Keyhaven: Research

The background and reasoning behind Keyhaven. The step-by-step plan is in [BUILD_PLAN.md](BUILD_PLAN.md).

Goal: an Android keyboard that types as fast and accurately as Gboard, with Gboard-style GIFs,
deep themes, emoji, many languages and a coding layout. The typing part has no internet access
at all. Hosted on GitHub, released on F-Droid. Built mainly for personal use.

---

## Part 1: Why Gboard feels fast and others feel sloppy

Most "this keyboard makes me type wrong" problems come from the parts you can't see, not from
how the keys look.

### 1. Keys aren't hard rectangles (the spatial model)
Gboard doesn't ask "which rectangle did the finger land in?" It gives every key a probability
based on how far the touch is from that key's center (a Gaussian, or bell-curve, model). A touch
on the border between E and R counts as "probably E, maybe R", and the decision is left to the
language model.
- Source: Google Research, "Spatial model personalization in Gboard" (Sivek & Riley, 2022).

### 2. It learns where *your* thumbs actually land
Gboard shifts each key's center to where you personally tend to hit it (for example, if you
always hit P a bit to the left). Google measured small but significant gains in both typing speed
and accuracy from this. It's cheap to build and it all stays on the phone.

### 3. Touch and language decide together (the decoder)
The spatial score and the language-model score are combined to choose the word. That's why
"hwllo" becomes "hello": W and E are neighbors, and "hello" is a likely word. A weak language
model is the main reason open-source keyboards feel worse.
- Gboard reportedly moved its autocorrect to an on-device Gemini Nano model in 2025.
- HeliBoard (AOSP-based) uses older dictionary/n-gram methods: decent, but users report more
  wrong corrections.
- FUTO uses a small (~42M-parameter) on-device transformer model, which shows a modern model
  can run offline. FUTO's code license restricts reuse, though, so we can't copy it.

### 4. Hidden hit-area resizing
Some keyboards quietly enlarge the touch area of the letter the language model expects next.
After "kno", W gets a bigger target. iOS is documented as doing this. It's unconfirmed for Gboard.
Risk: if it's too aggressive, unusual words become impossible to type. Use a mild, capped version.

### 5. The spacebar
User reports single out bad spacebar handling, like a space being read as "B", as a top
frustration. FUTO wins praise for this. The spacebar needs a generous hit area, a forgiving bottom
edge, and its own rules for touches that land between the space bar and the letter row.

### 6. Haptics and feel
Studies (Purdue/Microsoft) found that a vibration on each keypress increased typing speed and
reduced errors. Use a short, crisp tick that fires on touch-down, not on release, and make it
adjustable.

### 7. Size and speed
Bigger keys are faster (Sears et al.). Gboard's defaults are a good balance. Rather than guessing,
we measure Gboard on your own phone (row height, key gaps, spacebar width) and match it, then make
height and width adjustable.

### 8. Low latency, and easy undo
- Keys should light up and the letter appear immediately. No dropped frames.
- Backspace right after an autocorrect should undo the correction, as Gboard does. This one habit
  makes aggressive autocorrect feel safe.

### How we'll know it's as good as Gboard
We'll build a **typing test screen** into the keyboard: standard test phrases, with WPM and error
rate logged on the device only. You run it with Gboard and with ours on the same phone, and every
change gets measured against Gboard's numbers.

---

## Part 2: What to build on

| Option | License | Strengths | Weaknesses |
|---|---|---|---|
| **HeliBoard** (recommended) | GPL-3 | Mature AOSP typing engine with spatial correction, many languages, emoji, no internet permission | Plainer themes; glide typing needs a separately loaded closed library |
| FlorisBoard | Apache 2.0 | Excellent theme engine, modern code | Autocorrect less proven |
| FUTO | Source-available, restrictive | Best offline autocorrect | Can't freely fork or redistribute |

**Recommendation: fork HeliBoard.** Typing accuracy is your main complaint and the hardest part to
build. Themes are much easier to add on top. GPL-3 means the project stays open source, which F-Droid
wants anyway.

---

## Part 3: Gboard-style GIFs, done privately

- **The Tenor API was shut down on June 30, 2026.** Gboard still has Tenor internally, but
  third-party apps can't use it. Options: **Klipy** or **Giphy** (both need an API key).
- **How it works for you:** tap GIF, see a search bar and a trending grid, type a search, tap a GIF,
  and it drops straight into the chat. That's Android's rich-content API (`commitContent`), the same
  thing Gboard uses. If an app doesn't support it, the keyboard falls back to copying the link.
- **Privacy split:**
  - Keyboard app: **no INTERNET permission**, ever.
  - "GIF add-on" app: has internet access and only ever receives the search words you typed into the
    GIF box. It downloads the GIF and hands the file back to the keyboard.
  - Optional: recents and favorites stored locally.
- On F-Droid, the add-on will carry the "NonFreeNet" label (it uses a non-free online service).
  That's expected and fine. You enter your own API key in settings, so no key is shipped in the code.

---

## Part 4: Phases

**Phase 0: Setup**
- Fork HeliBoard to your GitHub, rename it (new app name and ID), keep the GPL license.
- GitHub Actions builds the APK in the cloud, so no Android Studio is needed to start. Your PC has
  only Java 8; local builds would need JDK 17+ and Android Studio, which is optional.
- Install builds on your phone from GitHub Releases (manually, or via Obtainium for auto-updates).

**Phase 1: Feel (match Gboard)**
- Typing test screen and on-device metrics.
- Measure your Gboard layout and match the key sizes and gaps.
- Haptics on touch-down, instant key popups, spacebar tuning, backspace-undoes-autocorrect.

**Phase 2: Accuracy**
- Personalized key centers (learn where you hit).
- Mild hidden hit-area resizing.
- Tune autocorrect confidence; later, test a small on-device transformer model (llama.cpp style)
  trained only on public data.

**Phase 3: GIF add-on**
- Klipy or Giphy search, trending, categories, recents, favorites, rich-content insert.

**Phase 4: Themes**
- Full theme editor: colors, key shapes and corner radius, borders, fonts, background image or
  gradient, per-key colors, import and export themes as files.

**Phase 5: Extras**
- Coding layout: Tab, Esc, Ctrl, Alt, arrows, brackets, a symbol row, and long-press for `` ` ~ | \ ``.
- Emoji search and skin tones, clipboard history (local, auto-expiring), more languages.
- Password and incognito fields: no learning, no history.
- Glide typing: check whether the FUTO Swipe model weights' license allows use.

**Phase 6: F-Droid**
- Fastlane metadata (description, screenshots), tagged releases, a clean build with no
  proprietary libraries.
- Submit a merge request to F-Droid's `fdroiddata` repository on GitLab. Their review can take
  weeks, so Obtainium from GitHub covers you meanwhile.
- Optional: reproducible builds, so anyone can verify that the APK matches the source.

---

## Decisions made (2026-11-28)
1. Base: **HeliBoard**.
2. GIF provider: **Klipy**.
3. App name: **Keyhaven**.
4. Swipe/glide typing: **later** (tap typing first).
