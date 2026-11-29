# Molingo Android MVP — Design

**Date:** 2026-11-29  
**Status:** Draft for user approval

## Intent

Build an Android app named Molingo that lets a Japanese learner study from public YouTube and TikTok videos. The video remains hosted and played by its platform; Molingo adds a synchronized, interactive learner transcript.

The reference lesson in the installed app shows a provider player above Japanese text with kana readings, romaji, word glosses, English sentence translation, and a moving active-word highlight. Learners can tap words and save them to flashcards.

## Goals

- Accept a YouTube or TikTok URL and play it through the platform’s official embedded player.
- Import Japanese captions as SRT or VTT, or paste a plain transcript.
- Generate kana readings, romaji, brief word meanings, and English sentence translations from the Japanese text.
- Keep timed captions aligned with playback and highlight the current line and word.
- Let learners tap a word for its gloss and save it locally for review.
- Build and verify the first version on the connected OPPO A201OP running Android 11.

For plain, untimed transcripts, show a study transcript without playback synchronization; timed highlighting requires timestamps from SRT/VTT.

## Non-goals

- Download, copy, rehost, or export creators’ videos.
- Scrape platform pages or undocumented caption endpoints.
- Promise that every pasted URL has captions available to the app.
- Add live audio transcription, cloud AI, accounts, payments, or multi-language support in this first version.

## Approaches

1. **Official player plus transcript import (chosen).** Use YouTube’s IFrame API and TikTok’s Embed Player, and accept SRT/VTT or pasted Japanese text. This keeps playback on the source platform and gives the app text it can annotate. It requires a transcript when platform captions aren’t available through an allowed interface.
2. **Capture and transcribe playback audio.** This could reduce manual input, but adds capture permissions and varies by platform/player, device, and Android version. It is deferred.

YouTube’s official captions download API requires edit permission for the video, and YouTube developer policy prohibits scraping YouTube applications. TikTok’s public Research API includes subtitles but is limited to approved research use. The official YouTube and TikTok embed players expose playback timing, which is sufficient to sync imported timed captions. References: [YouTube captions download](https://developers.google.com/youtube/v3/docs/captions/download), [YouTube developer policies](https://developers.google.com/youtube/terms/developer-policies), [TikTok Research API](https://developers.tiktok.com/doc/about-research-api), [YouTube IFrame API](https://developers.google.com/youtube/iframe_api_reference), [TikTok Embed Player](https://developers.tiktok.com/docs/en/embed-player).

## Implementation design

- Create a new Android project in `molingo-android/` on the `decniner/Den-Lab` repository, using Kotlin and Jetpack Compose. This is an Android-only build and no source for the installed app is present in the workspace or Den-Lab.
- Use a URL entry screen, a transcript import/paste step, and a lesson screen with the embedded player above the learner transcript.
- Parse SRT/VTT timestamps locally. Preserve cue timing and allow correction of imported Japanese text before annotation.
- Use a Japanese tokenizer/reading dictionary for word segmentation and kana readings, convert readings to romaji, and use Google ML Kit’s on-device Japanese-to-English translation for sentence translations and initial word glosses. The translation model is downloaded on demand; Google describes the translation as intended for casual/simple use, so users can edit generated text. No transcript text is sent to a cloud AI service.
- Store imported lesson text and saved vocabulary locally. Keep platform-provided player controls and attribution visible.
- Provide a sample lesson so the caption layout and interactions can be reviewed before importing a video.

## Constraints and risks

- Embedded videos can be unavailable because of privacy settings, region restrictions, age gates, or platform rules.
- Timing and wording depend on the supplied subtitles. Plain text has no exact cue timing.
- Japanese readings, segmentation, word glosses, and machine translations can be wrong; show them as editable learning aids.
- The OPPO runs Android 11 (API 30). The development environment currently has no Java runtime or Gradle; an Android build toolchain will be needed before implementation can be built and installed.

Google’s Android ML Kit translation guide supports Japanese on-device translation and requires downloading the language model before first use. Its models are intended for casual/simple translations. See [ML Kit Android translation](https://developers.google.com/ml-kit/language/translation/android) and [translation limitations](https://developers.google.com/ml-kit/language/translation).

## Calls made for this draft

- Android-only; Kotlin/Compose is the proposed implementation.
- English explanations and translations for Japanese source text.
- On-device annotation and local-only lesson/flashcard storage for the first version.
- No transcript scraping or video downloading.
