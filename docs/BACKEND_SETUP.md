# StudyVerse v0.4.0 — cloud setup

## What is new in this build

- Premium updated home experience and a redesigned three-stage Discovery Lab.
- Experiment-aware OpenGL ES workbench scenes for circuits, optics, chemistry, titration, pendulum, cells, molecules, waves, measurement and mechanics.
- Notes Feed: write notes or attach a photo of handwritten notes, browse classmate posts, like, comment and see unique student views.
- Supabase email OTP and phone OTP sign-in, student profile onboarding, encrypted refreshable sessions and sign-out.
- Username directory and friend direct messages remain available after cloud setup.

## Connect the StudyVerse cloud project

The app has an in-app setup screen on the login page:

1. Create or select a dedicated StudyVerse Supabase project. Do not use an unrelated project's credentials.
2. Copy its Project URL and public publishable key from Project Settings → API Keys. The legacy anon JWT key is also supported.
3. Open StudyVerse login and choose Connect StudyVerse cloud. Paste the URL and public key. This is stored on the device.
4. In the Supabase SQL Editor, run the full backend/supabase/schema.sql file. For an existing StudyVerse database, you can run backend/supabase/migrations/20261210_studyverse_social_notes.sql after your earlier schema.
5. In Project Settings → API → Data API, confirm that the public schema is exposed. The SQL grants the required authenticated privileges, but the schema must also be available through the Data API.
6. In Authentication → Providers, enable Email OTP and configure the email template to include the one-time token ({{ .Token }}). Enable Phone OTP and configure an SMS provider before phone login can work.

The Android app only accepts a public publishable/anon key. Never paste a service-role or secret key into the app. Keep RLS enabled.

## How login works

- Students enter an email address or phone number and receive an OTP.
- Supabase verifies the OTP and returns an access token plus refresh token.
- Tokens are encrypted using Android Keystore AES-GCM and refreshed at app startup.
- The student then sets display name, age, class and a unique username.
- Sign out calls Supabase logout and clears the local encrypted session.

Email OTP is passwordless email verification, not Google OAuth. Phone OTP needs an SMS provider configured in Supabase.

## Notes Feed and photo access

- Notes are text posts, image posts, or a combination.
- Note images are compressed on-device and limited to 5 MB.
- Images are uploaded to a private studyverse-notes bucket. Authenticated students receive signed links to view them.
- Likes are unique per student/post pair. Comments are stored with the author's profile. Views are counted once per signed-in student per post, not on every refresh.
- RLS policies ensure each student can only create likes, comments and views as their own account, and upload/delete photos only in their own Storage folder.

## Science Lab

The Discovery Lab groups practicals by class and subject. Each experiment has Build, Experiment and Observe phases, an apparatus checklist, procedure, adjustable experiment controls, a live graph and an experiment-specific rotatable OpenGL ES 3D workbench scene.

The catalogue currently contains 45 starter practical/activity cards mapped to NCERT topics and senior-secondary practical themes. It is not yet an edition-by-edition verified exhaustive inventory of every experiment in all NCERT books/manuals. The 3D models and controls are interactive educational simulations, not validated digital twins of full physical apparatus. Students must follow teacher instructions for physical experiments.

## Build

GitHub Actions builds the APK on pushes to feature/**. Download the studyverse-debug-apk artifact from the successful run.
