# Arquitectura

![Arquitectura de Claude Control](images/architecture.svg)

Claude Control separa deliberadamente **quién posee la sesión de Claude** (el teléfono) de **quién
muestra el consumo** (el reloj). El reloj no habla con Anthropic, no necesita internet propio y no
guarda credenciales.

---

## 1. Componentes

### 1.1 App del teléfono (`phone/`)

Kotlin + Gradle, `applicationId = dev.claudecontrol.claude_usage` (compartido con el reloj para
Wear Data Layer).

| Componente | Archivo | Responsabilidad |
| --- | --- | --- |
| `MainActivity` | `MainActivity.kt` | Lifecycle, Custom Tabs, estado de la UI, coordinación de login y sincronización. |
| `HomeScreen` + `HomeUiState` + `HomeActions` | `ui/HomeScreen.kt` | Render declarativo de la pantalla a partir del estado; no conoce la red ni el almacenamiento. |
| `ClaudeApi` | `data/ClaudeApi.kt` | Cliente HTTP de OAuth y consumo; PKCE; parseo de plan. |
| `LoginSession` | `data/LoginSession.kt` | Servidor local en `127.0.0.1:54545-54547` para recibir el callback OAuth. |
| `SecureSessionStore` | `data/SecureSessionStore.kt` | Sesión cifrada con AES-256-GCM y clave del Android Keystore. |
| `UsageNormalizer` | `data/UsageNormalizer.kt` | Convierte la respuesta cruda de Claude en `UsageSnapshot`. |
| `UsageRepository` | `data/UsageRepository.kt` | Única fuente de verdad: sesión, refresco de tokens, caché de 20 s, sync y publicación. |
| `WearDataLayer` | `wear/WearDataLayer.kt` | Publica el DataItem `/claude_usage`. |
| `WearRequestService` | `wear/WearRequestService.kt` | Atiende `/request_usage` del reloj aunque la app esté cerrada. |
| `SyncWorker` | `wear/SyncWorker.kt` | Refresco periódico con WorkManager (~30 min). |

Dependencias entre capas: `ui → MainActivity → data → wear`. `HomeScreen` solo depende de modelos
y del tema; `ClaudeApi` no conoce Android UI ni preferencias.

### 1.2 App del reloj (`watch/`)

Flutter 3.50 (Dart 3.14) + Kotlin para lo específico de Wear OS.

| Componente | Archivo | Responsabilidad |
| --- | --- | --- |
| `UsageController` | `features/usage/usage_controller.dart` | Máquina de estados: carga inicial, caché, peticiones al teléfono, flash de estado, expiración de ventanas. |
| `UsageScreen` | `features/usage/usage_screen.dart` | Layout de 203.2 unidades, `PageView`, bisel, gestos, pantalla de cuenta. |
| `PhoneRequiredView` | `features/usage/widgets/phone_required_view.dart` | Estado sin datos / sesión caducada. |
| `RingView`, `DecorRing`, `LoadingRing` | `widgets/usage_ring.dart` | Anillo animado con degradado, resplandor y estados de carga. |
| `StatPage`, `BreakdownPage` | `widgets/usage_pages.dart` | Páginas Sesión / Semanal / Desglose. |
| `AccountScreen` | `features/account/account_screen.dart` | Plan, última sincronización y caducidad de la sesión. |
| `UsageCacheStore` | `core/usage_cache.dart` | Caché local del último payload válido. |
| `PlatformBridge` | `core/platform_bridge.dart` | Canal `MethodChannel('claude_control/platform')` con Android. |
| `MainActivity` | `android/.../MainActivity.kt` | Bisel (rotary encoder) → Dart; métodos `getLatestWearPayload` y `requestPhoneSync`. |
| `WearDataBridge` | `android/.../WearDataBridge.kt` | DataClient/NodeClient/MessageClient encapsulados; lee DataItems y envía peticiones. |
| `UsageTileService` + `TileArt` | `android/.../UsageTileService.kt`, `TileArt.kt` | Tile de Wear OS dibujado con Canvas y servido como PNG inline. |
| `UsageWearListenerService` | `android/.../UsageWearListenerService.kt` | Recibe DataItems con la app cerrada, actualiza la caché y refresca el Tile. |

