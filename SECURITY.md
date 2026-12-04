# Política de Seguridad (`SECURITY.md`)

**Kuota Android** implementa controles alineados con **IRAM-ISO/IEC 27001 / 27002 / 27701**:
- `FLAG_SECURE` activo en builds `release`.
- Tráfico exclusivamente HTTPS (`cleartextTrafficPermitted="false"`).
- Verificación **SHA-256** (`checksums.sha256`) y de certificado de firma en actualizaciones OTA (`GitHubUpdater`).
- Ofuscación y minimización R8/ProGuard.

Para reportar vulnerabilidades de forma privada, usá **GitHub Security Advisories** en este repositorio.
