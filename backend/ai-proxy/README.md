# AI Tutor proxy contract

The Android client sends an HTTPS POST to the endpoint configured in the Tutor tab.

Request body:
- model: studyverse-tutor
- messages: OpenAI-style role/content message array

Expected success response:
- choices[0].message.content: tutor explanation text

Implement the endpoint on a trusted server, not in the APK. The server should authenticate the student, enforce request quotas, apply age-appropriate safety rules, protect provider credentials in server-side environment variables, and reject oversized prompts. Return a useful HTTP error code and message on failure.

The Android app does not contain or store a model-provider API key. The user must supply the HTTPS proxy endpoint after the server is deployed.