El reloj **no declara permiso `INTERNET`**: toda su comunicación con el teléfono ocurre a través de
Google Play Services (Wear Data Layer).

---

## 2. Autenticación y ciclo de vida de la sesión

### 2.1 Flujo OAuth (PKCE S256)

1. `UsageRepository.startLogin()` → `LoginSession.open()` reserva un `ServerSocket` en
   `127.0.0.1` (puertos `54545`, `54546`, `54547` o efímero) y genera `code_verifier` (48 bytes),
   `state` (32 bytes) y `code_challenge = BASE64URL(SHA256(verifier))`.
2. `MainActivity` abre la URL de autorización en Chrome Custom Tabs (con fallback a `ACTION_VIEW`):

   ```text
   https://claude.ai/oauth/authorize
     ?code=true
     &client_id=9d1c250a-e61b-44d9-88ed-5944d1962f5e
     &response_type=code
     &redirect_uri=http://localhost:PUERTO/callback
     &scope=user:profile user:inference user:sessions:claude_code user:mcp_servers
            user:file_upload user:plugins user:privacy_consents:write
     &code_challenge=…&code_challenge_method=S256&state=…
   ```

3. Tras iniciar sesión y pulsar **Autorizar**, Claude redirige a
   `http://localhost:PUERTO/callback?code=…&state=…`. `LoginSession` valida `state`, responde con
   una página HTML de confirmación y cierra el socket (timeout de 5 minutos).
4. Canje del código:

   ```http
   POST https://platform.claude.com/v1/oauth/token
   Content-Type: application/json

   { "grant_type": "authorization_code", "code": "…", "redirect_uri": "…",
     "client_id": "9d1c250a-…", "code_verifier": "…", "state": "…" }
   ```

5. Con el `access_token` recién obtenido se consulta
   `GET https://api.anthropic.com/api/oauth/profile` (`anthropic-beta: oauth-2025-04-20`) para
   deducir el plan (`has_claude_pro`, `has_claude_max`, `organization_type`, `rate_limit_tier`).
6. `UsageRepository.completeLogin()` guarda la sesión cifrada y lanza `sync(force = true)`.

### 2.2 Renovación de tokens

- El `access_token` dura ~8 h. `UsageRepository` lo renueva cuando quedan **menos de 5 minutos** o
  cuando la API responde `401`.
- Anthropic **rota el refresh token** en cada renovación e invalida el anterior. Por eso:
  - solo el teléfono renueva (el reloj nunca ve el refresh token);
  - cada sesión nueva se persiste inmediatamente tras la renovación;
  - si el refresh caduca o es revocado (`400/401/403`), la sesión local se borra y se publica
    `{ "ok": false, "code": "reauth_required" }` para que el reloj deje de mostrar datos.
- El refresh token del teléfono se renueva con cada uso; si la app no se usa durante su periodo de
  validez (semanas), hay que volver a iniciar sesión.

### 2.3 Almacenamiento

`SecureSessionStore` cifra el JSON de `AuthSession` con AES-256-GCM usando una clave de 256 bits
generada en el Android Keystore (no exportable). El IV aleatorio se guarda junto al ciphertext en
`SharedPreferences` privadas de la app (`claude_auth`).

---

## 3. Wear Data Layer

### 3.1 Contrato

| Dirección | Operación | Ruta | Contenido |
| --- | --- | --- | --- |
| Teléfono → reloj | `DataClient.putDataItem` (urgente) | `/claude_usage` | `payload` (JSON string) + `pushedAt` (epoch ms) |
| Reloj → teléfono | `MessageClient.sendMessage` | `/request_usage` | vacío |

`applicationId` y firma deben coincidir en ambas apps para que Play Services las empareje.

### 3.2 Payload de consumo

```json
{
  "v": 1,
  "ok": true,
  "updatedAt": "2026-12-20T22:04:42.172Z",
  "updatedAtMs": 1797804282172,
  "stale": false,
  "subscriptionType": "pro",
  "renewableUntil": 1799045958456,
  "session": { "percent": 0, "percentPrecise": 0.0, "resetsAt": null, "active": false, "severity": "normal" },
  "weekly": { "percent": 57, "percentPrecise": 56.7, "resetsAt": "2026-12-23T20:00:00+00:00", "active": true, "severity": "normal" },
  "breakdown": [
    { "key": "claude_code", "name": "Claude Code", "percent": 57, "share": 100 },
    { "key": "chat", "name": "Chats", "percent": 0, "share": 0 },
    { "key": "cowork", "name": "Cowork", "percent": 0, "share": 0 },
    { "key": "other", "name": "Other", "percent": 0, "share": 0 }
  ],
  "thresholds": { "showFrom": 70, "warning": 75, "critical": 90 }
}
```

