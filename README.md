# Kuota Android

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg?style=flat-square)](./LICENSE)
[![Web App](https://img.shields.io/badge/Web-kuota.valkery.com.ar-10B981?style=flat-square)](https://kuota.valkery.com.ar)

Aplicación móvil nativa para Android desarrollada en **Kotlin + Jetpack Compose** conectada en tiempo real con **Supabase** para el ecosistema **Kuota**.

🌐 **Versión Web:** [https://kuota.valkery.com.ar](https://kuota.valkery.com.ar)

## Ecosistema Kuota

| Repositorio | Rol | Enlace |
|---|---|---|
| **`kuota-web`** | Frontend React + Vite en Cloudflare Workers | [ValeryJL/kuota-web](https://github.com/ValeryJL/kuota-web) |
| **`kuota-supabase`** | Base de datos PostgreSQL, RLS y Edge Functions | [ValeryJL/kuota-supabase](https://github.com/ValeryJL/kuota-supabase) |
| **`kuota-android`** | App nativa Android (Kotlin + Jetpack Compose) | [ValeryJL/kuota-android](https://github.com/ValeryJL/kuota-android) |

## Características

- **Dashboard mensual:** Disponible proyectado, tarjetas ordenadas por vencimiento, cuotas pagadas/pendientes y soporte para sueldo mensual a mes vencido.
- **Tarjetas, Pagos y Sueldo:** Gestión de tarjetas con reglas de cierre, planes en cuotas o fijos, carga de días hábiles, adicionales y facturación por período.
- **Espacios compartidos:** Creación de espacios, invitaciones por email y lectura de ingresos compartidos.
- **Seguridad:** `FLAG_SECURE` en builds release, tráfico exclusivamente HTTPS (`cleartextTrafficPermitted="false"`), R8/ProGuard activo y actualizador OTA con verificación **SHA-256** y de certificado de firma (`GitHubUpdater`).

## Compilación y tests

Configurar `SUPABASE_URL` y `SUPABASE_ANON_KEY` en `local.properties` (sin commitear):

```powershell
.\gradlew testDebugUnitTest assembleDebug
```

## Licencia

Distribuido bajo licencia [MIT](./LICENSE).
