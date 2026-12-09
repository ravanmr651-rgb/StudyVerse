# Backend and production completion checklist

## Already usable offline on one device
- Student display profile
- Persistent SQLite notes, bookmarking, search, deletion and Android share-sheet export
- Local study groups and persistent local chat history
- Class/subject/chapter navigation with sample syllabus data
- AI Tutor HTTP client for an explicitly configured HTTPS proxy
- Interactive Ohm's law, solar-system and pendulum simulations

## Requires service setup and integration
1. Create a Supabase project and apply backend/supabase/schema.sql.
2. Add Supabase Auth sign-up/sign-in and student profile onboarding.
3. Implement Android remote repository + secure session handling for notes, groups, group membership, direct messages and saved notes.
4. Add Storage buckets and upload rules for note PDFs/images and chat attachments.
5. Add push notifications (FCM) and moderation/reporting tools.
6. Deploy a protected AI proxy described in backend/ai-proxy/README.md and configure its HTTPS URL in Tutor.
7. Replace sample curriculum lists with the actual board, class and textbook catalog.
8. Extend the existing OpenGL ES 3D solar-system scene with more science models (for example atoms, anatomy and optics), then test it on low/mid/high-end devices.

Do not place Supabase service-role keys or model-provider secrets in the APK. Use Android client-safe public configuration and enforce access with Auth + database/storage row-level security.

## Release gate
Before calling this production-ready, test multi-account sync on two physical devices, offline/online conflict handling, permissions, attachment upload/download, notification delivery, AI quota/error handling, and accessibility/performance.
