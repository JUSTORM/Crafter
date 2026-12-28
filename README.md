# Crafter

**Crafter es un ModLoader independiente para Minecraft Java. No es un mod de Minecraft ni necesita que Fabric Loader esté instalado para ejecutar su propio programa.**

## Objetivo

- Primera versión objetivo: Minecraft Java 26.3.
- Java 25.
- Mods distribuidos como archivos `.jar`.
- Compatibilidad con mods Fabric como primera capa de compatibilidad planificada.
- Minecraft Java 26.4 se abordará después de estabilizar 26.3.

## Arquitectura actual

El proyecto está dividido conceptualmente en:

- **Crafter Installer:** aplicación de escritorio que prepara un perfil de lanzamiento.
- **Crafter Bootstrap:** punto de entrada independiente para iniciar el cliente y preparar el runtime de mods Crafter.
- **Crafter Core:** API, descubrimiento de mods, resolución de dependencias, ciclo de vida y lista de mods.
- **Adaptadores de compatibilidad:** módulos separados que se añadirán para cargar ecosistemas como Fabric.

El build principal no aplica Fabric Loom, no declara Fabric Loader ni Fabric API como dependencias de compilación y no genera un `fabric.mod.json`. Crafter sigue siendo una aplicación/bootstrap independiente. Para ejecutar mods Fabric, el instalador descarga el perfil oficial de Fabric Loader como runtime de compatibilidad y crea un perfil Crafter que hereda de él. Así, Fabric Loader funciona como backend de compatibilidad, no como identidad de Crafter ni como mod de Minecraft. Los archivos de la antigua interfaz experimental ubicada en `src/client` quedan fuera del build independiente y **no forman parte del ModLoader ejecutable**.

## Estado real

Implementado en el núcleo:

- Descubrimiento de mods Crafter mediante `crafter.mod.properties`.
- Validación de metadatos, IDs duplicados y dependencias.
- Resolución del orden de carga y detección de dependencias ausentes o ciclos.
- Classloader aislado por mod.
- API `CrafterMod`, `CrafterContext` y `CrafterEventBus`.
- Eventos de ciclo de vida y cierre ordenado.
- Pantalla de lista de mods independiente en el código Java.
- Instalador de escritorio que obtiene el perfil de Fabric Loader 0.20.1 desde Fabric Meta, lo instala como perfil padre y crea un perfil Crafter independiente.
- Bootstrap que resuelve la carpeta `mods` desde el argumento `--gameDir` del Launcher.
- En el perfil Crafter, el bootstrap detecta el runtime Fabric heredado y delega el arranque del cliente a KnotClient para que Fabric Loader procese los mods Fabric.

La ruta de arranque del perfil Crafter ya está preparada para usar Fabric Loader como backend y que este procese mods Fabric. Sin embargo, la instalación limpia y la carga de mods concretos aún deben verificarse en un cliente real de Minecraft 26.3. Crafter todavía no tiene una API propia equivalente a Fabric para registrar bloques, ítems, entidades y pantallas. El antiguo botón dentro del menú dependía de Fabric y no debe presentarse como una función del ModLoader independiente.

El siguiente trabajo técnico es construir el runtime de Minecraft y una capa de compatibilidad Fabric separada, verificando la carga de mods reales antes de anunciar soporte.

## Compilar

Requisitos: JDK 25 y Gradle 9.9.4 o compatible.

```bash
gradle clean test build
```

El artefacto independiente se genera en `build/libs/Crafter-0.2.0.jar`. Incluye el instalador como punto de entrada del manifiesto.

Para abrir el instalador durante desarrollo:

```bash
gradle runInstaller
```

Para ejecutar el bootstrap desde un entorno que ya proporcione el classpath de Minecraft:

```bash
gradle runCrafter
```

## Crear un mod nativo de Crafter

El JAR del mod debe incluir `crafter.mod.properties` en su raíz:

```properties
id=examplemod
name=Example Mod
version=1.0.0
entrypoint=com.example.ExampleMod
```

La clase de entrada debe tener un constructor público sin argumentos e implementar `com.justorm.crafter.api.CrafterMod`.

Coloca el JAR en la carpeta `mods/`. El núcleo detecta sus metadatos, resuelve dependencias y ejecuta el ciclo de vida propio de Crafter. Esta API todavía no equivale a la API de Fabric ni permite por sí sola registrar contenido dentro de Minecraft.

## Próximas etapas

1. Verificar el perfil Crafter y el backend Fabric en una instalación limpia de Minecraft Java 26.3.
2. Probar mods Fabric reales y sus dependencias dentro del cliente.
3. Integrar la lista de mods de Crafter con los mods que el backend Fabric haya cargado, sin convertir Crafter en un mod.
4. Desarrollar la API propia de Crafter y los hooks de juego.
5. Considerar otros modloaders si la comunidad lo solicita.
6. Adaptar Minecraft Java 26.4 después de estabilizar 26.3.

Crafter sigue en desarrollo. No se debe considerar compatible un mod hasta que haya sido cargado y probado realmente.
