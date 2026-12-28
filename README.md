# Crafter

**Crafter es un ModLoader independiente para Minecraft Java. No es un mod de Minecraft.**

## Objetivo

- Primera versión objetivo: Minecraft Java 26.3.
- Java 25.
- Mods nativos de Crafter y mods Fabric distribuidos como archivos `.jar`.
- Compatibilidad con mods Fabric mediante Fabric Loader como backend.
- Un puente cliente separado integra la interfaz de Crafter dentro de Minecraft.
- Minecraft Java 26.4 se abordará después de estabilizar 26.3.

## Arquitectura

- **Crafter Installer:** prepara un perfil de lanzamiento.
- **Crafter Bootstrap:** punto de entrada independiente. Antes de iniciar Knot/Fabric, prepara la carpeta de mods activa.
- **Crafter Core:** API, descubrimiento de mods, resolución de dependencias y ciclo de vida de mods nativos Crafter.
- **Crafter Fabric Bridge:** componente Fabric separado que añade el botón y la pantalla de lista al cliente Minecraft.

El proyecto raíz no aplica Fabric Loom, no declara Fabric Loader ni Fabric API como dependencias y no genera un `fabric.mod.json`. El JAR principal sigue siendo Crafter. Solo el subproyecto `fabric-bridge/` es un componente Fabric.

## Funciones implementadas

- Descubrimiento de mods nativos Crafter mediante `crafter.mod.properties`.
- Validación de metadatos, IDs duplicados y dependencias.
- Resolución del orden de carga y detección de dependencias ausentes o ciclos.
- Classloader aislado por mod.
- API `CrafterMod`, `CrafterContext` y `CrafterEventBus`.
- Eventos de ciclo de vida, hooks propios y registros con IDs `namespace:path`.
- Botón pequeño junto al área de Amigos del menú principal, con la textura original de Crafter incluida en los recursos del puente.
- Pantalla «Lista de mods» con búsqueda, filtros, Minecraft y Crafter como componentes del sistema.
- Activación/desactivación persistente de mods nativos Crafter y mods Fabric. Los cambios se aplican al siguiente inicio.
- Los JAR originales del usuario permanecen en `mods/`; Crafter prepara una carpeta de ejecución separada en `.crafter/runtime-mods/`.
- Los componentes necesarios para la interfaz y el backend, como Crafter Fabric Bridge y Fabric API, están protegidos contra desactivación.
- El bootstrap establece `fabric.modsFolder` antes de cargar `KnotClient`, por lo que Fabric Loader escanea la carpeta de ejecución preparada por Crafter en lugar de la carpeta original.
- Instalador que prepara un perfil Crafter basado en el perfil oficial de Fabric Loader para Minecraft 26.3.

## Límites conocidos

- La activación/desactivación de mods Fabric se controla desde Crafter y se aplica al reiniciar. Si un mod necesita otro mod que se desactivó, Fabric Loader puede rechazar el conjunto por dependencias incompatibles; Crafter todavía no presenta una advertencia previa de todas esas dependencias.
- Los hooks y registros propios de Crafter cubren su API y ciclo de vida, pero todavía no equivalen a los registros de bloques, ítems o entidades de Minecraft.
- La compilación automatizada no demuestra por sí sola que el perfil, el botón, el logo y mods Fabric concretos funcionen en un cliente real. Eso requiere la prueba de Minecraft 26.3.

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

## Crear un mod nativo de Crafter

El JAR del mod debe incluir `crafter.mod.properties` en su raíz:

```properties
id=examplemod
name=Example Mod
version=1.0.0
entrypoint=com.example.ExampleMod
```

La clase de entrada debe tener un constructor público sin argumentos e implementar `com.justorm.crafter.api.CrafterMod`.

La API nativa de Crafter todavía no equivale a la API de Fabric ni permite por sí sola registrar contenido dentro de Minecraft.

## Siguientes etapas

1. Probar el perfil Crafter y el backend Fabric en una instalación limpia de Minecraft Java 26.3.
2. Probar varios mods Fabric reales, incluyendo casos con dependencias.
3. Completar la API de juego propia de Crafter.
4. Considerar otros modloaders si la comunidad lo solicita.
5. Adaptar Minecraft Java 26.4 después de estabilizar 26.3.

Crafter no debe anunciar compatibilidad definitiva con un mod hasta que se haya cargado y probado realmente.
