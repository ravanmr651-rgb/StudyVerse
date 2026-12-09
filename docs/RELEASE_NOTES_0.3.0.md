# StudyVerse v0.3.0 — redesign notes

- Replaced the first-run experience with a new dark, animated sign-in and onboarding flow.
- Added email OTP and SMS OTP integration points through Supabase Auth.
- Added profile setup fields for display name, age, class and unique username.
- Added username-based student search, friend creation and direct-message screens.
- Removed the AI Doubt Solver / Tutor screen.
- Added a 45-card starter practical catalogue across Classes 9–12, including materials, steps, observations and safety notes.
- Added a rotatable OpenGL ES 3D workbench and animated experiment control panels.
- Switched the launcher icon to the image supplied by the project owner.
- Moved age to a private row-level-secured profile table; phone/email remain with Supabase Auth.

Cloud authentication and cross-device chat require Supabase project configuration. The 45 cards are a starter catalogue, not a complete edition-by-edition audit of all NCERT practicals.
