# Crafter

**Crafter es un ModLoader independiente para Minecraft Java. No es un mod de Minecraft ni necesita que Fabric Loader esté instalado para ejecutar su propio programa.**

## Objetivo

- Primera versión objetivo: Minecraft Java 26.3.
- Java 25.
- Mods distribuidos como archivos `.jar`.
- Compatibilidad con mods Fabric mediante Fabric Loader como backend de compatibilidad.
- Un puente cliente separado integra la interfaz de Crafter dentro de Minecraft sin convertir el núcleo de Crafter en un mod.
- Minecraft Java 26.4 se abordará después de estabilizar 26.3.

## Arquitectura actual

El proyecto está dividido conceptualmente en:

- **Crafter Installer:** aplicación de escritorio que prepara un perfil de lanzamiento.
- **Crafter Bootstrap:** punto de entrada independiente para iniciar el cliente y preparar el runtime de mods Crafter.
- **Crafter Core:** API, descubrimiento de mods, resolución de dependencias, ciclo de vida y lista de mods.
- **Crafter Fabric Bridge:** módulo Fabric separado que añade el botón y la pantalla de lista al cliente Minecraft y consulta el catálogo de mods que Fabric cargó.

El proyecto raíz no aplica Fabric Loom, no declara Fabric Loader ni Fabric API como dependencias y no genera un `fabric.mod.json`: ese JAR sigue siendo Crafter, la aplicación/bootstrap independiente. El subproyecto `fabric-bridge/` sí es un componente Fabric separado. Se instala como puente de interfaz dentro de `mods/`; no sustituye ni renombra a Crafter. El perfil Crafter hereda el runtime oficial de Fabric Loader para que este procese mods Fabric.

## Estado real

Implementado en el núcleo:

- Descubrimiento de mods Crafter mediante `crafter.mod.properties`.
- Validación de metadatos, IDs duplicados y dependencias.
- Resolución del orden de carga y detección de dependencias ausentes o ciclos.
- Classloader aislado por mod.
- API `CrafterMod`, `CrafterContext` y `CrafterEventBus`.
- Eventos de ciclo de vida y cierre ordenado.
- API propia de hooks de ciclo de vida y registros con identificadores `namespace:path`.
- Pantalla de lista dentro del cliente en el módulo `fabric-bridge`: botón pequeño junto al icono de Amigos, emblema de inventario de cuero con marco metálico y nueve ranuras, búsqueda y filtros.
- La pantalla muestra Minecraft y Crafter como componentes del sistema; los mods Fabric aparecen en modo de solo lectura. Los mods nativos Crafter pueden activarse o desactivarse de forma persistente y el cambio se aplica al reiniciar.
- Instalador de escritorio que obtiene el perfil de Fabric Loader 0.20.1 desde Fabric Meta, lo instala como perfil padre y crea un perfil Crafter independiente. También instala el puente y Fabric API en la carpeta `mods/` (requiere descargar los dos JAR de la misma versión y dejarlos juntos).
- Bootstrap que resuelve la carpeta `mods` desde el argumento `--gameDir` del Launcher.
- En el perfil Crafter, el bootstrap detecta el runtime Fabric heredado y delega el arranque del cliente a KnotClient para que Fabric Loader procese los mods Fabric.

El puente está separado del núcleo y conecta la pantalla con el menú real de Minecraft. Los mods Fabric se enumeran desde Fabric Loader, pero por ahora no se pueden desactivar desde esta pantalla: Fabric administra su ciclo de vida y el puente los muestra como solo lectura. La activación/desactivación persistente ya implementada aplica a mods nativos Crafter y requiere reiniciar. Los hooks propios actuales cubren el ciclo de vida de Crafter; todavía no son registros de bloques, ítems o entidades del juego. La instalación limpia, el botón y la carga de mods concretos aún deben verificarse en un cliente real de Minecraft 26.3.

El siguiente trabajo técnico es construir el runtime de Minecraft y una capa de compatibilidad Fabric separada, verificando la carga de mods reales antes de anunciar soporte.

## Compilar

Requisitos: JDK 25 y Gradle 9.9.4 o compatible.

```bash
gradle clean test build
```

El núcleo independiente se genera en `build/libs/Crafter-0.2.0.jar`. El puente separado se genera en `fabric-bridge/build/libs/Crafter-Fabric-Bridge-0.2.0.jar`. Para instalar, coloca ambos JAR de la misma versión en la misma carpeta y ejecuta el instalador.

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


The Fabric bridge uses the original Crafter leather-and-metal logo texture at `fabric-bridge/src/main/resources/assets/crafter_fabric_bridge/textures/gui/crafter_logo.png` for its main-menu shortcut.
