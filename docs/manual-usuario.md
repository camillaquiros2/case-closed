# Manual de usuario

**Detective de mesa** es un juego de investigación. El jugador revisa el escritorio, la escena, los testimonios y los expedientes, y cierra el caso con una acusación.

Este archivo es el manual del proyecto. La sección [Cómo se juega](#cómo-se-juega) queda para el recorrido del jugador (requisito R21): ahí se describe, pantalla por pantalla, qué se toca durante una partida. Las dos secciones siguientes cubren la arquitectura del sistema y la declaración de inteligencia artificial generativa.

## Cómo se juega

Esta sección la completa el requisito R21, en este mismo archivo, para no partir el manual en dos documentos.

El recorrido previsto es: menú, escritorio, teléfono, expedientes, sospechosos, escena y acusación. Al integrarlo, conviene enlazar aquí el [manual de instalación](manual-instalacion.md) para quien todavía no tiene el juego corriendo.

## Arquitectura del sistema

El juego es un proyecto Kotlin Multiplatform. Tres aplicaciones arrancan el mismo código y no contienen reglas del caso:

| Módulo | Rol |
| --- | --- |
| `androidApp` | Actividad Android. Llama a `launchCaseClosedGame`. |
| `desktopApp` | Ventana de escritorio. Llama a `launchCaseClosedGame`. |
| `webApp` | Entrada de navegador. Llama a `launchCaseClosedGame`. |
| `shared` | Interfaz, motor, estado, casos y guardado. |

Dentro de `shared` la dependencia baja de capa en capa. Las pantallas no editan la investigación: piden un comando a `GameEngine`. Solo el motor reemplaza `GameState` y lo escribe en `GameSaves`.

![Arquitectura de Detective de mesa. Arriba, androidApp, desktopApp y webApp. En shared: presentación, dominio, estado y datos, e infraestructura, con la columna de arranque al lado. Abajo, el almacén local y los recursos.](img/arquitectura.png)

### Capas y relaciones

1. **Capa de interfaz (`ui`).** `Navigator` y las pantallas del escritorio, la escena, las personas, los expedientes y la acusación. Envían comandos a `GameEngine` y leen el estado que el motor ya preparó.
2. **Capa de aplicación (`GameEngine`).** Aplica el comando, sustituye `GameState` y guarda el resultado. También consulta `InvestigationRules` para saber qué se puede descubrir o preguntar.
3. **Capa de estado y reglas.** `GameState` es lo que el juego sabe ahora: caso abierto, progresión e investigación. `InvestigationRules` son ediciones puras de esa investigación. El motor les pasa los datos; las reglas no dibujan pantallas.
4. **Capa de datos.** `CaseCatalog` (`data`) tiene los casos jugables, hoy el caso 001 y el caso 002. `GameState` pide ahí el caso activo. `GameSaves` carga y guarda la progresión y la investigación de cada caso. `NativeGameSaves` es la implementación: almacén de KorGE (archivo en escritorio, preferencias en Android, `localStorage` en el navegador).

`InvestigationRules` también busca en `CaseCatalog` el texto de una pista cuando una nota o un extracto tiene que coincidir con ella. Esa lectura no escribe el guardado. Quien persiste es `GameEngine`.

## Anexo. Uso de inteligencia artificial generativa

El equipo usó IA generativa como apoyo de programación y de redacción. El código que quedó en el repositorio lo revisó una persona del equipo antes de integrarlo. La IA no sustituye la decisión de qué pruebas cierran un caso: `requiredEvidenceIds` y `evaluateIndictment` siguen siendo la regla del veredicto.

### 1. Herramientas usadas

- **Cursor**, con el agente de código del IDE, sobre el repositorio local (`shared`, `androidApp`, `desktopApp`, `webApp` y `docs/`). Los commits asistidos quedan marcados con `Co-authored-by: Cursor`.
- **ChatGPT**, asistente de conversación, sobre el módulo `shared` y los documentos de `docs/`.
- **Claude**, asistente de conversación, sobre el módulo `shared` y los documentos de `docs/`.

### 2. Tareas en las que ayudaron

- Rehacer la acusación para que use notas, expedientes vinculados, respuestas guardadas y extractos, en lugar de leer el tablero de corcho.
- Añadir el diálogo de tipo de evidencia, la elección de contradicción y el párrafo de **Analizar hipótesis**.
- Ajustar el lector de expedientes de la escena (lectura, modo de marcado y envío como evidencia) y las guías de primera visita.
- Escribir el [manual de instalación](manual-instalacion.md): clonar, compilar, `jvmTest`, Android y la publicación del APK.
- Redactar este anexo y el diagrama de arquitectura de la sección anterior.
- Proponer y revisar pruebas de `shared` (`LogicTest`, `EngineTest`) y corregir errores de compilación señalados por Gradle.

### 3. Ejemplo breve de prompt

Prompt usado para el párrafo de la hipótesis, abreviado:

> Rediseñemos la sección de acusación. Al marcar una evidencia se elige su tipo en un diálogo. Si el tipo es contradicción, otro diálogo pide cuál. Junto a presentar la acusación, un botón «Analizar hipótesis» compara lo reunido con el expediente y responde en un párrafo: «Buenas evidencias» si hay al menos dos, y qué falta para probar con qué lo mató y cómo.

La respuesta del agente se leyó en el juego y en `jvmTest` antes de quedar en la rama.
