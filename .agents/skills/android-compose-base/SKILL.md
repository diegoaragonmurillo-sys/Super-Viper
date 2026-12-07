---
name: android-compose-base
description: Arquitectura base Android con Kotlin, Jetpack Compose, Material 3, MVVM y StateFlow para Super_Viper. Úsala cuando vayas a crear pantallas, ViewModels, repositorios, navegación, pedir permisos o manejar errores en la app.
---

# Arquitectura Base Android Compose (`Super_Viper`)

Guía oficial de arquitectura y convenciones para la aplicación personal **Super_Viper** (`com.diego.superviper`, `minSdk = 26`).

## 1. Principios de Diseño

- **Simplicidad ante todo**: una sola `Activity` (`MainActivity`), sin backend, sin servicios en la nube y sin inyección de dependencias pesada (instanciación directa o factory simple en `SuperViperApp` / `ViewModelProvider.Factory`).
- **Idioma del proyecto**:
  - **Código en inglés**: nombres de paquetes, clases, interfaces, funciones, propiedades, parámetros y rutas.
  - **Comentarios y textos de UI en español**: toda la documentación interna, comentarios explicativos y textos visibles para el usuario.
- **UI Declarativa**: 100 % Jetpack Compose + Material 3, respetando `enableEdgeToEdge()` y `WindowInsets`.

## 2. Estructura de Paquetes

Todo el código vive bajo `com.diego.superviper`:

```text
com.diego.superviper/
├── SuperViperApp.kt            # Application: inicialización asíncrona del motor yt-dlp/FFmpeg
├── MainActivity.kt             # Única Activity: edge-to-edge, tema y recepción de ACTION_SEND
├── domain/
│   └── model/                  # Modelos inmutables puros (MediaInfo, DownloadMode, DownloadItem, etc.)
├── data/
│   ├── downloader/             # Repositorio de análisis y descarga con youtubedl-android + MediaStore
│   └── history/                # Repositorio de historial local con DataStore Preferences
└── ui/
    ├── theme/                  # Color.kt, Type.kt, Theme.kt (paleta futurista y fuentes locales)
    ├── components/             # Componentes reutilizables (GlassCard, NeonButton, NeonProgressBar)
    ├── navigation/             # SuperViperNav.kt (rutas y barra de navegación inferior)
    ├── download/               # DownloadScreen.kt, DownloadViewModel.kt, DownloadUiState.kt
    └── history/                # HistoryScreen.kt, HistoryViewModel.kt, HistoryUiState.kt
```

## 3. Patrón MVVM con `ViewModel` y `StateFlow`

1. **Estado único e inmutable**: cada pantalla define un `sealed interface` o `data class` `*UiState` con valores por defecto seguros.
2. **Flujo unidireccional (UDF)**:
   - El `ViewModel` expone `val uiState: StateFlow<*UiState> = _uiState.asStateFlow()`.
   - Las mutaciones ocurren exclusivamente mediante `_uiState.update { ... }` dentro del `ViewModel`.
   - Las pantallas Compose recolectan el estado usando `collectAsStateWithLifecycle()` (`androidx.lifecycle.compose.collectAsStateWithLifecycle`).
3. **Eventos de usuario**: los Composables son *stateless* respecto a la lógica de negocio; reciben `uiState` y lambdas (`onAnalyzeClick`, `onDownloadClick`, etc.).
4. **Corrutinas seguras**: usar `viewModelScope.launch` y mover toda operación de red, disco o `yt-dlp` a `Dispatchers.IO`.

```kotlin
// Ejemplo estándar de ViewModel en Super_Viper
class ExampleViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ExampleUiState())
    val uiState: StateFlow<ExampleUiState> = _uiState.asStateFlow()

    fun onAction() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            // Llamar repositorio en Dispatchers.IO y actualizar estado
        }
    }
}
```

## 4. Navegación Simple

- Usar `androidx.navigation:navigation-compose` con rutas tipadas mediante un `enum class` o `object` de rutas (`download`, `history`).
- Mantener una sola `MainActivity` con `android:launchMode="singleTop"` para recibir enlaces compartidos (`Intent.ACTION_SEND`) sin recrear la pila.
- Usar `launchSingleTop = true` y `restoreState = true` al cambiar entre pestañas en la barra inferior.

## 5. Manejo de Permisos

- **Red**: declarar `android.permission.INTERNET` y `android.permission.ACCESS_NETWORK_STATE` en `AndroidManifest.xml`.
- **Almacenamiento en Descargas (`minSdk = 26`)**:
  - **Android 10+ (API 29+)**: usar `MediaStore.Downloads` (`Environment.DIRECTORY_DOWNLOADS`) sin solicitar permisos de almacenamiento en tiempo de ejecución.
  - **Android 8.0 – 9 (API 26 – 28)**: declarar `<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="28" />` y solicitarlo en tiempo de ejecución con `ActivityResultContracts.RequestPermission()` únicamente cuando `Build.VERSION.SDK_INT < Build.VERSION_CODES.Q`.

## 6. Convenciones de Nombres y Manejo de Errores

- **Nombres**:
  - Pantallas: `*Screen.kt` (ej. `DownloadScreen`, `HistoryScreen`).
  - Estados: `*UiState` (ej. `DownloadUiState`).
  - Repositorios: `*Repository` (ej. `MediaDownloaderRepository`, `DownloadHistoryRepository`).
  - Modelos: sustantivos claros en inglés (`MediaInfo`, `DownloadItem`, `DownloadMode`).
- **Manejo de errores**:
  - Nunca tragar excepciones silenciosamente ni mostrar trazas técnicas al usuario.
  - Capturar errores en la capa `data/` o `ViewModel` (`runCatching` / `try-catch` específico, re-lanzando `CancellationException`) y mapearlos a mensajes claros y accionables en español (ej. *"Sin conexión a internet. Verifica tu red e intenta de nuevo."*).
  - Mostrar los errores dentro de la UI (`GlassCard` de error o banner con acción de reintento) en lugar de depender solo de `Toast`.
