# kuota-android

App Android nativa en **Kotlin + Jetpack Compose + Material 3** para **Kuota**, conectada a Supabase.

## GitHub Secrets requeridos para APK/AAB firmada
- `ANDROID_KEYSTORE_BASE64`: Keystore `.jks` codificado en Base64.
- `ANDROID_KEYSTORE_PASSWORD`: Contraseña del keystore.
- `ANDROID_KEY_ALIAS`: Alias de la clave de firma.
- `ANDROID_KEY_PASSWORD`: Contraseña del alias.
- `SUPABASE_URL` y `SUPABASE_ANON_KEY`: Credenciales públicas de Supabase.

## Seguridad ISO 27001
- `allowBackup="false"` y `data_extraction_rules.xml` excluyendo preferencias/bases locales.
- `cleartextTrafficPermitted="false"` (solo HTTPS).
- `FLAG_SECURE` en builds de `release` y ProGuard/R8 eliminando logs.
