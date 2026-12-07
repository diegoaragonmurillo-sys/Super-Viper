package com.diego.superviper.domain.model

/**
 * Resultado de la verificación o actualización del binario yt-dlp.
 */
sealed interface EngineUpdateResult {
    data class Updated(val version: String?) : EngineUpdateResult
    data class AlreadyUpToDate(val version: String?) : EngineUpdateResult
    data class Failed(val message: String) : EngineUpdateResult
}
