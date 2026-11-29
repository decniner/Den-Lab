# Molingo Android MVP Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build an Android Molingo app that plays public YouTube/TikTok videos in official embeds and shows synchronized Japanese learner captions generated from imported subtitle/transcript text.

**Architecture:** A Kotlin/Jetpack Compose app validates video URLs, imports timed SRT/VTT or untimed Japanese text, annotates Japanese locally, and renders an interactive transcript below the official player. Room stores lessons and saved vocabulary; a small JavaScript bridge reports player time to the native UI.

**Tech Stack:** Kotlin, Jetpack Compose, Android WebView with YouTube IFrame API and TikTok Embed Player, Kuromoji IPADIC, kana-to-romaji conversion, Google ML Kit on-device translation, Room, JUnit.

**Spec:** [docs/superpowers/specs/2026-11-29-molingo-design.md](../specs/2026-11-29-molingo-design.md)

## Global Constraints

- Target the connected OPPO A201OP running Android 11 (API 30).
- Keep video playback on YouTube/TikTok official embedded players; do not download, copy, rehost, or scrape content.
- SRT/VTT timestamps drive synchronized highlighting; plain text is an untimed study transcript.
- Japanese readings, romaji, word glosses, and English translation are editable learning aids.
- Use on-device ML Kit translation; do not send transcript text to a cloud AI service.
- Keep platform player controls and attribution visible.

## Review Focus

- Malformed or unsupported video URLs: reject them with a clear message; test host validation.
- Bad or unusual SRT/VTT: preserve valid cues and report invalid/empty content; test multiline cues, tags, timestamps, and malformed blocks.
- Unknown Japanese token readings: retain the original surface text and continue annotating the rest of the cue; test a mixed known/unknown line.
- Translation model unavailable or download fails: keep source text visible and let the learner retry; test through an injected translator failure.
- Embedded player unavailable or time events missing: keep transcript usable without highlighting and show the platform availability error; verify on the OPPO for both providers.

---

### Task 1: Android project shell

**Files:**
- Create: `molingo-android/settings.gradle.kts`
- Create: `molingo-android/build.gradle.kts`
- Create: `molingo-android/gradle/libs.versions.toml`
- Create: `molingo-android/app/build.gradle.kts`
- Create: `molingo-android/app/src/main/AndroidManifest.xml`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/MainActivity.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/ui/theme/MolingoTheme.kt`

**Interfaces:**
- Produces the launchable `com.denlab.molingo` application and a Compose navigation root.
- Requires Android SDK 30 or newer.

- [ ] Check for a JDK 17 runtime; if none exists, stop before installation and ask the user to approve the required build toolchain.
- [ ] Create the Gradle/Compose project and a dark Molingo theme with the current brand colors from the inspected app as visual reference.
- [ ] Add a launch screen with URL entry and navigation shell.
- [ ] Build, install on the connected OPPO, and verify the launch screen.

### Task 2: URL validation and transcript parsing

**Files:**
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/media/VideoUrlParser.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/transcript/CaptionCue.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/transcript/SrtVttParser.kt`
- Test: `molingo-android/app/src/test/java/com/denlab/molingo/media/VideoUrlParserTest.kt`
- Test: `molingo-android/app/src/test/java/com/denlab/molingo/transcript/SrtVttParserTest.kt`

**Interfaces:**
- `VideoUrlParser.parse(raw: String): VideoSource?` returns `VideoSource(provider: VideoProvider, videoId: String)` for supported YouTube/TikTok URLs.
- `SrtVttParser.parse(text: String): List<CaptionCue>` returns `CaptionCue(startMs: Long, endMs: Long, text: String)`.
- Invalid or unsupported input returns a user-readable validation error at the UI boundary.

- [ ] Test standard and short YouTube links, TikTok share links, invalid schemes, malformed URLs, and unrelated hosts.
- [ ] Test SRT/VTT timestamps, multiline cues, HTML tags, blank files, and malformed cue blocks.
- [ ] Implement URL parsing and cue parsing as pure Kotlin components.
- [ ] Run the focused unit tests.

