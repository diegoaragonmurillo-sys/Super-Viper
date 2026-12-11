<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="Logo Super_Viper" width="140" />

# SUPER VIPER

**Descargador multimedia personal para Android — Video, Audio, Imágenes y Carruseles sin anuncios ni servidores externos.**

[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-00FFA3?style=for-the-badge&logo=android&logoColor=0A0E1A)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7C4DFF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-00E5FF?style=for-the-badge&logo=jetpackcompose&logoColor=0A0E1A)](https://developer.android.com/compose)
[![yt-dlp + FFmpeg](https://img.shields.io/badge/Motor-yt--dlp%20%2B%20FFmpeg-FF2BD6?style=for-the-badge)](https://github.com/yt-dlp/yt-dlp)
[![Sin Anuncios](https://img.shields.io/badge/100%25%20Local-Sin%20Anuncios-00FFA3?style=for-the-badge)](#)

[Características](#-características-principales) •
[Widgets y Ajustes](#-widgets-y-ajustes) •
[Plataformas](#-plataformas-compatibles) •
[Cómo funciona](#-cómo-funciona) •
[Instalación](#-instalación-y-compilación) •
[Arquitectura](#-arquitectura-y-stack-técnico)

</div>

---

## ⚡ ¿Qué es Super_Viper?

**Super_Viper** es una aplicación Android nativa construida con **Kotlin + Jetpack Compose** y una estética **cyberpunk / cristal neón**, diseñada para descargar **videos en MP4, audio en MP3/M4A, imágenes individuales y carruseles completos** directamente en tu teléfono, procesando todo en el propio dispositivo con `yt-dlp + FFmpeg` y sin publicidad, rastreadores ni backends externos.

---

## ✨ Características principales

- **🔍 Buscador integrado de YouTube**
  Escribe directamente el nombre de un video o canción en la barra principal para buscar resultados en YouTube con miniatura, canal y duración sin salir de la app.
- **🎬 Video MP4 con selector de calidad y peso estimado**
  Elige entre **Máxima**, **1080p**, **720p**, **480p** o **360p** viendo el **tamaño aproximado (`~42 MB`, `~18 MB`)** antes de descargar, con combinación automática de video + audio en MP4 mediante `FFmpeg`.
- **🎵 Audio en MP3 / M4A / FLAC / WAV + Bitrate + Portada cuadrada y Letras**
  Extrae música en **MP3**, **M4A** (`128 / 192 / 320 kbps`) o sin pérdida (**FLAC / WAV**). Incrusta automáticamente **carátula cuadrada `600×600` (ID3v2.3)**, artista/título, letra sincronizada (`.lrc` / `USLT` si está disponible) y guarda en **`Music/SuperViper`** para que aparezca con portada en cualquier reproductor de Android.
- **▶️ Reproductor integrado de Audio y Video**
  Escucha tus audios descargados desde el **mini-reproductor flotante** con ecualizador neón y reproduce videos en un visor nativo sin salir de Super_Viper.
- **🛠️ Estudio FFmpeg local (sin internet)**
  Convierte videos de tu galería a **MP3**, crea **GIFs animados (12 fps)** o **comprime MP4 a 720p para WhatsApp** directamente en tu teléfono usando el `FFmpeg` embebido.
- **📦 Descarga masiva (Modo Lote) y subcarpetas por plataforma**
  Pega varios enlaces (uno por línea) para encolarlos todos en un toque, y activa en Ajustes la organización automática en subcarpetas (`YouTube`, `Instagram`, `TikTok`, `X`, `Facebook`, `Reddit`).
- **🖼️ Imágenes individuales y carruseles (fotos o mixtos)**
  Analiza publicaciones con múltiples diapositivas (como carruseles de Instagram o galerías web), previsualiza cada elemento en un carrusel horizontal, selecciona los que quieras (o descarga uno por separado) y guarda automáticamente las fotos en **`Pictures/SuperViper`** para que aparezcan al instante en tu **Galería**.
- **🚀 Hoja flotante deslizable al compartir + Descarga en 1 toque**
  Comparte un enlace desde cualquier app (**Compartir → Super_Viper**) para abrir un *Bottom Sheet* flotante deslizable hacia abajo encima de la aplicación actual, con soporte opcional de **descarga automática en 1 toque** configurable en Ajustes.
- **⏭️ Saltar patrocinadores e intros en YouTube (SponsorBlock)**
  Activa en Ajustes el recorte automático de sponsors, intros, outros y autopromociones en videos de YouTube.
- **📡 Descarga en segundo plano con notificaciones**
  Pulsa **Segundo plano** en la hoja flotante (o deslízala hacia abajo) y sigue navegando mientras `DownloadForegroundService` completa la descarga con barra de progreso en vivo, botón **Cancelar** y acceso directo al archivo al finalizar.
- **🌐 Playlists completas y detector inteligente de portapapeles**
  Detecta enlaces de YouTube con lista para cargar la playlist completa en un toque, y reconoce URLs copiadas al volver a la app para analizarlas al instante.
- **📥 Cola de descargas FIFO y modo Solo Wi-Fi**
  Encola múltiples descargas mientras otra está en curso, elimina elementos pendientes cuando quieras y protege tus datos móviles activando **Solo Wi-Fi** en Ajustes.
- **✂️ Recorte de clips (Trim)**
  Define un rango `inicio`–`fin` (`mm:ss`) antes de descargar para guardar únicamente el fragmento exacto que necesitas.
- **🍪 Sesiones locales (Cookies vía WebView) + Fallback de Instagram Embed**
  Inicia sesión de forma 100 % local en YouTube, Instagram, TikTok, X o Facebook (incluso con botón directo en el aviso de error) para analizar contenido privado o con restricción de edad/audiencia sin compartir credenciales fuera del dispositivo.
- **🗂️ Historial con reproductor, compartir y limpieza inteligente**
  Consulta el almacenamiento acumulado, filtra por **Todos / Videos / Audio / Imágenes**, busca por título, reproduce o comparte archivos descargados al instante, detecta archivos borrados (`No encontrado`) y limpia registros huérfanos en un toque.
- **🎨 Temas de color, fondo personalizado, animaciones y widgets**
  Personaliza el estilo con **6 paletas neón**, coloca una **foto de tu galería como fondo** con control de oscurecimiento, disfruta transiciones y animaciones fluidas y controla todo desde **2 widgets** en tu pantalla de inicio.
- **🔄 Auto-actualizador de la app, canal Stable / Nightly y caché**
  La app verifica automáticamente **GitHub Releases** al iniciar o desde **Ajustes** y abre la descarga directa del APK exacto para tu arquitectura (`arm64-v8a`, etc.) sin perder tu historial ni temas; además permite actualizar `yt-dlp` entre canal **Stable / Nightly** y limpiar la caché temporal.

---

## 🧩 Widgets y Ajustes

- **Widget Barra rápida (4×1)**: pega el enlace del portapapeles y lánzalo directamente al analizador en un toque, con acceso rápido a **Historial**.
- **Widget Panel multimedia (4×2)**: muestra el contador total de descargas en vivo, el último archivo guardado y el desglose entre archivos multimedia e imágenes.
- **Pestaña Ajustes**:
  - **6 temas de color neón**: *Cyber Viper*, *Neon Crimson*, *Electric Ocean*, *Solar Amber*, *Royal Violet* y *Emerald Matrix*.
  - **Imagen de fondo personalizada**: selecciona cualquier imagen de tu galería y ajusta la opacidad del velo oscuro para mantener la legibilidad.
  - **Preferencias de descarga**: formato inicial (`MP4 / MP3 / M4A / FLAC / WAV`), bitrate de audio (`128 / 192 / 320 kbps`), calidad de video, Solo Wi-Fi, portadas/metadatos y letras en audio, subtítulos, organización por plataforma, descarga en 1 toque al compartir, **SponsorBlock**, cookies locales, canal `yt-dlp` (**Stable / Nightly**) y limpiador de caché.

---

## 🌐 Plataformas compatibles

| Plataforma | Contenido soportado | Destino en el celular |
| :--- | :--- | :--- |
| **YouTube** | Búsqueda directa, Videos (hasta 1080p/Máxima), Shorts, MP3 / M4A / FLAC / WAV + SponsorBlock | `Descargas` / `Música` |
| **Instagram** | Reels, Videos, Fotos individuales y Carruseles mixtos | `Descargas` / `Galería` |
| **TikTok** | Videos, Audio MP3 / M4A y publicaciones con fotos | `Descargas` / `Galería` |
| **X (Twitter)** | Videos, GIFs e imágenes | `Descargas` / `Galería` |
| **Facebook** | Reels y videos públicos | `Descargas/SuperViper` |
| **Reddit** | Videos con audio y galerías de imágenes | `Descargas` / `Galería` |
| **+1000 sitios y Web** | Cualquier sitio soportado por `yt-dlp`, enlaces directos `.jpg/.png/.webp` e imágenes OpenGraph | `Descargas` / `Galería` |

---

## 🧭 Cómo funciona

### Opción A — Compartiendo desde cualquier app (la más rápida)
1. En Instagram, YouTube, TikTok, X o tu navegador, toca **Compartir** y elige **Super_Viper**.
2. La **hoja flotante** analiza el enlace al instante y muestra la vista previa con sus formatos/calidades o carrusel.
3. Pulsa **Descargar** y, si quieres seguir viendo contenido, toca **Segundo plano** para que continúe en notificación.

### Opción B — Desde la app principal
1. Copia cualquier enlace y abre **Super_Viper** (el detector de portapapeles te sugerirá **Analizar**, o usa el botón **Pegar**).
2. Selecciona **Video MP4** (con su calidad), **Audio MP3 / M4A** o las fotos del carrusel.
3. Encuentra tus archivos listos en **Galería (`Pictures/SuperViper`)**, **Descargas (`Downloads/SuperViper`)** y en la pestaña **Historial**.

---

## 📦 Instalación y compilación

### Descargar APK
Revisa la sección de [**Releases**](https://github.com/diegoaragonmurillo-sys/Super-Viper/releases) para descargar el APK compilado cuando esté publicado, o compílalo directamente desde el código fuente.

> **Requisitos:** Android **8.0 (API 26)** o superior. En Android 13+ concede el permiso de notificaciones para ver el progreso en segundo plano.

### Compilar desde el código fuente

1. Clona el repositorio:
   ```bash
   git clone https://github.com/diegoaragonmurillo-sys/Super-Viper.git
   cd Super-Viper
   ```
2. Ábrelo en **Android Studio** (con JDK 11+ / JBR incluido) y ejecuta sobre tu dispositivo o emulador, **o** compila el APK de debug desde terminal:
   ```bash
   ./gradlew assembleDebug
   ```
3. Los APKs generados (con **ABI Splits** para reducir tamaño por arquitectura) quedarán en `app/build/outputs/apk/debug/`:
   ```text
   app-arm64-v8a-debug.apk     (~73 MB — recomendado para teléfonos modernos)
   app-armeabi-v7a-debug.apk   (~67 MB — dispositivos ARM de 32 bits)
   app-x86_64-debug.apk        (~76 MB — emuladores x86_64)
   app-universal-debug.apk     (~212 MB — APK universal multi-arquitectura)
   ```

### 🚀 Publicar nuevas versiones (Releases y CI/CD)
El proyecto incluye un workflow en [`.github/workflows/release.yml`](.github/workflows/release.yml) que compila automáticamente los 4 APKs y publica un **GitHub Release** para que todos los usuarios reciban la actualización dentro de la app:
1. *(Opcional, recomendado)* Configura los 4 secrets de firma en **Settings → Secrets → Actions** del repositorio para mantener la misma firma entre versiones:
   - `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.
2. Publica una nueva versión creando y subiendo un tag semántico:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```

---

## 🏗️ Arquitectura y Stack Técnico

El proyecto sigue una arquitectura **MVVM limpia y ligera** con flujo de datos unidireccional (`StateFlow`), una Activity principal (`MainActivity`) y una Activity overlay para compartir (`ShareSheetActivity`).

| Capa / Tecnología | Uso en Super_Viper |
| :--- | :--- |
| **Kotlin + Coroutines** | Lógica asíncrona en `Dispatchers.IO` y estado reactivo con `StateFlow` |
| **Jetpack Compose + Material 3** | Interfaz declarativa completa, animaciones y componentes personalizados |
| **youtubedl-android (`0.18.1`)** | Motor `yt-dlp` + **QuickJS** + **FFmpeg** embebidos (`io.github.junkfood02`) |
| **Foreground Service + Notifications** | Descargas persistentes en segundo plano con cancelación y acceso directo |
| **DataStore Preferences** | Persistencia local ligera del historial de descargas |
| **Coil Compose** | Carga y caché de miniaturas de videos, carruseles e historial |
| **MediaStore (`Downloads` / `Pictures`)** | Exportación nativa sin permisos extra en Android 10+ (y `FileProvider` en Android 8–9) |

```text
com.diego.superviper/
├── SuperViperApp.kt            # Inicialización del motor yt-dlp + FFmpeg y dependencias
├── MainActivity.kt             # Activity principal edge-to-edge y permisos
├── ShareSheetActivity.kt       # Hoja inferior flotante transparente para ACTION_SEND
├── domain/model/               # MediaInfo, MediaAsset, DownloadItem, AppSettings, AppBackgroundPreset
├── data/
│   ├── downloader/             # MediaDownloaderRepository, DownloadCoordinator (cola FIFO + lote), DownloadForegroundService
│   ├── history/                # DownloadHistoryRepository (DataStore + sync widgets)
│   ├── player/                 # InAppMediaPlayerController (reproductor de audio integrado)
│   ├── settings/               # AppSettingsRepository (DataStore + fondo), CookieManagerHelper
│   ├── tools/                  # LocalMediaConverter (Estudio FFmpeg), Id3v23TagWriter (portada + letras ID3v2.3)
│   └── updater/                # AppUpdateRepository (GitHub Releases + selector ABI)
├── widget/                     # QuickDownloadWidgetProvider, DashboardWidgetProvider, SuperViperWidgetUpdater
└── ui/
    ├── theme/                  # 6 paletas dinámicas, LocalAppPreset y fuentes locales Orbitron / Space Grotesk
    ├── components/             # CyberBackdrop (animado + foto personalizada), GlassCard, NeonButton, FileOpener
    ├── navigation/             # SuperViperNav y dock flotante (Descargar / Historial / Ajustes)
    ├── download/               # DownloadScreen, DownloadViewModel, DownloadUiState
    ├── history/                # HistoryScreen, HistoryViewModel
    └── settings/               # SettingsScreen, SettingsViewModel, CookieWebViewDialog
```

---

## ⚠️ Aviso

**Super_Viper** es un proyecto de código abierto desarrollado para **uso personal y educativo**. Respeta siempre los derechos de autor y los términos de servicio de cada plataforma al descargar contenido.
