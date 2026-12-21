# Crafter

**Un ModLoader experimental para Minecraft Java**

Crafter busca ofrecer una plataforma propia para cargar mods de Minecraft Java, con una API estable y futuras capas de compatibilidad con otros ecosistemas.

## Objetivo de esta etapa

- Primera versión objetivo: **Minecraft Java 26.3**.
- Runtime y compilación: **Java 25**, requerido por Minecraft 26.3.
- Después de estabilizar la primera integración, se añadirá soporte para Minecraft Java 26.4 como objetivo separado.

## Implementado actualmente

- Núcleo Java y detección de mods `.jar`.
- Validación de metadatos `crafter.mod.properties`, con dependencias opcionales declaradas mediante `depends`.\n- Resolución de dependencias: carga primero los requisitos, detecta dependencias ausentes y ciclos, y omite mods cuyos requisitos no se inicializaron.
- API pública con `CrafterMod`, `CrafterContext` y `CrafterEventBus`.
- Inicialización de mods Crafter antes de iniciar el cliente de Minecraft.
- Callback opcional `onShutdown` para que los mods liberen recursos al cerrar el juego, con cierre de classloaders en orden inverso.
- Eventos de apagado: `SHUTDOWN_STARTED`, `MOD_SHUTDOWN` y `SHUTDOWN_COMPLETED`; se notifican a los buses de eventos de los mods activos.
- Un classloader aislado por mod, detección de IDs duplicados e informes de errores individuales.
- Eventos de ciclo de vida: mods descubiertos, mod inicializado, mod fallido y runtime listo.
- Bus de eventos síncrono y seguro para uso entre hilos, con suscripciones a clases, superclases e interfaces; las notificaciones respetan el orden de suscripción.
- Integración inicial con Fabric para Minecraft Java 26.3.\n- Botón pixelado de Crafter en el menú principal, junto a los iconos de Accesibilidad, Idioma y Amigos.\n- Pantalla real «Lista de mods» con búsqueda, filtros, paginación y activación/desactivación persistente de mods del jugador.\n- Instalador gráfico experimental que prepara un perfil Crafter para Minecraft Java 26.3.
- Compilación y pruebas automatizadas con GitHub Actions usando Java 25 y Gradle 9.1.0.

## Estado real de compatibilidad

La integración visual inicial para Fabric 26.3 ya está añadida al código: el botón del menú principal abre una pantalla de lista de mods conectada a `ModListManager`. La compilación de GitHub Actions y una prueba dentro del cliente real siguen siendo necesarias antes de considerar esta integración verificada. El núcleo propio todavía no ofrece todos los hooks de juego, registros de bloques/ítems/entidades ni compatibilidad con mods de otros modloaders.

El instalador y el perfil de lanzamiento siguen siendo experimentales y no deben considerarse verificados hasta probar una instalación limpia con Minecraft 26.3.

Los mods existentes de Fabric, Forge, NeoForge y Quilt todavía **no son compatibles**. Cada plataforma necesita un adaptador propio y una integración específica por versión. No se promete compatibilidad universal automática.

## Requisitos de desarrollo

- JDK 25.
- Gradle 9.1.0 o compatible.
- Minecraft Java 26.3 instalado mediante el Launcher oficial para las pruebas de integración.

## Compilar y probar

    gradle clean test build

El JAR de Fabric se genera en `build/libs/Crafter-0.1.1.jar`.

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

Coloca el JAR en la carpeta `mods/`. Crafter buscará sus metadatos, resolverá las dependencias y cargará primero los mods requeridos. La propiedad opcional `depends` acepta IDs separados por comas; si falta una dependencia, hay un ciclo o el requisito falla al inicializarse, el mod dependiente se omite con un motivo registrado. Después creará su classloader y llamará a `onInitialize`. El contexto ofrece el logger, la versión de Crafter, la carpeta de mods y el bus de eventos. El bus entrega cada evento a los listeners registrados para su clase concreta o para cualquier superclase/interfaz compatible, respetando el orden en que se suscribieron.

Crafter emite `SHUTDOWN_STARTED`, llama a `onShutdown` en orden inverso, publica `MOD_SHUTDOWN` y finalmente emite `SHUTDOWN_COMPLETED`. Libera el classloader del mod incluso si su callback falla. Las suscripciones se pueden cancelar llamando a `close()` sobre el objeto devuelto por `subscribe`; al terminar el apagado, el bus se cierra y elimina sus listeners.

## Próximas etapas

1. Corregir y verificar el arranque desde el Launcher oficial en Minecraft 26.3.
2. Integrar hooks reales del juego.
3. Probar en el cliente Minecraft 26.3 el botón del menú principal y la pantalla de lista de mods añadidos para Fabric.
4. Añadir registros de bloques, objetos, entidades y pantallas.
4. Implementar adaptadores para Fabric, Forge, NeoForge y Quilt.
5. Completar el instalador, selector de idiomas y diagnóstico dentro del juego.
6. Adaptar y probar la integración para Minecraft Java 26.4.

Crafter sigue en desarrollo. Haz copias de seguridad de tus mundos antes de probar compilaciones experimentales.
