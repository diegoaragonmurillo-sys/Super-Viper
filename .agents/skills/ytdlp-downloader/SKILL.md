---
name: ytdlp-downloader
description: Integración de youtubedl-android (yt-dlp + FFmpeg) para analizar enlaces, descargar video o solo audio con progreso y guardar en Descargas. Úsala cuando implementes o depures descargas, extracción de metadatos, guardado en MediaStore o actualización de yt-dlp.
---

# Motor de Descargas `yt-dlp` + `FFmpeg` (`Super_Viper`)

Guía técnica para integrar y operar `youtubedl-android` en Android (`minSdk = 26`).

## 1. Dependencia Mantenida (Maven Central)

El artefacto activamente mantenido se publica en **Maven Central** bajo el grupo `io.github.junkfood02.youtubedl-android` (no usar el antiguo grupo `com.github.yausername` de JitPack):

```kotlin
// En gradle/libs.versions.toml -> versión estable 0.18.1
implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
```

### Configuración Obligatoria de Empaquetado
Los binarios nativos de Python, `yt-dlp` y `FFmpeg` deben extraerse al instalar el APK:
1. En `AndroidManifest.xml` dentro de `<application>`:
   `android:extractNativeLibs="true"`
2. En `app/build.gradle.kts` dentro de `android { ... }`:
   ```kotlin
   packaging {
       jniLibs {
           useLegacyPackaging = true
       }
   }
   ```

## 2. Inicialización Segura

- Inicializar **una sola vez** en `SuperViperApp.onCreate()` dentro de una corrutina en `Dispatchers.IO` (nunca en el hilo principal):
  ```kotlin
  YoutubeDL.getInstance().init(this)
  FFmpeg.getInstance().init(this)
  ```
- Exponer el estado de inicialización (`Initializing`, `Ready`, `Error`) mediante `StateFlow` para que la UI impida lanzar análisis o descargas antes de que el motor esté listo.

## 3. Análisis de Enlace (`getInfo`)

- Validar primero que la URL tenga formato `http://` o `https://` (`Patterns.WEB_URL` / `Uri.parse`).
- Ejecutar `YoutubeDL.getInstance().getInfo(url)` en `Dispatchers.IO`.
- Extraer del `VideoInfo`:
  - `title` (título del video/audio).
  - `thumbnail` (URL de la miniatura para mostrar con Coil).
  - `duration` (duración en segundos).
  - `extractor` / `uploader` y lista resumida de formatos disponibles si aplica.

## 4. Descarga de Video o Solo Audio con Progreso

Descargar primero a un directorio temporal privado de la app (`context.cacheDir/downloads_tmp`) con nombre único, reportando el progreso `(progress: Float, etaInSeconds: Long, line: String)` al callback de `YoutubeDL.getInstance().execute(request, processId, callback)`:

- **Modo Video (MP4)**:
  - `-f "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/b"`
  - `--merge-output-format mp4`
  - `-o "<tempDir>/%(title).80s_%(id)s.%(ext)s"`
- **Modo Solo Audio (MP3)**:
  - `-x`
  - `--audio-format mp3`
  - `--audio-quality 0`
  - `-o "<tempDir>/%(title).80s_%(id)s.%(ext)s"`
- Añadir `--no-playlist` por defecto para descargar únicamente el enlace indicado de forma rápida y predecible.

## 5. Guardado en Carpeta de Descargas

Una vez terminada la descarga en caché:
- **Android 10+ (API 29+)**: insertar en `MediaStore.Downloads.EXTERNAL_CONTENT_URI` con `DISPLAY_NAME`, `MIME_TYPE` (`video/mp4` o `audio/mpeg`), `RELATIVE_PATH = "${Environment.DIRECTORY_DOWNLOADS}/SuperViper"` e `IS_PENDING = 1`, copiar los bytes del archivo temporal y actualizar `IS_PENDING = 0`.
- **Android 8–9 (API 26–28)**: copiar el archivo a `Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)/SuperViper` (previo permiso `WRITE_EXTERNAL_STORAGE`) y notificar al `MediaScannerConnection`.
- Eliminar siempre el archivo temporal de `cacheDir` en un bloque `finally`.

## 6. Actualización de `yt-dlp` y Manejo de Fallos

- **Actualización**: ejecutar `YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)` en `Dispatchers.IO` desde un botón en la app cuando un sitio cambie su extractor; interpretar `UpdateStatus.DONE` y `UpdateStatus.ALREADY_UP_TO_DATE`.
- **Mapeo de errores a mensajes en español**:
  - URL vacía o sin esquema `http/https` -> *"Ingresa un enlace válido que comience con http:// o https://."*
  - Sin conectividad (`UnknownHostException`, `ConnectException`, `SocketTimeoutException` o error de DNS en salida de `yt-dlp`) -> *"No hay conexión a internet o el servidor tardó demasiado en responder."*
  - Sitio no soportado (`Unsupported URL`) -> *"Este sitio o enlace no es compatible con yt-dlp."*
  - Video privado, eliminado o con restricción -> *"El contenido no está disponible o requiere iniciar sesión."*
  - Error de extracción/postproceso (`FFmpeg` / formato) -> *"No se pudo procesar el archivo multimedia. Intenta actualizar yt-dlp."*
