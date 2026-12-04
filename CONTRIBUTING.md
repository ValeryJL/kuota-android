# Cómo contribuir a Kuota Android

¡Gracias por colaborar con **Kuota Android**!

## Flujo de trabajo

1. Hacé un fork y creá tu rama desde `dev`:
   ```bash
   git checkout -b feat/mi-mejora dev
   ```
2. Configurá `SUPABASE_URL` y `SUPABASE_ANON_KEY` en `local.properties` (ignorado por Git).
3. Ejecutá los checks antes de abrir el PR:
   ```powershell
   .\gradlew detekt lintDebug testDebugUnitTest assembleDebug
   ```
4. Abrí un Pull Request hacia `dev`. Nunca subas archivos `.jks`, `keystore.local.txt` ni `local.properties`.
