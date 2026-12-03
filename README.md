# ChatConnect online discovery — build-check source

This private repository contains an allowlisted, sanitized Android source snapshot for a technical CI compile check. It excludes the app's real Firebase configuration, signing keys, keystores, credentials, personal data, and build outputs.

GitHub Actions creates a dummy Firebase configuration only inside its ephemeral runner for the Google Services Gradle plugin, then deletes it. The workflow compiles a debug variant; it does not create or publish a distributable APK. The dummy project cannot provide working authentication, Firestore, online search, or live service. CI success is not evidence of a functional online app.

Backend rules and deployment must be independently reviewed and verified before real online use. This workflow does not change Firebase.
