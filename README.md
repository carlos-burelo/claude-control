<p align="center">
  <img src="docs/images/banner.png" alt="Claude Control: tu consumo de Claude en tu Galaxy Watch" width="100%">
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licencia-MIT-D97757?style=flat-square" alt="Licencia MIT"></a>
  <img src="https://img.shields.io/badge/reloj-Flutter%203.50+-02569B?style=flat-square&logo=flutter&logoColor=white" alt="Flutter">
  <img src="https://img.shields.io/badge/tel%C3%A9fono-Kotlin%202.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Wear%20OS-3%2B-4285F4?style=flat-square&logo=wearos&logoColor=white" alt="Wear OS">
</p>

<h3 align="center">Tu consumo de Claude en el Galaxy Watch, sin puente y sin tokens en el reloj.</h3>

<p align="center">
  App compañera para Android + app para Wear OS con bisel giratorio y un Tile estilo Samsung Health.
  La sesión OAuth vive cifrada en el teléfono; el reloj solo recibe porcentajes por Wear Data Layer.
</p>

---

## Vista rápida

<p align="center">
  <img src="docs/images/demo.gif" alt="Demo: Sesión, Semanal, Desglose, Tile y Cuenta" width="330">
</p>

<table align="center">
  <tr>
    <td align="center"><img src="docs/images/watch-sesion.png" width="190" alt="Sesión 5 h"><br><sub><b>Sesión · 5 h</b></sub></td>
    <td align="center"><img src="docs/images/watch-semanal.png" width="190" alt="Semanal"><br><sub><b>Semanal</b></sub></td>
    <td align="center"><img src="docs/images/watch-desglose.png" width="190" alt="Desglose semanal"><br><sub><b>Desglose semanal</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/watch-tile.png" width="190" alt="Tile Uso Claude"><br><sub><b>Tile estilo Health</b></sub></td>
    <td align="center"><img src="docs/images/watch-cuenta.png" width="190" alt="Cuenta"><br><sub><b>Cuenta</b></sub></td>
    <td align="center"><img src="docs/images/phone-dashboard.png" width="190" alt="App del teléfono"><br><sub><b>App del teléfono</b></sub></td>
  </tr>
</table>

## Características

- **Reloj sin credenciales:** no guarda tokens, no declara permiso de internet y no habla con
  Anthropic. Solo recibe un JSON con porcentajes, plan y fechas.
- **Login desde el teléfono con OAuth PKCE** en Chrome Custom Tabs; la sesión se guarda cifrada
  con AES-256-GCM + Android Keystore y se renueva sola (refresh token rotado).
- **Sincronización con Wear Data Layer:** DataItem `/claude_usage` del teléfono al reloj y mensaje
  `/request_usage` para pedir actualización al instante. WorkManager refresca en segundo plano.
- **Bisel giratorio** en el Galaxy Watch 6 Classic: cada muesca cambia de página con vibración;
  también se navega deslizando el dedo.
- **Tile «Uso Claude»** en el carrusel de tarjetas, con la misma estética que la app: anillo con
  degradado, resplandor cálido, tipografía serif y cuenta atrás.
- **A prueba de desconexiones:** caché local en el reloj, avisos ámbar si los datos tienen más de
  45 minutos y pantallas claras para «Conecta tu teléfono» o «Sesión caducada».

## Arquitectura

<p align="center">
  <img src="docs/images/architecture.svg" alt="Arquitectura: teléfono, Wear Data Layer y reloj" width="100%">
</p>

- **Teléfono (`phone/`, Kotlin):** `data` (OAuth, API de Claude, sesión cifrada, repositorio),
  `wear` (Data Layer, servicio de peticiones, WorkManager) y `ui` (pantalla de consumo).
