# StudyVerse

StudyVerse is an Android learning space with a premium animated UI, NCERT-linked learning library, practical simulations, notes and student community features.

## Current build

- Android Kotlin + Jetpack Compose; min SDK 24.
- Animated sign-in/onboarding UI for email OTP and phone OTP (Supabase Auth required).
- Student profile: name, age, class and unique username.
- Username-based student search and direct chat (Supabase configuration required).
- Offline Demo Mode for exploring the app without a backend.
- Science Lab with 45 practical/activity cards across Classes 9–12, interactive controls and a rotatable animated OpenGL ES workbench.
- Local notes and sample study-room chat.
- AI Doubt Solver / Tutor screen removed.

## Build

GitHub Actions builds the debug APK on pushes to `main` and `feature/**` branches. Open the Actions run and download the `studyverse-debug-apk` artifact.

## Cloud configuration

See [backend setup](docs/BACKEND_SETUP.md). Do not commit secrets or a Supabase service-role key.

## Scope note

The initial 45 experiment cards are a chapter-linked starter catalogue, not a fully audited exhaustive list of every NCERT experiment or school practical for every book edition. The shared 3D workbench and controls are educational simulations, not a substitute for supervised lab procedures. Production rollout still needs curriculum audit, device testing, realtime messaging/push, moderation and accessibility review.
