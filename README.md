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

- **🎬 Video MP4 con selector de calidad**
  Elige entre **Máxima**, **1080p**, **720p**, **480p** o **360p** según las resoluciones disponibles del enlace, con combinación automática de video + audio en MP4 mediante `FFmpeg`.
- **🎵 Extracción de audio (MP3 / M4A)**
  Convierte cualquier video compatible en pista de audio **MP3** o **M4A** de alta calidad con un toque.
- **🖼️ Imágenes individuales y carruseles (fotos o mixtos)**
  Analiza publicaciones con múltiples diapositivas (como carruseles de Instagram o galerías web), previsualiza cada elemento en un carrusel horizontal, selecciona los que quieras (o descarga uno por separado) y guarda automáticamente las fotos en **`Pictures/SuperViper`** para que aparezcan al instante en tu **Galería**.
- **🚀 Hoja flotante al compartir (estilo Snaptube)**
  Comparte un enlace desde cualquier app (**Compartir → Super_Viper**) para abrir un *Bottom Sheet* flotante transparente encima de la aplicación actual, sin salir de ella, con todas las opciones de formato y calidad listas.
- **📡 Descarga en segundo plano con notificaciones**
  Pulsa **Segundo plano** en la hoja flotante y sigue navegando mientras `DownloadForegroundService` completa la descarga con barra de progreso en vivo, botón **Cancelar** y acceso directo al archivo al finalizar.
- **📋 Detector inteligente de portapapeles**
  Al volver a la app con una URL copiada, **Super_Viper** la detecta automáticamente y te ofrece analizarla en un toque.
- **🗂️ Historial local con buscador y filtros**
  Consulta el almacenamiento acumulado, filtra por **Todos / Videos / Audio / Imágenes**, busca por título, abre archivos guardados o vuelve a analizar un enlace previo para bajarlo en otra calidad.
- **🔄 Actualización integrada de `yt-dlp`**
  Actualiza el motor `yt-dlp` al último lanzamiento estable directamente desde la app (sin esperar nuevas versiones del APK) y cuenta con auto-actualización en el primer arranque.
- **🌌 Diseño oscuro neón de alto contraste**
  Tarjetas translúcidas tipo cristal (`GlassCard`), botones y barras con degradados neón (`NeonButton`, `NeonProgressBar`), fondo espacial animado, dock de navegación flotante y tipografías locales **Orbitron** y **Space Grotesk**.

---

## 🌐 Plataformas compatibles

| Plataforma | Contenido soportado | Destino en el celular |
| :--- | :--- | :--- |
| **YouTube** | Videos (hasta 1080p/Máxima), Shorts, Audio MP3 / M4A | `Descargas/SuperViper` |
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
3. El APK generado quedará en:
   ```text
   app/build/outputs/apk/debug/app-debug.apk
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
├── domain/model/               # MediaInfo, MediaAsset, DownloadItem, DownloadMode, VideoQuality
├── data/
│   ├── downloader/             # MediaDownloaderRepository, DownloadCoordinator, DownloadForegroundService
│   └── history/                # DownloadHistoryRepository (DataStore Preferences)
└── ui/
    ├── theme/                  # Paleta neón, Tema oscuro y fuentes locales Orbitron / Space Grotesk
    ├── components/             # CyberBackdrop, GlassCard, NeonButton, NeonProgressBar, FileOpener
    ├── navigation/             # SuperViperNav y dock flotante
    ├── download/               # DownloadScreen, DownloadViewModel, DownloadUiState
    └── history/                # HistoryScreen, HistoryViewModel
```

---

## ⚠️ Aviso

**Super_Viper** es un proyecto de código abierto desarrollado para **uso personal y educativo**. Respeta siempre los derechos de autor y los términos de servicio de cada plataforma al descargar contenido.
