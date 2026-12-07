# SuperEliteProfile

Plugin de coordinación para **Paper 1.21.4** entre **nLogin** y **MMOProfiles**.

## Flujo

1. nLogin autentica al jugador (eventos oficiales de `com.nickuc.login.api.event.bukkit.auth`).
2. SuperEliteProfile bloquea al jugador y lo teletransporta a la ubicación de selección propia.
3. MMOProfiles abre su menú original y procesa la selección.
4. `ProfileSelectEvent` marca la selección recibida; `ProfileSelectedEvent` confirma que el perfil ya está aplicado.
5. SuperEliteProfile ejecuta la entrada al servidor y teletransporta al lobby configurado.
6. Desbloqueo del jugador.

## Dependencias en el servidor

- Paper 1.21.4
- nLogin (API Maven `com.nickuc.login:api:10.4` o compatible)
- MMOProfiles con `ProfileProvider` (`fr.phoenixdevt:Profile-API:1.2.1` o compatible)

## Compilación

```bash
./gradlew build
```

El JAR listo para el servidor es **`SuperEliteProfile.jar`** (raíz del proyecto y `build/libs/`).

Las versiones numeradas anteriores se guardan en `../_archivo_versiones/SuperEliteProfile/` (por ejemplo `SuperEliteProfile-1.0.2.jar`). Para archivar la compilación actual con número de versión:

```bash
./gradlew archiveVersionedJar
```

## Configuración inicial

1. Coloca el JAR en `plugins/`.
2. Configura spawn de selección: `/supereliteprofile setspawn`
3. Configura lobby: `/supereliteprofile setlobby`
4. Ajusta `config.yml` (palabras clave del menú MMOProfiles, comandos permitidos, reintentos).
5. `/supereliteprofile reload`

## Comandos

| Comando | Descripción |
|---------|-------------|
| `/supereliteprofile setspawn` | Guarda ubicación de selección |
| `/supereliteprofile spawn` | Muestra ubicación de selección |
| `/supereliteprofile removespawn` | Elimina ubicación de selección |
| `/supereliteprofile setlobby` | Guarda lobby |
| `/supereliteprofile lobby` | Muestra lobby |
| `/supereliteprofile removelobby` | Elimina lobby |
| `/supereliteprofile reload` | Recarga config |
| `/supereliteprofile status [jugador]` | Estado de la máquina de estados |
| `/supereliteprofile reset [jugador]` | Reinicia sesión |
| `/supereliteprofile debug [jugador]` | Diagnóstico en consola |
| `/supereliteprofile forceentry [jugador]` | Entrada manual si el perfil ya está cargado |

Permiso: `supereliteprofile.admin`

## Notas de integración

- No se abre ni simula el menú de MMOProfiles.
- La señal de carga completa es `ProfileSelectedEvent` (después de aplicar datos del perfil).
- Si el menú no aparece, revisa logs con `settings.debug: true` y palabras clave en `menu-detection.inventory-title-keywords`.
- Multiverse: si `firstspawnoverride: true`, el plugin emite una advertencia en consola.

## Pruebas

Valida en servidor real los escenarios del documento de especificación (registro, sesión, premium, Bedrock, desconexión, teletransportes cancelados, varios jugadores simultáneos, etc.).