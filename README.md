# StudyVerse

StudyVerse is an Android-first student learning app built with Kotlin and Jetpack Compose.

## Implemented in this branch

- First-launch learner profile (display name and class), saved locally.
- Offline-first SQLite storage for study notes, groups and messages.
- Notes: create, search, save/bookmark, delete and share through Android's share sheet, with author attribution.
- Library: class 9–12 selector, subject filters and chapter-to-notes navigation.
- Community: create study groups and use persistent local group/direct-chat conversations.
- AI Tutor: configurable HTTPS proxy client using an OpenAI-compatible chat-completions response format. No private API key is embedded in the APK.
- Science Lab: adjustable Ohm's law circuit, a touch-rotatable OpenGL ES 3D solar system and a pendulum with a calculated time period.
- Custom StudyVerse vector launcher icon.
- GitHub Actions debug APK workflow.

## Build

Open in Android Studio with JDK 17 and Android SDK 35. The Actions workflow also builds an app-debug.apk and uploads it as studyverse-debug-apk.

## Important scope and backend setup

This branch is a functional **single-device/offline MVP**, not yet a production multi-user service. Local groups and chat are not synced to other phones. Chapter lists are sample curriculum mappings, not a complete official textbook database. The solar-system experience renders 3D sphere geometry through OpenGL ES 2.0; circuit and pendulum experiments are interactive 2D simulations. Additional 3D science models remain to be built.

A Supabase schema and row-level-security policies are provided in backend/supabase/schema.sql for profiles, published notes, study groups, group membership, messages, bookmarks and direct messages. The Android app still needs a Supabase project URL/anon key, authentication flow and repository sync implementation before cross-device community features can go live.

For AI answers, configure the Tutor screen with an HTTPS backend endpoint that accepts:
- POST JSON body containing model and messages
- OpenAI-compatible response JSON at choices[0].message.content

Keep provider secrets on that server. Do not put a private model API key in the Android app.

Package: com.studyverse.app

Branch: feature/studyverse-complete-mvp