| Campo | Descripción |
| --- | --- |
| `updatedAt` / `updatedAtMs` | Momento de la consulta a Claude (UTC ISO-8601 / epoch ms). |
| `subscriptionType` | `pro`, `max`, `team`, `enterprise`, `free` o vacío. |
| `renewableUntil` | Caducidad del refresh token en el teléfono (epoch ms, 0 si se desconoce). |
| `session` | Ventana de 5 h (`five_hour` + `limits[kind=session]`). |
| `weekly` | Ventana semanal (`seven_day` + `limits[kind=weekly_all]`). |
| `breakdown` | Filas de `seven_day_breakdown.rows` (`percent_of_limit` y `share`). |
| `thresholds` | Umbrales de color que envía `meter` de Claude. |

Los errores de sesión se publican como `{ "ok": false, "code": "no_session" | "reauth_required",
"message": "…", "updatedAt": "…" }`. El reloj limpia su caché y muestra la pantalla de vincular
teléfono.

### 3.3 Sincronización

```text
Reloj                                    Teléfono
  │  abre app / toca / cada ~45 s           │
  ├──── /request_usage ────────────────────▶ WearRequestService
  │                                          ├─ sync(force=false): caché 20 s o API
  │                                          └─ putDataItem(/claude_usage)
  ├◀─── DataItem /claude_usage ─────────────┤
  │  actualiza UI, caché y Tile             │
```

- **Reloj**: pide sincronización al abrirse, al volver a primer plano, al tocar la esfera y cada
  ~45 s mientras está visible. En la pantalla sin datos reintenta cada ~20 s. Si la ventana de 5 h o
  la semanal ya venció, adelanta la petición.
- **Teléfono**: `sync(force=false)` reutiliza la caché si tiene menos de 20 s; si no, consulta
  Claude. La app abierta refresca cada 30 s y WorkManager cada ~30 min (con red).
- **Reloj con la app cerrada**: `UsageWearListenerService` recibe `DATA_CHANGED`, guarda el payload
  en `SharedPreferences` (`claude_wear`) y solicita refrescar el Tile.
- **Reloj al abrir**: `WearDataBridge.readLatestPayload()` consulta `getDataItems`, elige el
  `pushedAt` más reciente y cae a la caché local si Play Services no responde.

### 3.4 Frescura

Un dato se considera desactualizado si el reloj no puede pedir sincronización o si
`ahora - updatedAt >= 45 min`. En ese caso el reloj muestra el punto ámbar, el pie
«Sin conexión · hace X» y el Tile atenúa el aviso. El umbral es mayor que el intervalo de
WorkManager para no marcar como obsoletos datos normales de segundo plano.

---

## 4. App del reloj

### 4.1 Estados (`UsageController`)

```text
start()
  ├─ carga caché local ──▶ data != null → loading=false (offline=true)
  ├─ getLatestWearPayload() → _onPayload()
  ├─ si sigue sin datos → loading=false → requiresPhone=true
  └─ ticker 10 s + requestSync()

_onPayload(ok=true)   → data, loading=false, offline=false, lastError=null, guarda caché
_onPayload(ok=false)  → no_session/reauth_required: limpia datos y caché
                        otro error: offline=true, conserva datos; flash si fue petición del usuario
requestSync(user=true) → pendingUserRefresh + timeout 9 s → flash «Al día» / «El teléfono no responde»
```

La UI escucha al controlador (`ChangeNotifier`); `UsageScreen` solo gestiona navegación, bisel y
animaciones.

### 4.2 Diseño y geometría

- Lienzo de referencia: `203.2 × 203.2` unidades (la pantalla de 432 px a 340 dpi). Todo se escala
  con `unit = min(ancho, alto) / 203.2`.
