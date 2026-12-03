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

# Case Closed — Manual de usuario

**Guía del jugador**

*Todo culpable deja rastro*

Proyecto de Ingeniería del Software 4 · Universidad CENFOTEC · 2026
Equipo LOSS: Zachary Hernández Valverde, Camilla Quirós Torres, Sebastián López Ocampo

---

## Contenido

1. [¿Qué es Case Closed?](#1-qué-es-case-closed)
2. [Historia del caso](#2-historia-del-caso)
3. [Personajes y sospechosos](#3-personajes-y-sospechosos)
4. [Controles táctiles](#4-controles-táctiles)
5. [Interfaz](#5-interfaz)
6. [Mecánicas de juego](#6-mecánicas-de-juego)
7. [Teoría final y cierre del caso](#7-teoría-final-y-cierre-del-caso)
8. [Consejos para investigar](#8-consejos-para-investigar)
9. [Diagrama de arquitectura](#9-diagrama-de-arquitectura)
10. [Anexo A. Declaración de uso de IAG](#anexo-a-declaración-de-uso-de-iag)

---

## 1. ¿Qué es Case Closed?

Case Closed es un juego de detectives para celular. No hay tiempo límite ni reflejos de por medio: lees expedientes, interrogas a los sospechosos, registras la escena del crimen y, cuando creas saber quién fue, presentas una acusación con pruebas.

Está pensado para sesiones cortas. Todo se guarda solo en el dispositivo, así que puedes salir a mitad de un interrogatorio y seguir después en el mismo punto.

Cada caso es un expediente nuevo. Al cerrar uno, se desbloquea el siguiente.

---

## 2. Historia del caso

**Expediente CC-1924-014 · El envenenamiento de la Mansión Blackwood**
*Mansión Blackwood, Devon · 14 de noviembre de 1924*

Lord Arthur Blackwood aparece muerto sobre el escritorio de su estudio poco después de las once de la noche. La forense sospecha de un veneno vegetal de acción rápida. Esa misma medianoche Arthur iba a firmar un testamento nuevo, y cuatro personas seguían dentro de la casa.

El inspector sella la mansión: nadie sale hasta que se sepa qué mano tocó la copa. Tú recibes el caso en tu escritorio con los informes, las declaraciones y los primeros objetos ya en el casillero.

La historia se cuenta al empezar, frase por frase, en la pantalla de introducción. Si quieres volver a leerla, toca el encabezado del escritorio (**Ver historia**).

![Introducción del caso](img/02-intro.png)

---

## 3. Personajes y sospechosos

### Sospechosos

| Sospechoso | Quién es | Lo que se sabe al inicio |
|---|---|---|
| **Lady Eleanor Blackwood** · *La Viuda* | Señora de la mansión | Casada con Arthur por veintidós años. Dice que pasó la noche en el invernadero. |
| **Julian Vance** · *El Sobrino* | Caballero desempleado | Tiene deudas y esperaba una herencia que el nuevo testamento le quitaba. Jura que estuvo encerrado en la sala de billar. |
| **Morris Graves** · *El Mayordomo* | Mayordomo de la casa | Lleva diecinueve años sirviendo. Sirvió el brandy y fue quien encontró el cuerpo. |
| **Dr. Alistair Reid** · *El Médico* | Médico de la familia | Controla el tónico cardíaco de Arthur y carga un maletín negro. |

![Sospechosos](img/07-sospechosos.png)

### Otros personajes

* **Lord Arthur Blackwood**: la víctima.
* **Inspector Harlan Crowe**: te llama al teléfono con las primeras instrucciones.
* **Forense Ada Quinn**: te pasa los resultados del examen del cuerpo.

---

## 4. Controles táctiles

El juego se controla solo con el dedo. En computadora (versión de escritorio) el clic del mouse hace lo mismo que un toque.

| Gesto | Para qué sirve |
|---|---|
| **Tocar** | Abrir objetos del escritorio, elegir sospechosos, hacer preguntas, entrar a una zona de la escena, presionar botones. |
| **Arrastrar hacia arriba o abajo** | Desplazarse en listas y expedientes largos. |
| **Arrastrar sobre el texto** (modo marca) | Subrayar una frase de un expediente. La bolita de arriba marca el inicio y la de abajo el final. |
| **Arrastrar una ficha** | Mover fichas dentro del tablero. |
| **Tocar fuera de una ventana** | Cerrar algunas ventanas emergentes. |
| **Teclado del celular** | Solo aparece cuando escribes una nota. |

Botones que se repiten en casi todas las pantallas:

* **Volver**: regresa a la pantalla anterior sin perder lo que estabas viendo.
* **Al escritorio**: te devuelve al escritorio desde cualquier punto.
* **Siguiente / Saltar / Entendido**: avanzan o cierran las guías y el tutorial.

La pantalla usa una resolución virtual vertical de 720 × 1280 que se escala al celular. En pantallas más largas pueden verse franjas oscuras arriba y abajo; es normal.

---

## 5. Interfaz

### 5.1 Menú principal

Es lo primero que ves al abrir el juego. Muestra el título, el caso activo y botones grandes:

* **Iniciar juego**: abre el caso por primera vez y muestra la introducción. Si ya habías empezado, el botón cambia a **Continuar** y te lleva directo al escritorio.
* **Reiniciar caso**: aparece solo si el caso ya está empezado. Pide confirmación y borra el tablero, las notas, las marcas, las entrevistas y las pruebas halladas de ese caso. Los casos ya resueltos siguen resueltos.
* **Tutorial**: explica el juego paso a paso.
* **Salir**: cierra el juego (no aparece en la versión web).

Los créditos del equipo están fijos al pie del menú.

![Menú principal](img/01-menu.png)

### 5.2 Tutorial

Once pasos cortos, uno por cada parte del escritorio, con imágenes del propio juego. Avanzas con **Siguiente**, retrocedes con **Anterior** y terminas con **Entendido**. Siempre está disponible desde el menú.

![Tutorial](img/03-tutorial.png)

### 5.3 Guías rápidas

Aparte del tutorial, la primera vez que entras a cada pantalla (escritorio, escena, sospechosos, acusación, etc.) aparece una **guía rápida**. Oscurece el fondo, señala cada parte con una ventanita y resalta la palabra clave. Avanzas con **Siguiente**, terminas con **Entendido** o la cierras con **Saltar**. Después de verla una vez no vuelve a salir, salvo que reinicies el caso.

![Guía rápida del escritorio](img/17-guia-rapida.png)

### 5.4 Escritorio

Es la pantalla central del juego. Todo el caso está sobre la mesa y cada objeto se abre con un toque.

| Elemento | Qué contiene |
|---|---|
| **Encabezado** | Número y título del caso, lugar y fecha. Tócalo para volver a leer la historia. Dice **CERRADO** si ya resolviste el caso. |
| **Casos** | Archivo de casos desbloqueados. Desde aquí cambias de expediente o vuelves al **Menú principal**. |
| **Teléfono** | Transcripciones del inspector y la forense. Un número rojo indica las llamadas sin leer. |
| **Expedientes** | Informes, certificados, declaraciones y memorandos del caso. |
| **Sospechosos** | Fichas de las personas de interés para interrogarlas. |
| **Casillero** | Pruebas físicas encontradas. |
| **Bitácora** | Registro de todas tus pistas, con su origen. |
| **Tablero** | Corcho donde armas tu teoría con fichas e hilo rojo. |
| **Acusación** | Donde nombras al culpable y presentas las pruebas. |
| **Visitar la escena** | Te lleva al lugar del crimen. |

Abajo del escritorio se repite el resumen del caso y el nombre de la víctima.

![Escritorio](img/04-escritorio.png)

### 5.5 Escena del crimen

La escena es el estudio de la mansión, visto desde arriba. Se divide en zonas que puedes tocar: **Escritorio**, **Maletín** y **Sillón**. Si prefieres, abres la lista de zonas y eliges por nombre.

Dentro de cada zona tocas lo que te llame la atención. Al elegir un objeto aparecen tres botones a su lado:

1. **Preguntar a una persona**: eliges a un sospechoso y le preguntas por ese objeto.
2. **Expedientes**: lees los documentos que tienen que ver con el objeto y puedes marcar una frase para vincularla.
3. **Notas mentales**: escribes lo que piensas de ese objeto.

Con **Ver conexiones** ves qué personas, expedientes o frases ya uniste a ese objeto, y con **Añadir conexión** sumas otra.

![Mapa de la escena](img/09-escena-mapa.png)
![Objeto de la escena con sus tres botones](img/10-escena-objeto.png)

### 5.6 Registro de pistas (Bitácora)

Reúne todo lo que has descubierto, agrupado en **Pruebas**, **Extractos** y **Testimonio**. Cada pista dice de dónde salió (documento y sección, zona de la escena o sospechoso y pregunta).

Toca una pista para seleccionarla y luego:

* **Ver origen** te lleva a la fuente. Al volver, la lista sigue donde la dejaste.
* **Al tablero** la fija en el corcho. Si ya está fijada, se ve en amarillo con la etiqueta **EN EL TABLERO** y el botón cambia a **Abrir tablero**.

![Bitácora de pistas](img/12-bitacora.png)

### 5.7 Tablero (board)

El tablero es tu espacio para pensar. Abajo tienes una bandeja con todo lo que puedes fijar, filtrado por **Todos**, **Sospechosos**, **Objetos** y **Citas**.

* Toca un elemento de la bandeja para fijarlo como ficha.
* Arrastra las fichas para ordenarlas.
* **Enlazar**: tocas una ficha y luego otra para unirlas con hilo rojo.
* **Cortar**: suelta los hilos de la ficha seleccionada.
* **Abrir**: muestra el contenido y el origen de la ficha.
* **Quitar**: la saca del tablero.

Cada ficha puede llevar su propia nota o hipótesis.

![Tablero](img/13-tablero.png)

---

## 6. Mecánicas de juego

### 6.1 Leer el teléfono

Las llamadas del inspector y la forense suelen traer datos que no están en otro lado. Revisa el teléfono cuando veas el número rojo.

![Teléfono](img/05-telefono.png)

### 6.2 Explorar la escena

Entra con **Visitar la escena**, recorre las zonas y toca los objetos. Lo que recoges pasa al **Casillero**. Si en una zona ya no queda nada, el juego te lo dice.

Cuando encuentras algo nuevo aparece un aviso dorado arriba de la pantalla: **¡Objeto descubierto!**

### 6.3 Conseguir pistas

Hay tres tipos de pista:

| Tipo | Cómo se consigue |
|---|---|
| **Prueba** | Un objeto que encontraste en la escena o que ya estaba en el casillero. |
| **Extracto** | Una frase que marcaste en un expediente. |
| **Testimonio** | Una respuesta de un sospechoso que guardaste. |

Para marcar un extracto: abre un expediente, toca **Marcar texto** y arrastra sobre la frase. Puedes dejarle una nota. La frase queda guardada en la Bitácora y se puede **Enviar como evidencia**.

![Expediente con una frase marcada](img/06-expedientes.png)

En el **Casillero** cada prueba tiene su descripción, los hallazgos del laboratorio, documentos relacionados y tus notas. Desde ahí también puedes **Fijar al tablero**.

![Casillero](img/11-casillero.png)

### 6.4 Interrogar sospechosos

Abre **Sospechosos** y toca una ficha para entrar al interrogatorio. Verás su ocupación, lo que se sabe de él y su coartada, y debajo la lista de preguntas.

* Elige una pregunta y lee la respuesta.
* Si la respuesta te sirve, tócala en **Guardar como evidencia** para usarla en la acusación.
* Si en la respuesta se menciona un objeto, esa palabra se puede tocar y te lleva a la escena.
* Las preguntas que ya hiciste quedan en **Ya respondidas**.
* **Reiniciar entrevista** borra ese interrogatorio para empezarlo de nuevo.

Algunas preguntas no están disponibles al inicio. Aparecen cuando encuentras la pista correcta, y el juego te avisa con **¡Nueva pregunta disponible!**

![Interrogatorio](img/08-interrogatorio.png)

### 6.5 Detectar contradicciones

Los sospechosos no siempre dicen la verdad. Una contradicción aparece cuando lo que alguien declara choca con otra declaración, con un informe o con una prueba física. Por ejemplo, alguien que asegura no haber entrado a un lugar mientras otra persona dice haberlo visto ahí.

Para trabajar una contradicción:

1. Encuentra las dos piezas que chocan y guárdalas (extracto, testimonio o prueba).
2. Fíjalas en el tablero y únelas con hilo rojo para no perderlas de vista.
3. En la acusación, márcalas con el tipo **Contradicción** y elige cuál de las contradicciones del caso estás señalando.

---

## 7. Teoría final y cierre del caso

Cuando creas tener al culpable, abre **Acusación** desde el escritorio.

![Pantalla de acusación](img/14-acusacion.png)

1. **Nombra al acusado.** Arriba están los rostros de los cuatro sospechosos. Toca al que vas a acusar; queda enmarcado en dorado.
2. **Elige las pruebas.** Abajo está todo lo que reuniste. Filtra por **todos**, **objetos**, **personas** o **expedientes**. Toca cada ficha que sostiene tu teoría y dale un tipo: **Material**, **Testimonio**, **Extracto**, **Motivo** o **Contradicción**. Con **Añadir respuesta** traes lo que dijo un sospechoso aunque no lo hayas guardado antes.
3. **Analiza la hipótesis.** El botón **Analizar hipótesis** lee tus pruebas y te dice en palabras simples qué demuestran y qué falta todavía: quién estuvo ahí, con qué se cometió el crimen y cómo. Necesitas al menos dos pruebas.
4. **Presenta la acusación.** Toca **Presentar acusación** y confirma.

![Análisis de la hipótesis](img/15-hipotesis.png)

**Resultado**

* **Caso cerrado**: acertaste al culpable y tus pruebas lo sostienen. El caso queda sellado y se desbloquea el siguiente expediente en **Casos**.
* **Expediente devuelto**: el jefe rechaza la acusación y te da una pista de qué revisar. Tus notas y tu tablero siguen intactos; tocas **Seguir investigando** y lo intentas otra vez.

![Resultado de la acusación](img/16-resultado.png)

---

## 8. Consejos para investigar

* Lee primero el teléfono y la introducción; ahí está el marco de todo.
* Marca frases con horas, nombres y cantidades. Suelen ser las que después chocan entre sí.
* Pregunta a cada sospechoso por los objetos de la escena, no solo las preguntas de su lista.
* Si una pregunta no aparece, te falta una pista. Vuelve a la escena o a los expedientes.
* Usa **Analizar hipótesis** antes de acusar: te dice qué hueco tiene tu teoría.
* No hay castigo por fallar. Un expediente devuelto solo significa que hay que seguir buscando.

---

## 9. Diagrama de arquitectura

<!-- R22 (#44): Zachary agrega aquí el diagrama y su explicación. No mover el título de esta sección. -->

<img width="886" height="1024" alt="arquitectura" src="https://github.com/user-attachments/assets/d7a9eafc-d969-4ae0-b365-2254b517f02e" />

*Pendiente: diagrama de capas, componentes principales y dependencias (R22).*

---

## Anexo A. Declaración de uso de IAG

El equipo usó IA generativa como apoyo de programación y de redacción. El código que quedó en el repositorio lo revisó una persona del equipo antes de integrarlo. La IA no sustituye la decisión de qué pruebas cierran un caso: `requiredEvidenceIds` y `evaluateIndictment` siguen siendo la regla del veredicto.
### 1. Herramientas usadas
- **Cursor**, con el agente de código del IDE, sobre el repositorio local (`shared`, `androidApp`, `desktopApp`, `webApp` y `docs/`).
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
### 3. Ejemplo breve de prompt
Prompt usado para el párrafo de la hipótesis, abreviado:
> Rediseñemos la sección de acusación. Al marcar una evidencia se elige su tipo en un diálogo. Si el tipo es contradicción, otro diálogo pide cuál. Junto a presentar la acusación, un botón «Analizar hipótesis» compara lo reunido con el expediente y responde en un párrafo: «Buenas evidencias» si hay al menos dos, y qué falta para probar con qué lo mató y cómo.
La respuesta del agente se leyó en el juego y en `jvmTest` antes de quedar en la rama.

Prompt usado para una mejora de la escena, abreviado:
> para la sección de expedientes en la vista de escena necesito lo siguiente:
Hacer el botón de editar más grande.
Necesitamos hacer una unión de marcar y ver expediente en uno solo. Por lo cuál, el darle click a algo subrayado, aparezca el botón abajo de Marcar frase, o Enviar como evidencia con el tipico icono.
También puedes subrayas como en la sección de marcar frase si quiere marcar algo fuera de eso.
Añade un texto abajo de cada expediente subrayado que diga que el expediente es menciona el objeto. 
El botón de muestra directamente la lista de expediente, siendo los botones dentro de los expedientes el paso final para cerrar el dialog y añadir ese extracto o enviarlo como evidencia (y añadirlo como extracto).
