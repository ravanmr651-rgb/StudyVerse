# StudyVerse

StudyVerse is an Android learning app for NCERT-linked learning, practical simulations and student collaboration.

## v0.4.0

- Premium animated StudyVerse home.
- Email OTP / phone OTP authentication through Supabase Auth, with encrypted refreshable sessions.
- Student profile setup: display name, age, class and unique username.
- Username-based classmate discovery and direct chat.
- Notes Feed for typed notes or handwritten-note photos, with likes, comments and unique view counts.
- Private image storage with signed viewing URLs and row-level access policies.
- Class 9–12 Discovery Lab with 45 starter practical/activity cards, three-stage workflows, interactive controls, graphs and experiment-specific rotatable OpenGL ES 3D scenes.
- AI Doubt Solver / Tutor removed.

## Cloud setup

Use the login screen's Connect StudyVerse cloud option to enter the StudyVerse Supabase Project URL and public publishable/anon key. Then run the database schema at backend/supabase/schema.sql and configure Email OTP and a supported SMS provider for phone OTP. See the full setup guide at docs/BACKEND_SETUP.md.

Never use a Supabase service-role/secret key in the Android app.

## Build

GitHub Actions builds a debug APK on pushes to main and feature/** branches. Download the studyverse-debug-apk artifact from a successful run.

## Scope

The 45 experiment cards are a starter catalogue, not an exhaustive verified list of every NCERT activity in every edition. The 3D scenes are educational interactive simulations, not a replacement for supervised school-lab procedures. Realtime chat, push notifications, moderation tools and a complete edition-wise NCERT experiment audit remain future work.