- Anillo: radio exterior 64.5 u, trazo 10.5 u, arco desde -90° con `SweepGradient` coral y
  `MaskFilter.blur` para el resplandor; 0 % dibuja un punto coral.
- Paleta: negro `#050505`, crema `#F4EFE6`, coral `#D97757`, ámbar `#E7A14A`, rojo `#E35D52`.
- Página inicial: Semanal si la sesión de 5 h está inactiva; si no, Sesión.

### 4.3 Bisel giratorio

`MainActivity.onGenericMotionEvent` detecta `ACTION_SCROLL` de `SOURCE_ROTARY_ENCODER`, lee
`AXIS_SCROLL` (±1.0 por muesca en el Galaxy Watch 6 Classic) y lo envía a Dart como `onRotary`.
`UsageScreen` acumula el delta (umbral 0.5, cooldown 90 ms), anima `PageController` 240 ms y emite
`HapticFeedback.selectionClick()`. El gesto de borde izquierdo («atrás» en Wear OS) se intercepta
con `PopScope` para retroceder de página antes de cerrar la app.

### 4.4 Tile de Wear OS

1. `UsageWearListenerService` (o `MainActivity`) guarda el payload y llama a
   `TileService.getUpdater(context).requestUpdate(UsageTileService::class.java)`.
2. `UsageTileService.onTileRequest` lee el payload y llama a `TileArt.render(payload, now)`.
3. `TileArt` dibuja un PNG de 432×432 con Canvas de Android: mismo fondo, resplandor, anillo, serif
   y pies que la app; en estados sin datos dibuja el anillo vacío con un teléfono.
4. El PNG se incrusta como `InlineImageResource` dentro de un `Image` a pantalla completa
   (`CONTENT_SCALE_MODE_FILL_BOUNDS`) con `Clickable` que lanza `MainActivity` y
   `Semantics.contentDescription` descriptiva.

Motivo: ProtoLayout no permite replicar con fidelidad el anillo con degradado, glow y tipografía
serif; dibujar el tile como imagen garantiza el mismo aspecto en cualquier reloj compatible.

---

## 5. Decisiones de diseño

| Decisión | Alternativa descartada | Motivo |
| --- | --- | --- |
| Tokens solo en el teléfono; reloj sin credenciales | Guardar OAuth en el reloj y renovar allí | Anthropic rota los refresh tokens: dos renovadores se invalidarían entre sí; además el reloj no tiene navegador y el login OAuth es inviable en su pantalla. |
| App compañera nativa en Kotlin | Flutter en el teléfono | Custom Tabs, WorkManager, Keystore y Wear Data Layer son APIs nativas; menos capas y arranque en segundo plano fiable. |
| Wear Data Layer (DataItem + MessageClient) | HTTP local, Bluetooth RFCOMM o nube propia | Es el canal oficial offline-first entre teléfono y reloj; requiere Play Services, ya presente en Galaxy Watch. |
| Tile como PNG inline dibujado con Canvas | Layout ProtoLayout con componentes M3 | Fidelidad visual exacta a la app y control total de tipografía y anillo; el PNG (~55 KB) es ligero. |
| El reloj no declara `INTERNET` | Peticiones directas a Claude desde el reloj | Reduce superficie de ataque y permisos; el reloj depende solo del teléfono. |
| Caché de 20 s en el teléfono y refresco cada ~30 min | Refrescar cada minuto en segundo plano | Equilibra frescura con consumo de batería y límites de la API; el reloj fuerza refresco al abrir o tocar. |
| Umbral de obsolescencia de 45 min | 10 min | WorkManager corre cada ~30 min; con 10 min el Tile aparecería ámbar constantemente. |

---

## 6. Limitaciones conocidas

- Requiere teléfono Android con Google Play Services y la app compañera instalada; no hay
  compañera para iOS.
- Wear Data Layer exige que ambos APK compartan `applicationId` y firma.
- Usa endpoints internos de Claude Code (`/api/oauth/usage`, `/api/oauth/profile`,
  `/v1/oauth/token`, `/oauth/authorize`) que Anthropic puede cambiar sin aviso.
- El login OAuth está pensado para uso personal; no publiques el APK del teléfono con sesiones
  incrustadas (no las incluye) ni compartas tus tokens.
