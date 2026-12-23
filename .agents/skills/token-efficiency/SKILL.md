---
name: token-efficiency
description: >-
  Ahorro agresivo de tokens y gestión óptima de contexto para Super_Viper.
  Úsala en tareas medianas o largas, al leer archivos grandes (>300 líneas),
  depurar errores de Gradle/Kotlin, explorar el repositorio o cuando el usuario
  pida optimizar el consumo de tokens.
---

# Optimización de Tokens y Contexto (`Super_Viper`)

Guía práctica basada en ingeniería de contexto moderna para reducir entre **50 % y 75 %** el gasto de tokens por sesión sin perder precisión técnica.

---

## 1. Mapa Rápido del Proyecto (0 turnos de exploración)

Antes de listar carpetas o hacer búsquedas amplias, consulta este mapa exacto bajo `app/src/main/java/com/diego/superviper/`:

- **Arranque y Activities**: `SuperViperApp.kt` (DI/motor), `MainActivity.kt`, `ShareSheetActivity.kt` (hoja flotante `ACTION_SEND`).
- **Modelos (`domain/model/`)**: `AppSettings.kt`, `DownloadItem.kt`, `DownloadMode.kt`, `MediaAsset.kt`, `MediaInfo.kt`, `VideoQuality.kt`, `YoutubeSearchResult.kt`, `AppUpdateInfo.kt`.
- **Descarga y Cola (`data/downloader/`)**: `MediaDownloaderRepository.kt` *(archivo grande ~1500 líneas: **siempre usar `grep -n` + `StartLine/EndLine`**)*, `MediaStoreExporter.kt`, `AudioMetadataProcessor.kt`, `DownloadCoordinator.kt`, `DownloadForegroundService.kt`.
- **Audio / FFmpeg / Tags / WhatsApp (`data/player/`, `data/tools/`)**: `InAppMediaPlayerController.kt`, `LocalMediaConverter.kt`, `Id3v23TagWriter.kt`, `WhatsAppStatusRepository.kt`.
- **Estado persistente y sesiones (`data/history/`, `data/settings/`, `data/updater/`)**: `DownloadHistoryRepository.kt`, `AppSettingsRepository.kt`, `CookieManagerHelper.kt`, `AppUpdateRepository.kt`.
- **UI (`ui/`)**:
  - `navigation/SuperViperNav.kt`
  - `download/`: `DownloadScreen.kt` *(leer solo rangos)*, `MediaPreviewCard.kt`, `DownloadExtraCards.kt`, `CyberBrowserDialog.kt`, `WhatsAppStatusDialog.kt`, `DownloadViewModel.kt`, `DownloadUiState.kt`
  - `history/HistoryScreen.kt`, `HistoryViewModel.kt`, `HistoryUiState.kt`
  - `settings/SettingsScreen.kt`, `SettingsViewModel.kt`, `CookieWebViewDialog.kt`
  - `components/`: `CyberBackdrop.kt`, `CyberAnimations.kt`, `GlassCard.kt`, `NeonButton.kt`, `NeonProgressBar.kt`, `InAppMediaPlayers.kt`, `AppUpdateDialog.kt`, `FileOpener.kt`
  - `theme/`: `Color.kt`, `Type.kt`, `Theme.kt`
- **Pruebas (`app/src/test/...`)**: `MediaHelpersTest.kt`, `Id3v23TagWriterTest.kt`.
- **CI/CD**: `.github/workflows/release.yml`.

---

## 2. Reglas de Lectura Mínima (Mayor ahorro de entrada)

1. **Nunca leas un archivo >300 líneas completo si solo buscas una función.**
   - Primero ejecuta `rg -n "fun nombre|class Nombre" ruta` (o `grep -n`) para obtener el número exacto de línea.
   - Luego llama `read_file` con `StartLine` y `EndLine` acotados (±40–80 líneas).
2. **Nunca releas un archivo que ya está en el contexto reciente** salvo que haya cambiado externamente.
3. **Agrupa llamadas independientes en paralelo** (múltiples `read_file` o `edit_file` en un solo turno) para evitar reenviar todo el historial en turnos extra.
4. **No inspecciones directorios de build/caché** (`app/build/`, `.gradle/`, `promo/`).

---

## 3. Reglas de Edición Eficiente (Mayor ahorro de salida)

1. **Prefiere `edit_file` con `Edits` (múltiples parches en 1 sola llamada)** frente a `write_file` completo en archivos existentes.
2. **Usa `Target` mínimo único** (2–4 líneas de contexto bastan); evita copiar bloques de 100 líneas intactas solo para cambiar 3.
3. **No reescribas código ni comentarios no relacionados** con la tarea pedida.

---

## 4. Comandos de Terminal con Salida Compacta

Los logs de Gradle/git inflan el contexto innecesariamente. Filtra siempre la salida:

- **Compilar y probar (salida mínima y útil):**
  ```bash
  JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
    ./gradlew testDebugUnitTest assembleDebug --console=plain -q
  ```
  *(Con `-q` solo imprime errores/fallos; si falla, vuelve a correr sin `-q` o lee solo las últimas 40 líneas con `| tail -n 40`.)*
- **Git compacto:**
  - `git status --short` (en vez de `git status`).
  - `git diff --stat` antes de pedir un diff completo.
  - `git log --oneline -n 8` (nunca `git log` sin límite).
- **Búsquedas acotadas:** usa `rg -n --max-count 20` o `| head -n 40`.

---

## 5. Subagentes y Gestión de Conversación

1. **Delegación para búsquedas amplias:** si una investigación requiere leer >5 archivos grandes o explorar librerías externas, delega a un subagent `research` (o modelo `flash` cuando aplique) pidiendo un resumen concreto de ≤15 líneas con rutas y números de línea exactos.
2. **Higiene de sesión:**
   - Recomienda `/compact` cuando el hilo supere ~15–20 turnos o acumule varias imágenes/capturas.
   - Recomienda abrir un chat nuevo al iniciar una versión o módulo independiente.
3. **Respuestas al usuario:**
   - Ve directo al resultado, cambios hechos (con enlaces `file://`) y estado de pruebas.
   - No pegues bloques grandes de código ya escrito en disco ni repitas lo que ya dice un artefacto.