### Task 3: Japanese learner annotation

**Files:**
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/annotation/AnnotatedCue.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/annotation/JapaneseAnnotator.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/annotation/MlKitSentenceTranslator.kt`
- Test: `molingo-android/app/src/test/java/com/denlab/molingo/annotation/JapaneseAnnotatorTest.kt`

**Interfaces:**
- `SentenceTranslator.translate(text: String): suspend Result<String>`.
- `JapaneseAnnotator.annotate(cue: CaptionCue): suspend AnnotatedCue`.
- `AnnotatedToken(surface: String, reading: String, romaji: String, gloss: String?)`; `AnnotatedCue(cue: CaptionCue, tokens: List<AnnotatedToken>, translation: String?)`.

- [ ] Test a known Japanese phrase such as 「夢がある。」 for token surfaces/readings/romaji/glosses, and test that unknown tokens do not discard the cue.
- [ ] Test sentence and single-token translation success/failure using a fake `TextTranslator`.
- [ ] Implement tokenization/readings with Kuromoji IPADIC and kana-to-romaji conversion.
- [ ] Implement Japanese-to-English translation with ML Kit for both full cue translations and isolated token glosses; handle model download/failure without hiding Japanese text.
- [ ] Run the focused unit tests.

### Task 4: Embedded players and playback clock

**Files:**
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/media/EmbedPlayerHtml.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/media/EmbedPlayerWebView.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/media/PlayerClock.kt`
- Test: `molingo-android/app/src/test/java/com/denlab/molingo/media/PlayerClockTest.kt`

**Interfaces:**
- `PlayerClock.activeCueIndex(cues: List<CaptionCue>, timeMs: Long): Int?`.
- Player bridge reports playback state and current time in milliseconds to Compose.
- Embed builder accepts only validated `VideoSource` values.

- [ ] Test active cue selection at cue start, between cues, at cue end, and outside duration.
- [ ] Implement provider-specific official embeds and a constrained JavaScript bridge.
- [ ] Preserve each provider’s required controls and attribution; do not inject custom platform controls.
- [ ] Verify that the current time reaches the native bridge on the OPPO for YouTube and TikTok; if an embed is unavailable in WebView, report it and open the source video externally.

### Task 5: Import and learner lesson screen

**Files:**
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/ui/import/ImportScreen.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/ui/lesson/LessonScreen.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/ui/lesson/CueCard.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/ui/flashcards/FlashcardScreen.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/data/MolingoDatabase.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/data/LessonDao.kt`
- Create: `molingo-android/app/src/main/java/com/denlab/molingo/data/FlashcardDao.kt`
- Test: `molingo-android/app/src/test/java/com/denlab/molingo/ui/lesson/LessonPresentationTest.kt`

**Interfaces:**
- `ImportScreen` receives a validated `VideoSource` and supports SRT/VTT file selection plus plain Japanese text input.
- `LessonScreen` consumes `VideoSource`, `List<AnnotatedCue>`, and `StateFlow<Long>` playback time.
- `FlashcardDao` stores unique saved words with reading, romaji, gloss, and source lesson id.

- [ ] Test that timed text highlights its active cue while plain text has no playback highlight.
- [ ] Implement URL-to-import flow, local transcript correction, and learner caption cards showing reading, romaji, Japanese text, word glosses, and English translation.
- [ ] Implement tap-to-view word detail, local flashcard save, and saved-word review.
- [ ] Run focused UI/data tests and build the debug APK.

### Task 6: End-to-end phone verification

**Files:**
- Modify: `molingo-android/README.md`

- [ ] Install the debug APK on the connected OPPO without uninstalling the existing Molingo app.
- [ ] Verify URL validation, subtitle import, Japanese annotations, playback synchronization, word detail, and flashcard persistence with the sample lesson.
- [ ] Verify graceful behavior when a platform blocks embedding or ML Kit translation is unavailable.
- [ ] Record build/install steps and known platform limitations in the README.
- [ ] Confirm the existing app remains installed and launchable.
