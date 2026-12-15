# Security Policy (`SECURITY.md`)

**Kuota Android** implements security controls aligned with **IRAM-ISO/IEC 27001 / 27002 / 27701**:

- `FLAG_SECURE` enabled on `release` builds.
- HTTPS-only network traffic (`cleartextTrafficPermitted="false"`).
- **SHA-256** checksum (`checksums.sha256`) and signing certificate verification for OTA updates (`GitHubUpdater`).
- R8/ProGuard code shrinking and obfuscation.

## Reporting a Vulnerability

To report a security vulnerability privately, please use **GitHub Security Advisories** (*Security → Advisories → Report a vulnerability*) in this repository rather than opening a public issue.
