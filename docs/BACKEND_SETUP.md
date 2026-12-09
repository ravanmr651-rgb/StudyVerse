# StudyVerse cloud setup (v0.3.0)

The Android app works in Demo Mode without cloud credentials. Demo Mode keeps the profile, notes and sample room messages on the device; it does not authenticate users, discover real students or deliver messages across phones.

## 1. Create a Supabase project

1. Create a Supabase project.
2. Open **Project Settings → API** and copy the Project URL and public anon/publishable key.
3. Add these values to the GitHub repository as Actions secrets:
   - `STUDYVERSE_SUPABASE_URL`
   - `STUDYVERSE_SUPABASE_ANON_KEY`
4. Run `backend/supabase/schema.sql` in the Supabase SQL Editor.

The public anon key is designed for client use; never put a service-role key in the Android app. Keep Row Level Security enabled.

## 2. Configure authentication

In **Authentication → Providers**, enable Email and Phone as required.

- Email OTP: configure the email provider/template and set the desired OTP expiry/rate limits.
- Phone OTP: configure an SMS provider (for example, a supported provider in Supabase Auth) and verify the sender configuration.

A phone number or email cannot complete sign-in until the matching provider is enabled and configured. The UI sends a one-time code and verifies it; passwords are not stored by StudyVerse.

## 3. Build with cloud config

For local Gradle builds use either environment variables or Gradle project properties:

```properties
STUDYVERSE_SUPABASE_URL=https://YOUR_PROJECT.supabase.co
STUDYVERSE_SUPABASE_ANON_KEY=YOUR_PUBLIC_ANON_KEY
```

Do not commit local `local.properties`, private credentials or service-role keys. For GitHub Actions, add the two secrets above and map them into the workflow environment for the Gradle build step.

## 4. Friends and chat

After authentication, students create a profile with a unique username. The directory searches usernames and direct messages are restricted to accepted friend pairs by database policy. The current app refreshes a conversation when opening or sending a message; realtime subscriptions and push notifications are not included yet.

## 5. Science Lab scope

The initial build includes 45 practical/activity cards across Classes 9–12, with chapter context, objective, materials, procedure, observation and safety notes. The cards are based on NCERT topic/practical themes; they are not yet a verified exhaustive inventory of every activity in every textbook/manual edition. Each card includes a rotatable animated 3D workbench and an interactive simulation control. The workbench is a common illustrative scene; experiment-specific apparatus physics, measurement precision and teacher-reviewed procedures need further development and validation.
