# Contribuir a Claude Control

¡Gracias por tu interés! Este proyecto es pequeño y mantenido por la comunidad; las issues y pull
requests son bienvenidas.

## Antes de empezar

- Lee la [arquitectura](docs/ARCHITECTURE.md) y la [guía de instalación](docs/SETUP.md).
- Busca primero en issues abiertas y cerradas para evitar duplicados.
- Para cambios grandes (nuevas superficies, integraciones o dependencias), abre primero una issue
  para acordar el enfoque.

## Configurar el entorno

Sigue [docs/SETUP.md](docs/SETUP.md). Resumen:

```powershell
# App del reloj (Flutter)
cd watch
flutter pub get
flutter analyze
flutter test

# App del teléfono (Kotlin/Gradle)
cd phone
.\gradlew.bat assembleRelease
```

Para probar en dispositivos reales necesitas un teléfono Android con Play Services y un reloj Wear
OS emparejados, con ambas apps firmadas con la misma clave.

## Reglas de arquitectura

- **El reloj nunca guarda tokens ni habla con Claude.** Los datos llegan exclusivamente por Wear
  Data Layer desde la app del teléfono.
- **La sesión y la renovación viven en `UsageRepository` / `ClaudeApi`.** No dupliques lógica de
  OAuth en la UI.
- **Contrato de datos estable:** cualquier campo nuevo en `/claude_usage` debe ser opcional y
  tolerado por `UsageSnapshot.fromJson` y `UsageData.fromJson`.
- **Paridad visual del Tile:** si cambia el diseño de la app, actualiza `TileArt.kt` para mantener
  la misma estética.
- **Sin dependencias nuevas** salvo que aporten un valor claro y sean compatibles con `minSdk 26`.

## Estilo de código

- **Dart**: `dart format lib test`, sin avisos de `flutter analyze`; widgets pequeños, estado en
  `UsageController`.
- **Kotlin**: 4 espacios, nombres claros, sin logs de depuración en código publicado.
- **Comentarios**: en español, breves y solo cuando explican el *por qué* (no paráfrasis del
  código). La documentación de usuario y arquitectura está en `README.md` y `docs/`.
- **Commits**: mensajes en imperativo y con alcance, por ejemplo
  `feat(watch): añade vibración al cambiar de página` o `fix(phone): evita doble renovación`.
- **Pull requests**: una intención por PR, descripción breve, capturas si cambia la UI y checklist
  del template.

## Pruebas

- `cd watch && flutter test` debe pasar.
- `cd watch && flutter analyze` no debe reportar avisos.
- `cd phone && .\gradlew.bat assembleRelease` debe compilar sin errores.
- Si tocas el flujo OAuth, el Data Layer o el Tile, pruébalo en dispositivos reales e indícalo en
  la PR.

## Issues

Usa las plantillas de issue. Incluye siempre:

- Modelo de reloj y versión de Wear OS/One UI Watch.
- Modelo de teléfono y versión de Android.
- Pasos para reproducir, resultado esperado y resultado real.
- Capturas o logs si aplica (nunca incluyas tokens ni credenciales).

## Seguridad

No publiques vulnerabilidades en issues públicos; sigue [SECURITY.md](SECURITY.md).
