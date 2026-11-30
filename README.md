# FlexBee

An offline, privacy-first fork of [Keybee Keyboard](https://github.com/KeybeeKeyboard/KB-androidApplication) — the hexagonal Android keyboard — that adds a touch-based autocorrect engine inspired by the original *"type badly, get it right"* promise of early Fleksy Keyboard.
This project is basically the work of a person that really **loves** the idea of Keybee, but cannot daily-drive it without some key-features of classic keyboards like Fleksy, Gboard or SwiftKey.
No code from these keyboards was cloned or reverse-engineered. It's a legit, original implementation guided by the feeling of such commercial keyboards.

> Unofficial personal fork. Not affiliated with the Keybee Keyboard project, with Fleksy or any other commercial keyboard.
> The hexagonal layout is the **Keybee Keyboard** layout, designed by Marco Papalia (see [About the layout](#about-the-keybee-keyboard-layout)).

---

## What this fork adds

| Feature | What it does |
|---|---|
| **Touch-based autocorrect** | Decodes *where* you touched, not just which key fired. Each word is scored against the dictionary by how close your touches were to each key of the hexagonal layout, combined with word frequency. Typos made by hitting a neighbouring key are fixed when you press space, period or enter. |
| **Accents and apostrophes** | `perche → perché`, `piu → più`, `lamico → l'amico`, `dellacqua → dell'acqua`, `dont → don't`. Words with the same keys win when they are clearly more common; real words you typed are never replaced by a different word. |
| **Undo with backspace** | Backspace right after a correction restores what you typed, and the keyboard learns from it. |
| **Learning** | Accepted corrections, undone corrections and tapped suggestions adjust per-language word weights. Unknown words you keep using are added to your personal dictionary. |
| **Personal dictionary** | Per language (currently supported: EN, IT, ES, DE; same as original KeyBee): add, edit, search and delete words; reset learning; delete all typing data. |
| **Working suggestion bar** | Up to three candidates from the decoder while typing (restored and re-activated function from original KeyBee source code). |
| **Clipboard actions** | Cut · Select all · Paste · Copy on the four half-hexagon keys of the top row. |
| **Language key** | Tapping the bottom-left key cycles through the keyboard languages (long press still opens the settings). |
| **No telemetry** | Firebase and OneSignal removed: the app has no `INTERNET` permission. Everything you write and save is between you and God |

Autocorrect and suggestions are **off by default**: enable *Settings → Text suggestion* and *Autocorrect*.

---

## Privacy

**Offline by construction.** The final APK requests only `VIBRATE` (plus an internal AndroidX permission). Without `INTERNET`, Android itself prevents the app from opening any network connection. Links in the settings (website, GitHub) open in your browser.

**What is stored, and where**

| Data | Location | Notes |
|---|---|---|
| Personal words and learned weights, per language | `shared_prefs/kbleksy_user_words.xml` in the app's private storage | Excluded from cloud backup. No sentences, word order, timestamps or app names are stored. |
| Keyboard settings | `shared_prefs/Keybee.xml` (original file) | Same as upstream. |
| Touch positions, current word, pending learning signals | Memory only | Discarded at the end of each word or when the keyboard closes. |

Nothing is collected in password, e-mail, URL or number fields, and nothing is learned in fields that ask keyboards not to learn (for example incognito tabs, `IME_FLAG_NO_PERSONALIZED_LEARNING`).

**Deleting your data**: *Settings → Personal dictionary* lets you delete single words (their learned weight is removed too), reset the learning of one language, or **delete all typing data** for every language. Uninstalling the app removes everything.

> Debug builds are *debuggable*: anyone with USB-debugging access to the phone can read the app's files through `adb run-as`. Use a release build for daily use.

---

## How the autocorrect works

```
touch ──► TouchTrail (exact point per letter, screen coordinates)
                │
end of word ──► AutoCorrector ──► LanguageModel (active language)
                                     ├─ WordDictionary   base dictionary (~99k words, assets)
                                     ├─ WordDictionary   personal dictionary
                                     ├─ ElisionRules     prefixes such as "l'",  "dell'", "c'" (assets)
                                     ├─ LearnedWeights   per-word adjustments learned from you
                                     └─► TouchDecoder    priority ruleset
                                           1. same keys   accents, apostrophes, elisions, personal words
                                           2. known word  if you typed a real word, keep it
                                           3. neighbours  geometry of the touches + frequency
```

- The engine is plain Java in `app/src/main/java/.../feature/autocorrect/`. The decoding logic has no Android dependencies and is covered by unit tests.
- Every weight and threshold lives in one file, `EngineWeights.java`, so tuning never touches the logic.
- `KeyboardService` only calls the engine at a few existing points (touch down, key click, separator, backspace, suggestion tap, input start and finish).

---

## Install (debug APK)

1. Build the APK (see below) or download it from a release.
2. `adb install -r app/build/outputs/apk/debug/app-debug.apk`
3. Open the app, enable the keyboard in Android's input settings and select it.
4. In the app settings, enable **Text suggestion** and **Autocorrect**.

## Build from source

Requirements: Android SDK 34 and **JDK 21**. Gradle 8.11 does not run on newer JDKs, including the JDK 25 bundled with recent Android Studio versions. Point Android Studio's *Gradle JDK* to a JDK 21.

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # engine unit tests
```

**Signing quirk inherited from upstream**: `app/build.gradle` loads `keystore.properties` from the project root and applies the release signing configuration in `defaultConfig`. Provide a `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) or remove `signingConfig signingConfigs.releare_config` from `defaultConfig` in your local copy.

### Regenerating the dictionaries

The dictionaries in `app/src/main/assets/dictionary/` are generated from [wordfreq](https://github.com/rspeer/wordfreq) by `tools/build_dictionary.py` (100,000 most frequent words per language, frequencies in Zipf scale, English loanwords down-weighted in the other languages). See `tools/README.md`.

---

## Repository layout

| Path | Content |
|---|---|
| `app/src/main/java/.../feature/autocorrect/` | autocorrect engine |
| `app/src/main/java/.../feature/clipboard/` | clipboard actions |
| `app/src/main/java/.../activity/PersonalDictionaryActivity.java` | personal dictionary screen |
| `app/src/main/assets/dictionary/` | base dictionaries + `NOTICE` (data license) |
| `app/src/main/assets/elisions/` | elision rules per language |
| `app/src/test/java/.../feature/autocorrect/` | unit tests |
| `tools/` | dictionary generator |

### Branches

| Branch | Purpose |
|---|---|
| `main` | mirror of upstream `main`, never committed to |
| `clipboard-actions`, `autocorrect`, `bugfixing` | one feature or fix each, based on upstream `main`; they merge cleanly in any combination and can be proposed upstream independently |
| `development` | integration of all features plus fork-only changes (telemetry removal); daily builds come from here |

---

## License and credits

- **Code**: Apache License 2.0 (`LICENSE`), like the upstream project. Please also read the original author's `NOTICE.txt`.
- **Dictionaries**: derived from [wordfreq](https://github.com/rspeer/wordfreq) by Robyn Speer, licensed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The derived files are distributed under the same license. See `app/src/main/assets/dictionary/NOTICE`.
- **Keybee Keyboard** and its hexagonal layout: Marco Papalia and the Keybee Keyboard contributors.

### About the Keybee Keyboard layout

From the original project: the layout is designed to maximise the efficiency of typing and swiping with one finger, and rests on three pillars (patent documentation WO2014111963A3 and EP2946267A2, now expired):

1. Hexagonal key structure: each key is connected to **six** other keys.
2. The space key **must** be in the centre of the layout.
3. The most frequent bi-grams, tri-grams and n-grams are linked between the keys.

This fork does not change the layout.
