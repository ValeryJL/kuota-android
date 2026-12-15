# Contributing to Kuota Android

Thank you for contributing to **Kuota Android**!

## Quick Development Without Supabase (Demo Mode)

You do not need real Supabase credentials to test UI or business-logic changes:

1. Build and install the debug APK (`./gradlew assembleDebug` on macOS/Linux or `.\gradlew.bat assembleDebug` on Windows).
2. On the initial `AuthScreen`, tap **"Probar en modo Demo"** to explore the app with local sample data (end-user UI copy remains in Spanish).
3. If you want to connect your own Supabase project, set `SUPABASE_URL` and `SUPABASE_ANON_KEY` in `local.properties` (ignored by Git).

## Workflow

1. Fork the repository and create a branch from `dev`:
   ```bash
   git checkout -b feat/my-improvement dev
   ```
2. Run all checks locally using the Gradle Wrapper before opening a Pull Request:
   ```bash
   # macOS / Linux
   ./gradlew detekt lintDebug testDebugUnitTest assembleDebug
   ```
   ```powershell
   # Windows (PowerShell)
   .\gradlew.bat detekt lintDebug testDebugUnitTest assembleDebug
   ```
3. Open a Pull Request targeting `dev` (or `main` when promoting validated changes). Both `dev` and `main` run the full CI suite (Detekt, Android Lint, unit tests, and Trivy vulnerability scan) on pushes and pull requests; `main` requires an approving review before merge, and signed APK/AAB releases are built only on `v*` tags.
4. Never commit `.jks` files, `keystore.local.txt`, or `local.properties`.
