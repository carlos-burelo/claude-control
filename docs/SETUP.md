# Guía de instalación y desarrollo

## 1. Requisitos

| Herramienta | Versión / notas |
| --- | --- |
| Flutter | 3.50+ (Dart 3.14+) |
| JDK | 17+ (para Gradle y AGP 9.3.1) |
| Android SDK | Plataforma 37, Build-Tools 36.0.0, Platform-Tools (`adb`) |
| Teléfono | Android 8.0+ (API 26+) con Google Play Services, Chrome o navegador con Custom Tabs |
| Reloj | Wear OS 3+ (probado en Galaxy Watch 6 Classic, Wear OS 6, API 36) |
| PC | Solo para compilar e instalar por `adb`; no se necesita en el uso diario |

Comprueba el entorno:

```powershell
flutter doctor
adb version
java -version
```

---

## 2. Compilar

### Reloj (`watch/`)

```powershell
cd watch
flutter pub get
flutter analyze
flutter test
flutter build apk --release --target-platform android-arm
# → build\app\outputs\flutter-apk\app-release.apk
```

El Galaxy Watch 6 Classic es `armeabi-v7a`; por eso se compila solo ARM de 32 bits. El proyecto usa
`compileSdk 37`, `minSdk 26` (requisito de Wear Tiles 1.6.2) y `targetSdk 36`.

### Teléfono (`phone/`)

```powershell
cd phone
.\gradlew.bat assembleRelease
# → app\build\outputs\apk\release\app-release.apk
```

Gradle 9.5.0, AGP 9.3.1, Kotlin 2.4.20. En Linux/macOS usa `./gradlew assembleRelease`.

> En Windows, ambos proyectos desactivan la caché incremental de Kotlin
> (`kotlin.incremental=false`) para evitar un fallo conocido al cerrar cachés de compilación.

---

## 3. Conectar los dispositivos por adb

### Reloj (depuración inalámbrica)

1. En el reloj: **Ajustes → Depuración inalámbrica** (actívala; en Galaxy Watch está dentro de
   Opciones de desarrollador).
2. Empareja desde el PC:

```powershell
adb mdns services
# adb-RFAY901T5TT-XXXX  _adb-tls-pairing._tcp  192.168.100.61:PUERTO
# adb-RFAY901T5TT-XXXX  _adb-tls-connect._tcp  192.168.100.61:PUERTO
adb pair 192.168.100.61:PUERTO_DE_EMPAREJAMIENTO CODIGO
adb devices -l
```

El reloj aparece como `adb-XXXX._adb-tls-connect._tcp device product:wise… model:SM_R950`.

### Teléfono

- **USB**: activa Opciones de desarrollador → Depuración USB y conecta el cable. Autoriza la huella
  RSA en el teléfono.
- **Inalámbrico**: activa Depuración inalámbrica → *Emparejar dispositivo con código* y ejecuta
  `adb pair IP:PUERTO CODIGO`; después `adb connect IP:PUERTO_CONEXION`.

---

## 4. Instalar

Los scripts detectan el dispositivo por tipo (`product:wise*` para el reloj; cualquier otro
dispositivo online para el teléfono):

```powershell
.\scripts\install-watch.ps1 -Build
.\scripts\install-phone.ps1 -Build
```

Parámetros:

- `-Build`: recompila antes de instalar (si el APK no existe, se compila igualmente).
- `-Serial "<serial>"`: fuerza un dispositivo cuando hay varios conectados.

**Importante:** compila e instala ambas apps desde el mismo PC para que compartan la misma firma
debug (`~/.android/debug.keystore`). Wear Data Layer no comunica apps con firmas distintas. Si usas
tu propio keystore, configura el mismo `signingConfig` en `watch/android/app/build.gradle.kts` y
`phone/app/build.gradle.kts`.

---

## 5. Primer uso

1. Abre **Uso Claude** en el teléfono.
2. **Iniciar sesión con Claude** → se abre Chrome Custom Tabs → autoriza → vuelve a la app.
3. La app consulta el consumo y lo envía al reloj.
4. En el reloj: abre **Uso Claude** (recibe el DataItem) y añade el Tile desde el carrusel:
   desliza a la izquierda hasta **+ Añadir tarjetas** → **Uso Claude** → **doble toque** en la
   vista previa.

Comprobación rápida: abre la app del reloj y toca la esfera; en el teléfono debe aparecer
«Reloj actualizado ahora» y en el reloj el aviso «Al día». En el reloj, el tile debe aparecer en
el carrusel de tarjetas.

---

## 6. Desarrollo diario

```powershell
# Reloj
cd watch
flutter analyze
flutter test
flutter run -d <serial> # requiere build debug

# Teléfono
cd phone
.\gradlew.bat assembleDebug
```

Reglas útiles al tocar el código:

- No añadir tokens ni peticiones a Claude en la app del reloj: el reloj solo consume el payload de
  Wear Data Layer.
- Cualquier campo nuevo del payload debe ser opcional para no romper versiones antiguas
  (`UsageData.fromJson` y `UsageSnapshot.fromJson` toleran campos ausentes).
- Si cambias el aspect visual del Tile, hazlo en `TileArt.kt` (Canvas) para mantener la paridad con
  la app Flutter.

---

## 7. Problemas frecuentes de desarrollo

| Problema | Causa | Solución |
| --- | --- | --- |
| Error de caché incremental de Kotlin en Windows | Bug de Kotlin/Windows | Ya está desactivado con `kotlin.incremental=false` en `gradle.properties`; si persiste, borra `build/` y `.gradle/`. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | APK firmado con otra clave | Desinstala la app anterior (`adb uninstall dev.claudecontrol.claude_usage`) e instala de nuevo. |
| `INSTALL_FAILED_VERSION_DOWNGRADE` | `versionCode` menor que el instalado | Sube `version` en `watch/pubspec.yaml` o `versionCode` en `phone/app/build.gradle.kts`, o desinstala antes. |
| El reloj no recibe datos aunque el teléfono esté logeado | Firmas distintas, Bluetooth/Wi-Fi caído o Play Services sin red | Reinstala ambas apps desde el mismo PC; comprueba que el teléfono y el reloj estén conectados; abre la app del teléfono y pulsa **Reintentar** en el reloj. |
| `adb devices` vacío | La depuración inalámbrica se desactiva al cambiar de red o reiniciar | Vuelve a activar Depuración inalámbrica y repite `adb mdns services` + `adb pair`. |
| El navegador no vuelve solo tras autorizar | Custom Tabs quedó en segundo plano | La app sigue esperando el callback; vuelve manualmente a Uso Claude. |

Si necesitas depurar el flujo OAuth, el callback local (`http://localhost:54545/callback?code=…`)
es visible en el navegador del teléfono mientras la app espera; para el Data Layer, comprueba que
ambas apps comparten firma y que el teléfono y el reloj están conectados por Bluetooth o Wi-Fi.
