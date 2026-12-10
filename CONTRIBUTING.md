# Cómo contribuir a Kuota Android

¡Gracias por colaborar con **Kuota Android**!

## Desarrollo rápido sin Supabase (Modo Demo)

No necesitás configurar credenciales reales de Supabase para probar cambios de UI o lógica:

- Compilá e instalá el APK debug (`assembleDebug`) y en la pantalla inicial tocá **"Entrar en Modo Demo"** para usar datos de ejemplo locales.
- Si además querés conectar tu propio Supabase, recién ahí configurá `SUPABASE_URL` y `SUPABASE_ANON_KEY` en `local.properties` (ignorado por Git).

## Flujo de trabajo

1. Hacé un fork y creá tu rama desde `dev`:
   ```bash
   git checkout -b feat/mi-mejora dev
   ```
2. Ejecutá los checks antes de abrir el PR:
   ```powershell
   .\gradlew detekt lintDebug testDebugUnitTest assembleDebug
   ```
3. Abrí un Pull Request hacia `dev`. Nunca subas archivos `.jks`, `keystore.local.txt` ni `local.properties`.
