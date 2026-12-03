# Manual de instalación, pruebas y publicación

Guía para clonar, compilar, probar y correr **Detective de mesa** (`CaseClosed`) desde cero, y para dejar el APK en GitHub Releases.

Repositorio: [camillaquiros2/case-closed](https://github.com/camillaquiros2/case-closed)

El juego es un proyecto Kotlin Multiplatform. El código compartido está en `shared`. Hay dos aplicaciones que se pueden correr:

| Módulo | Para qué sirve |
| --- | --- |
| `desktopApp` | Juego de escritorio (Windows, macOS o Linux) |
| `androidApp` | Aplicación Android, emulador o APK |
| `shared` | Lógica del juego y pruebas `jvmTest` |

No hay target de iOS. Esta guía no incluye Xcode.

## 1. Requisitos

Instala esto antes de clonar.

| Pieza | Versión que usa este repo | Notas |
| --- | --- | --- |
| Git | Actual | Para clonar |
| JDK | **21** | Temurin o Azul. El toolchain del proyecto es 21 |
| Android Studio | Actual, con AGP 9.3 | Hace falta para el emulador y el SDK |
| Android SDK | compileSdk / targetSdk **37**, minSdk **24** | Lo instala el SDK Manager |
| Gradle | **9.8.1** | No se instala aparte: lo baja `gradlew` |
| GitHub CLI (`gh`) | Actual | Solo para publicar el Release desde la terminal |

Versiones fijas del código, por si hay que comparar un error:

- Kotlin `2.4.20`
- Android Gradle Plugin `9.3.3`
- KorGE `6.0.0`
- `applicationId`: `com.caseclosed.deskdetective`

JDK 17 no alcanza: Android y el módulo de escritorio compilan a Java 21 (`jvmToolchain(21)`, `JvmTarget.JVM_21`). JDK 25 tampoco sirve como JDK del proyecto. El detalle está en [Problemas comunes](#7-problemas-comunes).

Comprueba el JDK en una terminal nueva:

```bash
java -version
```

La primera línea tiene que decir versión **21**. Si dice 17, 25 u otra, cambia `JAVA_HOME` antes de seguir.

En Android Studio: **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** y elige el JDK 21.

## 2. Clonar y configurar

```bash
git clone https://github.com/camillaquiros2/case-closed.git
cd case-closed
```

Abre **la carpeta raíz** del clon en Android Studio (`case-closed`, la que contiene `settings.gradle.kts`). No abras solo `androidApp` ni `shared`.

En el primer sync, Android Studio crea `local.properties` con la ruta del SDK. Ese archivo no se sube a git. Si compilas solo por terminal y el sync no lo creó, créalo a mano en la raíz:

```properties
sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
```

En macOS suele ser `sdk.dir=/Users/TU_USUARIO/Library/Android/sdk`.

La primera compilación descarga Gradle 9.8.1 y, si hace falta, el JDK 21 del toolchain (Azul, vía Foojay). Hace falta internet. No uses `--offline`.

En Windows los comandos de este manual usan `gradlew.bat`. En macOS y Linux usa `./gradlew` en el mismo sitio.

## 3. Escritorio (JVM)

Desde la raíz del repo:

```bat
gradlew.bat :desktopApp:run
```

```bash
./gradlew :desktopApp:run
```

Se abre la ventana del juego (retrato, 720×1280). La primera vez tarda más porque baja dependencias.

Para solo comprobar que compila, sin abrir la ventana:

```bat
gradlew.bat :desktopApp:compileKotlin
```

## 4. Android

### 4.1 Preparar el SDK y el emulador

En Android Studio, **SDK Manager**:

1. **SDK Platforms:** Android API 37. Si no aparece, instala la API más alta disponible y una imagen de sistema de API 35 o superior. El `minSdk` es 24, así que un emulador de API 24 o mayor puede instalar la app.
2. **SDK Tools:** Android SDK Build-Tools, Android SDK Platform-Tools y Android Emulator.

Crea un dispositivo en **Device Manager**. Un teléfono en vertical es el formato del juego. Arranca el emulador y espera a que llegue a la pantalla de inicio.

Comprueba que la terminal lo ve:

```bat
%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe devices
```

Tiene que aparecer una línea con el estado `device`. Si dice `unauthorized`, acepta la depuración en la ventana del emulador.

### 4.2 Correr en el emulador desde Android Studio

1. Arriba, elige la configuración `androidApp`.
2. Elige el emulador que ya está encendido.
3. Pulsa **Run**.

Android Studio instala `com.caseclosed.deskdetective` y abre el juego.

### 4.3 Correr en el emulador desde la terminal

Con el emulador encendido, o un teléfono con depuración USB:

```bat
gradlew.bat :androidApp:installDebug
```

```bash
./gradlew :androidApp:installDebug
```

Luego abre **Detective de mesa** en el dispositivo.

### 4.4 Generar el APK

APK de depuración, firmado con el keystore de debug de tu máquina. Es el que se puede instalar y el que se sube a Releases si el equipo no tiene un keystore de publicación:

```bat
gradlew.bat :androidApp:assembleDebug
```

El archivo queda en:

```text
androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

APK de release. Este módulo **no tiene firma de release** configurada, así que el resultado no se puede instalar en un teléfono:

```bat
gradlew.bat :androidApp:assembleRelease
```

```text
androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk
```

Para la entrega del curso usa el APK **debug**. Para una tienda haría falta un keystore propio y un `signingConfig` de release; eso queda fuera de esta guía.

Instalar el APK debug en un emulador ya encendido, sin pasar por Android Studio:

```bat
%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe install -r androidApp\build\outputs\apk\debug\androidApp-debug.apk
```

## 5. iOS

No aplica. `shared/build.gradle.kts` no declara un target `ios` y el repositorio no trae un proyecto de Xcode. No hace falta macOS ni un simulador de Apple para compilar, probar ni jugar.

## 6. Pruebas unitarias (`jvmTest`)

Las pruebas de lógica viven en `shared/src/commonTest` y corren en la JVM. No hace falta emulador.

Todas:

```bat
gradlew.bat :shared:jvmTest
```

```bash
./gradlew :shared:jvmTest
```

Solo una clase, por ejemplo la de las reglas del caso:

```bat
gradlew.bat :shared:jvmTest --tests caseclosed.LogicTest
```

Solo un método:

```bat
gradlew.bat :shared:jvmTest --tests caseclosed.LogicTest.catalogIsConsistent
```

El informe HTML queda en:

```text
shared/build/reports/tests/jvmTest/index.html
```

Ábrelo en el navegador. Arriba dice el total y, si algo falló, el nombre de la prueba y la aserción.

`BUILD SUCCESSFUL` al final de la terminal es el resultado esperado. Los avisos `w:` del compilador no son fallos.

En Android Studio también puedes abrir `shared/src/commonTest/kotlin` y usar el ícono de play junto a una clase de prueba. Esa acción lanza el mismo `jvmTest`.

## 7. Problemas comunes

### JDK 25 no funciona

Si `java -version` muestra 25, no uses ese JDK para este proyecto. Gradle, el Android Gradle Plugin y el toolchain están probados con **JDK 21**. Con 25 el daemon o la compilación de Android se detienen (versión de clase no soportada, o el plugin rechaza el JDK).

Qué hacer:

1. Instala JDK 21 (Temurin o Azul).
2. Apunta `JAVA_HOME` a esa carpeta, no a la de la 25.
3. Abre una terminal nueva y confirma `java -version`.
4. En Android Studio, deja **Gradle JDK** en 21.
5. Vuelve a lanzar `gradlew.bat :desktopApp:run` o el sync.

JDK 17 tampoco sirve: el bytecode del proyecto es 21.

### El toolchain no descarga el JDK 21

La primera vez, Gradle puede pedir el JDK 21 a Foojay (`api.foojay.io`). Si no hay internet, o un firewall bloquea esa dirección, la descarga falla. Conéctate y repite el comando. No añadas `--offline`.

`gradle/gradle-daemon-jvm.properties` ya fija el daemon en Azul 21. No lo edites para “subir” a 25.

### No encuentra el SDK de Android

Síntoma: `SDK location not found`. Falta `local.properties` en la raíz, o `sdk.dir` apunta a una carpeta que no existe. Ábrelo y corrige la ruta. No subas ese archivo: está en `.gitignore`.

### El emulador no sale en `adb devices`

- El AVD tiene que estar encendido hasta la pantalla de inicio.
- En Windows, la virtualización (VT-x o AMD-V) tiene que estar activa en la BIOS.
- Si el estado es `unauthorized`, acepta el cuadro de depuración USB.
- Cierra otros emuladores y vuelve a ejecutar `adb devices`.

### `installDebug` no instala

Sin un dispositivo en estado `device`, Gradle compila y luego dice que no hay dispositivos. Enciende el emulador y repite. Si el APK de **release** no instala, es el esperado: está sin firmar. Usa el APK debug.

### La primera compilación falla a medias o se queda sin memoria

`gradle.properties` ya reserva 4 GB para Gradle. Cierra otros programas pesados y repite el mismo comando. Si un archivo de `shared/build` queda bloqueado en Windows, cierra Android Studio y el daemon, y vuelve a lanzar el comando:

```bat
gradlew.bat --stop
gradlew.bat :shared:jvmTest
```

## 8. Publicar el APK en GitHub Releases

El APK de la entrega es el debug generado en el paso 4.4.

### Desde la terminal

Hace falta [GitHub CLI](https://cli.github.com/) y permiso de escritura en el repositorio.

```bat
gh auth login
gradlew.bat :androidApp:assembleDebug
gh release create v1.0.0 androidApp/build/outputs/apk/debug/androidApp-debug.apk --repo camillaquiros2/case-closed --title "v1.0.0" --notes "APK debug de Detective de mesa. minSdk 24. Instalar en un emulador o teléfono con depuración USB."
```

`v1.0.0` coincide con `app.versionName` en `gradle.properties`. Si esa versión ya existe, usa otra etiqueta, por ejemplo `v1.0.1`.

Comprueba que el archivo aparece en:

[https://github.com/camillaquiros2/case-closed/releases](https://github.com/camillaquiros2/case-closed/releases)

### Desde la web

1. Entra al repositorio → **Releases** → **Draft a new release**.
2. Elige un tag, por ejemplo `v1.0.0`. Si no existe, créalo sobre la rama que el equipo ya revisó.
3. Título: `v1.0.0`.
4. En la descripción, indica que es el APK debug, el `minSdk` 24 y que se instala en emulador o teléfono.
5. Arrastra `androidApp-debug.apk` a los adjuntos.
6. Pulsa **Publish release**.

Quien descargue el APK lo instala con `adb install -r` o copiándolo al teléfono. Android puede pedir permiso para orígenes desconocidos porque no viene de una tienda.

## 9. Dejar esta guía en el repositorio

Este archivo es `docs/manual-instalacion.md`. Súbelo en un pull request hacia `main` y espera la revisión del equipo antes de mezclarlo. No lo subas directo a `main`.

Lista corta para quien revisa el PR:

- [ ] Con un JDK 21 limpio, `gradlew :desktopApp:run` abre el juego.
- [ ] `gradlew :shared:jvmTest` termina en `BUILD SUCCESSFUL` y el HTML de `jvmTest` abre.
- [ ] `gradlew :androidApp:installDebug` instala el juego en un emulador.
- [ ] `androidApp-debug.apk` está adjunto en GitHub Releases.
- [ ] El PR no incluye `local.properties` ni carpetas `build/`.
