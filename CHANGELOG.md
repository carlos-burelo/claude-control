# Changelog

Todos los cambios relevantes de este proyecto se documentan en este archivo.

El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto usa
[Versionado Semántico](https://semver.org/lang/es/).

## [1.0.0] - 2026-12-20

Primera versión pública.

### Añadido

- **App del teléfono (compañera, Kotlin):**
  - Inicio de sesión OAuth PKCE en Chrome Custom Tabs con callback local en `127.0.0.1`.
  - Sesión cifrada con AES-256-GCM + Android Keystore y renovación automática del refresh token
    rotado.
  - Consulta de consumo (`/api/oauth/usage`) y plan (`/api/oauth/profile`).
  - Sincronización con el reloj mediante Wear Data Layer (`DataItem /claude_usage` y mensajes
    `/request_usage`).
  - Refresco en segundo plano con WorkManager (~30 min) y servicio para peticiones del reloj con
    la app cerrada.
  - Pantalla de consumo con sesión de 5 h, límite semanal, desglose por superficie y cierre de
    sesión.
- **App del reloj (Flutter + Kotlin):**
  - Pantalla principal con anillo animado, tres páginas (Sesión, Semanal, Desglose) y navegación
    con bisel giratorio háptico.
  - Tile de Wear OS estilo Samsung Health, dibujado a 432×432 con la misma estética que la app.
  - Pantalla de cuenta, caché local y estados sin conexión / sin sesión / sesión caducada.
  - Recepción de datos con la app cerrada (`UsageWearListenerService`).
- **Repositorio:**
  - Documentación de arquitectura, instalación, seguridad y contribución.
  - Capturas, banner, diagrama de arquitectura y demo animada.
  - Scripts `install-watch.ps1` e `install-phone.ps1`.
  - Plantillas de issues/PR y flujo de integración continua (GitHub Actions).
