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

El build principal ya no aplica Fabric Loom, no declara Fabric Loader ni Fabric API como dependencias y no genera un `fabric.mod.json`. Los archivos de la antigua interfaz experimental ubicada en `src/client` quedan fuera del build independiente y **no forman parte del ModLoader ejecutable**.

## Estado real

Implementado en el núcleo:

- Descubrimiento de mods Crafter mediante `crafter.mod.properties`.
- Validación de metadatos, IDs duplicados y dependencias.
- Resolución del orden de carga y detección de dependencias ausentes o ciclos.
- Classloader aislado por mod.
- API `CrafterMod`, `CrafterContext` y `CrafterEventBus`.
- Eventos de ciclo de vida y cierre ordenado.
- Pantalla de lista de mods independiente en el código Java.
- Instalador experimental y perfil de lanzamiento inicial.

Todavía **no está implementada la compatibilidad real con mods Fabric**. Tampoco están conectados los registros de bloques, ítems, entidades, pantallas ni los hooks necesarios para que los mods interactúen con Minecraft. El antiguo botón dentro del menú de Minecraft dependía de Fabric y no debe presentarse como una función del ModLoader independiente.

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

1. Completar el bootstrap y el lanzamiento reproducible de Minecraft Java 26.3.
2. Definir e implementar la capa de compatibilidad Fabric como módulo separado.
3. Probar mods Fabric reales y sus dependencias en el cliente.
4. Integrar la lista de mods y sus controles en el runtime propio de Crafter.
5. Considerar otros modloaders si la comunidad lo solicita.
6. Adaptar Minecraft Java 26.4 después de estabilizar 26.3.

Crafter sigue en desarrollo. No se debe considerar compatible un mod hasta que haya sido cargado y probado realmente.
