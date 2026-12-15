# Kuota Android

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg?style=flat-square)](./LICENSE)
[![CI/CD Android](https://github.com/ValeryJL/kuota-android/actions/workflows/ci-cd-android.yml/badge.svg)](https://github.com/ValeryJL/kuota-android/actions/workflows/ci-cd-android.yml)
[![Latest Release](https://img.shields.io/github/v/release/ValeryJL/kuota-android?style=flat-square&label=APK%20Release)](https://github.com/ValeryJL/kuota-android/releases/latest)
[![Web App](https://img.shields.io/badge/Web-kuota.valkery.com.ar-10B981?style=flat-square)](https://kuota.valkery.com.ar)

Native Android mobile application built with **Kotlin + Jetpack Compose** and connected in real time to **Supabase** for the **Kuota** personal and shared household finance ecosystem.

🌐 **Web App:** [https://kuota.valkery.com.ar](https://kuota.valkery.com.ar) · 📦 **Download APK:** [Latest Release](https://github.com/ValeryJL/kuota-android/releases/latest)

## Ecosystem Architecture

```mermaid
flowchart LR
  Android["kuota-android (Compose + ViewModel)"] -->|HTTPS / TLS| SB["kuota-supabase (PostgreSQL + RLS)"]
  Android -->|SHA-256 + Cert Check| GH["GitHub Releases OTA"]
  Web["kuota-web (Cloudflare Workers)"] -->|HTTPS / TLS| SB
```

| Repository | Role | Link |
|---|---|---|
| **`kuota-web`** | React + Vite frontend on Cloudflare Workers | [ValeryJL/kuota-web](https://github.com/ValeryJL/kuota-web) |
| **`kuota-supabase`** | PostgreSQL database, RLS policies, and Edge Functions | [ValeryJL/kuota-supabase](https://github.com/ValeryJL/kuota-supabase) |
| **`kuota-android`** | Native Android app (Kotlin + Jetpack Compose) | [ValeryJL/kuota-android](https://github.com/ValeryJL/kuota-android) |

## Features

- **Monthly dashboard:** Projected disposable balance, cards sorted by due date, paid/pending installments, and support for monthly-in-arrears salary calculation.
- **Cards, payments, and salary:** Credit/debit card management with closing rules, installment and fixed expense plans, working-day tracking, bonuses/allowances, and billing by period.
- **Shared spaces:** Space creation, email invitations, and shared income visibility.
- **Security:** `FLAG_SECURE` on release builds, HTTPS-only traffic (`cleartextTrafficPermitted="false"`), R8/ProGuard enabled, and an OTA updater with **SHA-256** checksum and signing certificate verification (`GitHubUpdater`).

## Build and Tests

Configure `SUPABASE_URL` and `SUPABASE_ANON_KEY` in `local.properties` (never committed), or run the debug build without credentials and use **Demo Mode** from `AuthScreen`:

```bash
# macOS / Linux
./gradlew testDebugUnitTest assembleDebug
```

```powershell
# Windows (PowerShell)
.\gradlew.bat testDebugUnitTest assembleDebug
```

## Contributing and Security

- Read [CONTRIBUTING.md](./CONTRIBUTING.md) before opening a Pull Request.
- Report vulnerabilities privately following [SECURITY.md](./SECURITY.md).
- Distributed under the [MIT](./LICENSE) license.
