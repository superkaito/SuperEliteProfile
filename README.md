# SuperEliteProfile — proyecto completo

Plugin **Paper 1.21.4** que coordina **nLogin** + **MMOProfiles** + teletransporte a selección de perfil y lobby.

## Estructura

| Ruta | Contenido |
|------|-----------|
| `SuperEliteProfile/` | Código fuente, Gradle, `libs/`, JAR listo (`SuperEliteProfile.jar`) |
| `_archivo_versiones/` | Historial de JARs numerados |
| `CONTEXTO_PARA_IA.txt` | Contexto para continuar el desarrollo con IA en otro PC |

## Documentación

- Uso y comandos: [SuperEliteProfile/README.md](SuperEliteProfile/README.md)
- Contexto técnico para IA: [CONTEXTO_PARA_IA.txt](CONTEXTO_PARA_IA.txt)

## Compilación rápida

```bash
cd SuperEliteProfile
./gradlew build
```

Si Gradle falla por red/SSL, ver sección de compilación manual en `CONTEXTO_PARA_IA.txt` (usa `libs/` + JDK 21).

## Versión actual

Ver `SuperEliteProfile/src/main/resources/plugin.yml`.