- **Reloj (`watch/`, Flutter + Kotlin):** `core` (modelos, formatos, tema, caché, puente con
  Android), `features/usage` y `features/account` (controlador + pantallas), `widgets` (anillo y
  páginas). En Android: puente de bisel, Wear Data Layer, Tile y receptor en segundo plano.

Detalles completos (contrato del payload, flujo OAuth, ciclo de tokens, Tile y decisiones de
diseño) en **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**.

## Instalación rápida

Requisitos: Flutter 3.50+, JDK 17+, Android SDK (`adb`) y un teléfono Android emparejado con tu
reloj Wear OS. **Compila ambas apps desde el mismo PC** para que compartan firma (Wear Data Layer
lo exige).

```powershell
# Empareja el reloj (Ajustes → Depuración inalámbrica)
adb mdns services
adb pair 192.168.100.61:PUERTO_DE_EMPAREJAMIENTO CODIGO

# Compila e instala (detecta reloj y teléfono automáticamente)
pwsh -File scripts\install-watch.ps1 -Build
pwsh -File scripts\install-phone.ps1 -Build
```

1. Abre **Uso Claude** en el teléfono → **Iniciar sesión con Claude** → autoriza en el navegador.
2. El reloj recibe el consumo automáticamente.
3. Añade el Tile en el reloj: desliza a la izquierda hasta **+ Añadir tarjetas** → **Uso Claude**
   → **doble toque** en la vista previa.

Guía completa (compilación manual, adb USB/inalámbrico, verificación y problemas frecuentes) en
**[docs/SETUP.md](docs/SETUP.md)**.

## Uso

- **Bisel giratorio o deslizar:** Sesión · 5 h → Semanal → Desglose semanal. La app abre en
  Semanal si la sesión de 5 h está inactiva.
- **Tocar la esfera:** pide sincronización al teléfono («Al día» o «Sin conexión con el teléfono»).
- **Mantener pulsada la esfera:** Cuenta (plan, última sincronización y caducidad de la sesión).
- **Colores del anillo:** coral (normal), ámbar (≥ 75 %) y rojo (≥ 90 %).
- **Punto ámbar + «Datos de hace X»:** sin sincronización reciente o teléfono desconectado; se
  mantiene la última caché.
- **Tile:** muestra el % semanal, el reinicio y la sesión; se actualiza aunque la app del reloj esté
  cerrada y abre la app al tocarlo.

## Documentación

| Documento | Contenido |
| --- | --- |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Componentes, flujo OAuth, contrato de Wear Data Layer, Tile, decisiones de diseño y limitaciones. |
| [docs/SETUP.md](docs/SETUP.md) | Entorno, compilación, emparejamiento adb, instalación y depuración. |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Cómo contribuir, reglas de arquitectura, estilo y pruebas. |
| [SECURITY.md](SECURITY.md) | Modelo de seguridad y reporte privado de vulnerabilidades. |
| [CHANGELOG.md](CHANGELOG.md) | Historial de versiones. |

## Seguridad y privacidad

- Tokens de Claude solo en el teléfono, cifrados con el Android Keystore; nunca se envían al reloj.
- El reloj solo recibe porcentajes, plan, umbrales y fechas de reinicio; su caché no tiene
  credenciales.
- OAuth con PKCE S256 + `state`, callback en `127.0.0.1` y cierre automático del servidor local.
- Sin servidores propios ni telemetría: solo `claude.ai`, `platform.claude.com` y
  `api.anthropic.com`.
- La sesión es independiente de Claude Code en el PC; puedes revocarla desde la app o en
  <https://claude.ai/settings/claude-code>.

## Desarrollo

```powershell
cd watch;  flutter analyze; flutter test; flutter build apk --release --target-platform android-arm
cd phone;  .\gradlew.bat assembleRelease
```

> Proyecto personal, no oficial y sin relación con Anthropic. Usa endpoints internos de Claude Code
> y el flujo OAuth de su cliente público; pueden cambiar sin aviso.

## Licencia

[MIT](LICENSE).
