---
name: futuristic-ui
description: Sistema de diseño futurista oscuro con paleta neón, tarjetas tipo cristal y tipografías Orbitron y Space Grotesk locales en res/font. Úsala cuando vayas a crear o modificar pantallas, colores, tipografías o componentes visuales de Super_Viper.
---

# Sistema de Diseño Futurista (`Super_Viper`)

Guía visual para mantener una estética cyberpunk/espacial limpia, legible y consistente en toda la aplicación.

## 1. Paleta de Colores (`Color.kt`)

Tema estrictamente oscuro con acentos neón de alto contraste:

| Token | Hex | Uso principal |
| :--- | :--- | :--- |
| `DeepSpaceBackground` | `#0A0E1A` | Fondo principal de pantalla y ventana |
| `SurfaceDark` | `#121829` | Superficie de tarjetas, campos y barra inferior |
| `NeonCyan` | `#00E5FF` | Color primario, bordes glow, foco e indicadores |
| `ElectricViolet` | `#7C4DFF` | Color secundario, degradados y acentos de soporte |
| `NeonMagenta` | `#FF2BD6` | Acento vibrante para progreso y acciones destacadas |
| `NeonSuccess` | `#00FFA3` | Estado completado, motor listo y confirmaciones |
| `TextPrimary` | `#E6F1FF` | Texto principal sobre fondos oscuros |
| `TextSecondary` | `#7A8AA8` | Etiquetas, subtítulos y placeholders |
| `NeonError` | `#FF4D6D` | Errores de red, enlace inválido o fallos de descarga |

## 2. Tipografías Locales (`Type.kt`)

Las fuentes **Orbitron** y **Space Grotesk** se almacenan de forma local como archivos `.ttf` en `app/src/main/res/font/` (nunca como Google Fonts descargables en tiempo de ejecución):

- `OrbitronFontFamily` (títulos, marca, botones principales, porcentajes):
  - `R.font.orbitron_medium` (`FontWeight.Medium`)
  - `R.font.orbitron_bold` (`FontWeight.Bold`)
  - `R.font.orbitron_black` (`FontWeight.Black`)
- `SpaceGroteskFontFamily` (cuerpo de texto, entradas de URL, metadatos, etiquetas):
  - `R.font.space_grotesk_regular` (`FontWeight.Normal`)
  - `R.font.space_grotesk_medium` (`FontWeight.Medium`)
  - `R.font.space_grotesk_semibold` (`FontWeight.SemiBold`)
  - `R.font.space_grotesk_bold` (`FontWeight.Bold`)

## 3. Reglas de Estilo

- **Tarjetas tipo cristal**: fondo `SurfaceDark.copy(alpha = 0.72f)`, esquinas redondeadas (`20.dp`), borde fino (`1.dp`) con degradado `NeonCyan` -> `ElectricViolet` y resplandor exterior sutil (`shadow` / halo cian).
- **Bordes con glow cian**: en elementos activos (campo enfocado, tarjeta destacada, selector activo) usar `NeonCyan` con alfa entre `0.45f` y `0.9f`.
- **Animaciones suaves**: usar `animateFloatAsState`, `animateColorAsState` y `tween(durationMillis = 250..350)` para transiciones de progreso, escala al presionar botones y cambios de estado.
- **Legibilidad**: nunca colocar texto secundario oscuro sobre superficies translúcidas sin contraste; respetar siempre `TextPrimary` y `TextSecondary`.

## 4. Componentes Base (`ui/components/`)

- `GlassCard`: contenedor translúcido reutilizable con borde degradado neón, halo sutil y relleno configurable.
- `NeonButton`: botón futurista con degradado `NeonCyan` -> `ElectricViolet`, animación de escala al presionar, texto en `OrbitronFontFamily`, variante sólida o contorno (`isOutlined`) y estado `isLoading`.
- `NeonProgressBar`: barra de progreso horizontal con pista oscura (`#1A233A`), relleno animado suavemente en degradado `NeonCyan` -> `ElectricViolet` -> `NeonMagenta`, etiqueta descriptiva y porcentaje en `OrbitronFontFamily`.
