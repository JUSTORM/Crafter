# Crafter

**Un ModLoader experimental para Minecraft Java**

Crafter busca ofrecer una plataforma propia para cargar mods de Minecraft Java, con una API estable y futuras capas de compatibilidad con otros ecosistemas.

## Implementado actualmente

- Núcleo Java 21 y detección de mods `.jar`.
- Validación de metadatos `crafter.mod.properties`.
- API pública con `CrafterMod`, `CrafterContext` y `CrafterEventBus`.
- Inicialización de mods Crafter antes de iniciar el cliente de Minecraft.
- Callback opcional `onShutdown` para que los mods liberen recursos al cerrar el juego, con cierre de classloaders en orden inverso.
- Eventos de apagado: `SHUTDOWN_STARTED`, `MOD_SHUTDOWN` y `SHUTDOWN_COMPLETED`; se notifican a los buses de eventos de los mods activos.
- Un classloader aislado por mod, detección de IDs duplicados e informes de errores individuales.
- Eventos de ciclo de vida: mods descubiertos, mod inicializado, mod fallido y runtime listo.
- Bus de eventos síncrono y seguro para uso entre hilos, con suscripciones a clases, superclases e interfaces; las notificaciones respetan el orden de suscripción.
- Cierre del bus de eventos al terminar el apagado para liberar todos sus listeners y evitar conservar referencias a clases de mods descargados.
- Instalador gráfico inicial que crea un perfil Crafter en el Launcher oficial.
- Compilación y pruebas automatizadas con GitHub Actions.

## Compatibilidad actual

Esta versión es una primera base ejecutable, todavía no un ModLoader completo dentro del juego. Los mods que usan la API propia de Crafter pueden ejecutar su inicialización Java. Aún faltan hooks de Minecraft, registros de bloques/ítems, eventos de juego, renderizado, mappings e integración por versión.

Los mods existentes de Fabric, Forge, NeoForge y Quilt todavía **no son compatibles**. Cada plataforma necesita un adaptador propio y una integración específica para cada versión de Minecraft. No se promete compatibilidad universal automática.

## Requisitos

- JDK 21.
- Gradle 8.10.2 o compatible.
- Minecraft Java instalado mediante el Launcher oficial.

## Compilar y probar

    gradle clean test build

El JAR del instalador se genera en `build/libs/Crafter-0.1.0.jar`.

Para desarrollo:

    gradle runInstaller
    gradle runCrafter

GitHub Actions compila y ejecuta las pruebas al recibir cambios en `main` y en pull requests.

## Crear un mod para Crafter

El JAR del mod debe incluir un archivo `crafter.mod.properties` en su raíz:

    id=examplemod
    name=Example Mod
    version=1.0.0
    entrypoint=com.example.ExampleMod

La clase de entrada debe tener un constructor público sin argumentos e implementar `com.justorm.crafter.api.CrafterMod`:

    package com.example;

    import com.justorm.crafter.api.CrafterContext;
    import com.justorm.crafter.api.CrafterMod;

    public final class ExampleMod implements CrafterMod {
        @Override
        public void onInitialize(CrafterContext context) {
            context.logger().info("¡ExampleMod inicializado!");
            context.eventBus().subscribe(
                com.justorm.crafter.api.CrafterLifecycleEvent.class,
                event -> context.logger().info("Crafter: " + event.phase())
            );
        }

        @Override
        public void onShutdown(CrafterContext context) {
            context.logger().info("ExampleMod detenido.");
        }
    }

Crafter emite `SHUTDOWN_STARTED`, llama a `onShutdown` en orden inverso, publica `MOD_SHUTDOWN` y finalmente emite `SHUTDOWN_COMPLETED`. Libera el classloader del mod incluso si su callback falla. También se puede invocar `CrafterModLoader.shutdown()` desde código de integración para descargar los mods de forma controlada.

Coloca el JAR en la carpeta `mods/` de Minecraft. Crafter buscará sus metadatos, creará su classloader y llamará a `onInitialize` antes de iniciar el cliente. El contexto ofrece el logger, la versión de Crafter, la carpeta de mods y el bus de eventos. El bus entrega cada evento a los listeners registrados para su clase concreta o para cualquier superclase/interfaz compatible, respetando el orden en que se suscribieron. Las suscripciones se pueden cancelar llamando a `close()` sobre el objeto devuelto por `subscribe`. Cuando termina el apagado, el bus se cierra, elimina todas las suscripciones y rechaza nuevas.

## Próximas etapas

1. Integrar hooks reales del juego para cada versión de Minecraft.
2. Añadir registros de bloques, objetos, entidades y pantallas.
3. Implementar adaptadores para Fabric, Forge, NeoForge y Quilt.
4. Completar el instalador, selector de versiones y traducciones de su interfaz.
5. Añadir configuración y diagnóstico dentro del juego.

Crafter sigue en desarrollo. Haz copias de seguridad de tus mundos antes de probar compilaciones experimentales.
