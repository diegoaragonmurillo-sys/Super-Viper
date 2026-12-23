---
description: Regla ligera siempre activa para minimizar el consumo de tokens en Super_Viper.
---

# Eficiencia de Tokens (Super_Viper)

- **Lecturas acotadas**: en archivos grandes (`MediaDownloaderRepository.kt`, `DownloadScreen.kt`, `HistoryScreen.kt`, `SettingsScreen.kt`), ubica primero la línea con `rg -n` / `grep -n` y usa `read_file` con `StartLine`/`EndLine` en lugar de leer el archivo entero. No releas archivos ya cargados sin cambios.
- **Paralelismo**: agrupa `read_file` o `edit_file` independientes en un mismo turno.
- **Ediciones quirúrgicas**: usa `edit_file` (con `Edits` en bloque cuando haya varios cambios) en lugar de reescribir archivos completos con `write_file`.
- **Salidas cortas de terminal**: usa `git status --short`, `git diff --stat`, y en Gradle pasa `--console=plain -q` (solo quitar `-q` si hay que depurar un fallo).
- **Respuestas concisas**: explica cambios en viñetas cortas con enlaces `file://`, sin pegar código que ya se escribió en disco. Si una sesión acumula muchos turnos o capturas, sugiere `/compact`.
- **Referencia completa**: para el mapa del proyecto y técnicas avanzadas, lee `.agents/skills/token-efficiency/SKILL.md`.
