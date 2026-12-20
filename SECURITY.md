# Política de seguridad

## Modelo de seguridad

Claude Control está diseñado para que las credenciales de Claude **nunca salgan del teléfono**:

- **Tokens solo en el teléfono.** La sesión OAuth se guarda cifrada con AES-256-GCM y una clave de
  256 bits del Android Keystore. El reloj no recibe tokens ni tiene permiso `INTERNET`.
- **OAuth con PKCE S256 y `state`.** El servidor de callback escucha únicamente en `127.0.0.1`
  (puertos 54545–54547 o efímero), valida `state` y se cierra al recibir el callback o a los 5
  minutos.
- **Datos mínimos entre dispositivos.** El reloj solo recibe porcentajes de consumo, plan, umbrales
  de color y fechas de reinicio. No se envían identificadores de cuenta ni correo.
- **Sin servidores propios.** La app del teléfono solo se comunica con `claude.ai`,
  `platform.claude.com` y `api.anthropic.com`. No hay telemetría ni analítica.
- **Superficie reducida en el reloj.** La app del reloj solo declara los servicios de Wear Data
  Layer y el Tile; no hace peticiones de red.

## Versiones soportadas

| Versión | Soporte |
| --- | --- |
| 1.0.x | Recibe actualizaciones de seguridad |

## Cómo reportar una vulnerabilidad

No abras un issue público para vulnerabilidades. Usa el **reporte privado de vulnerabilidades de
GitHub**:

1. En el repositorio, entra en **Security → Report a vulnerability**.
2. Describe el problema, su impacto y los pasos para reproducirlo.
3. Si es posible, incluye la versión de la app del reloj y del teléfono, modelo de dispositivo y
   versión de Android/Wear OS.

Se intentará confirmar la recepción y publicar una corrección lo antes posible. Los informes se
tratan de forma confidencial hasta que exista un arreglo.

## Fuera de alcance

- Problemas que requieran un dispositivo desbloqueado con root, depuración USB activada por un
  atacante o acceso físico al teléfono desbloqueado.
- Vulnerabilidades en los servicios de Anthropic, Chrome Custom Tabs, Google Play Services o
  Wear OS.
- Ataques de ingeniería social o phishing.

## Revocar el acceso

Puedes cerrar la sesión del reloj y del teléfono en cualquier momento:

- En el teléfono: **Cerrar sesión** en la app (borra la sesión cifrada y avisa al reloj).
- En la cuenta: <https://claude.ai/settings/claude-code> para revocar sesiones OAuth.
- Desinstalar la app del teléfono elimina la clave del Keystore y la sesión cifrada.
