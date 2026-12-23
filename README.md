<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="Logo Super_Viper" width="136" />

# SUPER VIPER

**Descargador y estudio multimedia 100 % local para Android.**  
*Videos, música con portada y letra, carruseles, navegador integrado, estados de WhatsApp y conversor FFmpeg — sin anuncios, sin rastreadores y sin servidores externos.*

[![Release](https://img.shields.io/github/v/release/diegoaragonmurillo-sys/Super-Viper?style=for-the-badge&color=00E5FF&label=Versi%C3%B3n)](https://github.com/diegoaragonmurillo-sys/Super-Viper/releases/latest)
[![Descargas](https://img.shields.io/github/downloads/diegoaragonmurillo-sys/Super-Viper/total?style=for-the-badge&color=7C4DFF&label=Descargas)](https://github.com/diegoaragonmurillo-sys/Super-Viper/releases)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-00FFA3?style=for-the-badge&logo=android&logoColor=0A0E1A)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7C4DFF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Compose-Material%203-00E5FF?style=for-the-badge&logo=jetpackcompose&logoColor=0A0E1A)](https://developer.android.com/compose)
[![Sin Anuncios](https://img.shields.io/badge/100%25%20Local-Sin%20Anuncios-FF2BD6?style=for-the-badge)](#)

<br />

<a href="https://github.com/diegoaragonmurillo-sys/Super-Viper/releases/latest">
  <img src="https://img.shields.io/badge/⬇%20DESCARGAR%20APK%20(RELEASES)-00FFA3?style=for-the-badge&logo=android&logoColor=0A0E1A" alt="Descargar APK" height="36" />
</a>

<br /><br />

[Novedades v1.2](#-novedades-en-v120) •
[Funciones](#-funciones-principales) •
[Plataformas](#-plataformas-compatibles) •
[Cómo usarlo](#-cómo-usarlo) •
[Privacidad](#-privacidad-y-seguridad) •
[Instalación](#-instalación-y-compilación) •
[Arquitectura](#️-arquitectura-y-stack-técnico)

</div>

---

## ⚡ ¿Qué es Super_Viper?

**Super_Viper** es una aplicación Android nativa escrita en **Kotlin + Jetpack Compose** con una interfaz futurista oscura personalizable. Reúne en un solo lugar todo lo que necesitas para descargar, escuchar, ver y convertir contenido multimedia **directamente en tu teléfono** usando `yt-dlp + FFmpeg + aria2c`, sin publicidad invasiva ni servidores intermedios.

---

## 🆕 Novedades en v1.2.0

| Novedad | Descripción |
| :--- | :--- |
| **🌐 Navegador integrado** | Explora YouTube, Instagram, TikTok, X, Facebook y Reddit dentro de la app con un botón flotante neón **`DESCARGAR`** para capturar cualquier video o publicación en 1 toque. |
| **💬 Estados de WhatsApp** | Guarda fotos y videos de **WhatsApp** y **WhatsApp Business** directamente en tu Galería e Historial usando el selector oficial de carpetas de Android (SAF). |
| **⚡ Acelerador Turbo (`aria2c`)** | Descargas multi-conexión de hasta 8 hilos simultáneos para acelerar archivos grandes (configurable en Ajustes). |
| **🎧 Mini-reproductor playlist** | Escucha tus audios descargados de corrido con botones **Anterior / Siguiente**, barra deslizable, ecualizador neón y salto automático de pista. |
| **✏️ Renombrar y búsquedas recientes** | Edita el nombre del archivo antes de descargar y repite búsquedas recientes de YouTube con un toque. |
| **🔒 Privacidad reforzada** | Exclusión explícita de `cookies.txt` en copias de Google Drive y transferencias (`backup_rules.xml`), más compilación paralela `Super_Viper Dev` para pruebas. |

---

## ✨ Funciones principales

### 📥 Descarga inteligente y formatos
- **🔍 Buscador integrado de YouTube:** escribe cualquier canción o video en la barra principal y elige entre los resultados con miniatura, duración y canal sin salir de la app.
- **🎬 Video MP4 con calidad y peso estimado:** elige entre **Máxima, 1080p, 720p, 480p o 360p** viendo el tamaño aproximado (`~42 MB`, `~18 MB`) antes de descargar.
- **🎵 Música con portada cuadrada y letras:** extrae audio en **MP3 / M4A** (`128 / 192 / 320 kbps`) o sin pérdida (**FLAC / WAV**), incrusta automáticamente **carátula cuadrada `600×600` en ID3v2.3** + artista/título + **letra sincronizada (`.lrc` / `USLT`)** si existe, y guarda directo en **`Music/SuperViper`**.
- **🖼️ Imágenes y carruseles completos:** previsualiza todas las fotos/videos de un carrusel de Instagram o galería web, selecciona los que quieras y guárdalos en **`Pictures/SuperViper`**.
- **✂️ Recorte de clips (Trim) & ⏭️ SponsorBlock:** recorta un fragmento exacto (`mm:ss`) antes de descargar y activa **SponsorBlock** para saltar patrocinadores, intros y outros en YouTube.
- **📦 Modo Lote, Playlists y Cola FIFO:** pega varios enlaces (uno por línea) o expande playlists completas de YouTube para procesarlos en segundo plano con notificaciones en vivo.

### 🛠️ Herramientas locales y reproductor
- **🛠️ Estudio FFmpeg sin internet:** convierte videos de tu galería a **MP3**, crea **GIFs animados (12 fps)** o **comprime MP4 a 720p para WhatsApp** 100 % offline.
- **▶️ Reproductor integrado:** mini-reproductor flotante con playlist continua para audios y visor nativo para videos del Historial.
- **🚀 Hoja flotante deslizable al compartir:** usa **Compartir → Super_Viper** desde cualquier app, desliza hacia abajo para minimizar en segundo plano o activa la **descarga en 1 toque** desde Ajustes.

### 🎨 Personalización y ecosistema
- **🎨 6 paletas neón + foto de fondo personalizada:** elige tema o pon una imagen de tu galería con control de oscurecimiento.
- **🧩 2 Widgets de inicio:** *Barra rápida (4×1)* para analizar el portapapeles en 1 toque y *Panel multimedia (4×2)* con estadísticas en vivo.
- **🗂️ Subcarpetas por plataforma e Historial inteligente:** organiza automáticamente por red social (`YouTube`, `Instagram`, `TikTok`, `X`, `Facebook`, `Reddit`), filtra por tipo, busca, comparte o limpia archivos borrados.
- **🔄 Aviso automático de actualizaciones:** detecta nuevas versiones en **GitHub Releases** y selecciona el APK exacto para tu arquitectura (`arm64-v8a`, `armeabi-v7a`, `x86_64`).

---

## 🌐 Plataformas compatibles

| Plataforma | Contenido soportado | Destino en el celular |
| :--- | :--- | :--- |
| **YouTube** | Búsqueda directa, Videos, Shorts, Playlists, MP3/M4A/FLAC/WAV + SponsorBlock | `Downloads` / `Music` |
| **Instagram** | Reels, Videos, Fotos, Carruseles mixtos + rescate automático Embed | `Downloads` / `Pictures` |
| **TikTok** | Videos, Audio y carruseles de fotos | `Downloads` / `Pictures` |
| **X (Twitter)** | Videos, GIFs e imágenes | `Downloads` / `Pictures` |
| **Facebook** | Reels y videos | `Downloads` |
| **Reddit** | Videos con audio y galerías | `Downloads` / `Pictures` |
| **WhatsApp / Business** | Estados (fotos y videos recientes vía SAF) | `Pictures` / `Downloads` |
| **+1000 sitios y Web** | Cualquier enlace compatible con `yt-dlp` o imagen directa/OpenGraph | `Downloads` / `Pictures` |

---

## 🧭 Cómo usarlo

1. **Al compartir (más rápido):** en YouTube, Instagram, TikTok, X o Facebook toca **Compartir → Super_Viper**, elige formato/calidad (o activa *Descarga en 1 toque*) y desliza hacia abajo para continuar en segundo plano.
2. **Desde el Navegador integrado:** toca cualquier red en **Plataformas y Navegador**, entra al video y pulsa el botón flotante **`DESCARGAR`**.
3. **Buscando o pegando enlaces:** abre **Super_Viper**, escribe el nombre de una canción para buscar en YouTube o pega uno o varios enlaces (Modo Lote).

---

## 🔒 Privacidad y seguridad

- **Cero servidores propios:** todo el análisis, descarga y conversión ocurre localmente en tu dispositivo.
- **Sesiones locales aisladas:** si decides iniciar sesión mediante el WebView interno (para contenido +18 o cuentas privadas que sigues), las cookies se guardan únicamente en el almacenamiento privado de la app, están **excluidas de copias en la nube** (`backup_rules.xml`) y puedes borrarlas en 1 toque desde Ajustes.
- **Sin permisos invasivos:** utiliza `MediaStore` y Storage Access Framework (SAF) oficiales de Android, sin solicitar `MANAGE_EXTERNAL_STORAGE` ni permisos de instalación en segundo plano.

---

## 📦 Instalación y compilación

### Opción 1 — Descargar APK listo para usar
1. Entra a [**Releases**](https://github.com/diegoaragonmurillo-sys/Super-Viper/releases/latest).
2. Descarga **`SuperViper-vX.Y.Z-arm64-v8a.apk`** *(recomendado para el 99 % de los teléfonos Android modernos; usa `universal.apk` solo si dudas de tu arquitectura)*.
3. Abre el archivo e instálalo. Las versiones futuras firmadas se actualizarán encima sin perder tu historial ni tus temas.

> **Requisitos:** Android **8.0 (API 26)** o superior.

### Opción 2 — Compilar desde el código fuente
```bash
git clone https://github.com/diegoaragonmurillo-sys/Super-Viper.git
cd Super-Viper
./gradlew testDebugUnitTest assembleDebug
```
> **Nota para desarrolladores:** las compilaciones `debug` usan el paquete `com.diego.superviper.debug` (**Super_Viper Dev**), permitiéndote probar cambios desde Android Studio sin entrar en conflicto con tu instalación oficial de Releases.

---

## 🏗️ Arquitectura y Stack Técnico

Arquitectura **MVVM modular** con flujo unidireccional (`StateFlow`), `MainActivity` + `ShareSheetActivity` y separación clara entre capa de dominio, motor de descarga, herramientas FFmpeg/ID3 y UI declarativa.

| Tecnología | Rol en Super_Viper |
| :--- | :--- |
| **Kotlin + Coroutines + StateFlow** | Concurrencia segura en `Dispatchers.IO` y estado reactivo |
| **Jetpack Compose (`BOM 2026.08.00`) + Material 3** | UI declarativa, animaciones en `graphicsLayer`/`drawWithCache` |
| **Navigation Compose (`2.10.2`)** | Navegación fluida con transiciones animadas y dock flotante |
| **youtubedl-android (`0.18.1`)** | `yt-dlp` + **QuickJS** + **FFmpeg** + **aria2c** embebidos |
| **ID3v2.3 nativo (`Id3v23TagWriter`)** | Escritura binaria garantizada de portadas `APIC` y letras `USLT` |
| **DataStore Preferences (`1.3.0`)** | Persistencia ligera de historial, temas, ajustes y búsquedas |
| **Coil Compose (`2.7.0`)** | Caché en memoria y disco de miniaturas y estados |
| **MediaStore + SAF (`DocumentFile 1.1.0`)** | Exportación a `Music`, `Pictures`, `Downloads` y lectura segura de `.Statuses` |

```text
com.diego.superviper/
├── SuperViperApp.kt            # Inicialización asíncrona (yt-dlp, FFmpeg, aria2c) y dependencias
├── MainActivity.kt             # Activity principal edge-to-edge y permisos
├── ShareSheetActivity.kt       # Hoja flotante deslizable para ACTION_SEND
├── domain/model/               # MediaInfo, MediaAsset, DownloadItem, AppSettings, YoutubeSearchResult
├── data/
│   ├── downloader/             # MediaDownloaderRepository, MediaStoreExporter, AudioMetadataProcessor, DownloadCoordinator, DownloadForegroundService
│   ├── history/                # DownloadHistoryRepository (DataStore + sync widgets)
│   ├── player/                 # InAppMediaPlayerController (playlist continua + MediaPlayer)
│   ├── settings/               # AppSettingsRepository, CookieManagerHelper
│   ├── tools/                  # LocalMediaConverter (FFmpeg), Id3v23TagWriter, WhatsAppStatusRepository
│   └── updater/                # AppUpdateRepository (GitHub Releases + selector ABI)
├── widget/                     # QuickDownloadWidgetProvider, DashboardWidgetProvider
└── ui/
    ├── theme/                  # 6 paletas dinámicas y tipografías Orbitron / Space Grotesk
    ├── components/             # CyberBackdrop, CyberAnimations, GlassCard, NeonButton, InAppMediaPlayers
    ├── navigation/             # SuperViperNav y dock flotante
    ├── download/               # DownloadScreen, MediaPreviewCard, DownloadExtraCards, CyberBrowserDialog, WhatsAppStatusDialog, DownloadViewModel
    ├── history/                # HistoryScreen, HistoryViewModel
    └── settings/               # SettingsScreen, SettingsViewModel, CookieWebViewDialog
```

---

## ⚠️ Aviso

**Super_Viper** es un proyecto de código abierto desarrollado con fines **personales y educativos**. Respeta siempre los derechos de autor y los términos de servicio de cada plataforma al descargar contenido.
