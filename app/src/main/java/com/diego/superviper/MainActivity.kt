package com.diego.superviper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diego.superviper.ui.navigation.SuperViperNav
import com.diego.superviper.ui.theme.SuperViperTheme
import java.util.UUID

/**
 * Evento único para entregar enlaces compartidos o precargados a la interfaz sin re-disparar al rotar.
 */
data class SharedLinkEvent(
    val id: String = UUID.randomUUID().toString(),
    val text: String
)

/**
 * Activity principal de Super_Viper. Configura modo edge-to-edge oscuro,
 * permiso de notificaciones para descargas en segundo plano y navegación Compose.
 */
class MainActivity : ComponentActivity() {

    private var pendingSharedLink by mutableStateOf<SharedLinkEvent?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
            requestNotificationPermissionIfNeeded()
        }

        val app = application as SuperViperApp

        setContent {
            val engineState by app.initState.collectAsStateWithLifecycle()

            SuperViperTheme {
                SuperViperNav(
                    app = app,
                    engineState = engineState,
                    onRetryEngineInit = { app.initializeEngine() },
                    sharedLinkEvent = pendingSharedLink,
                    onSharedLinkConsumed = { consumedId ->
                        if (pendingSharedLink?.id == consumedId) {
                            pendingSharedLink = null
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        val prefillUrl = intent.getStringExtra(EXTRA_PREFILL_URL)
        if (!prefillUrl.isNullOrBlank()) {
            pendingSharedLink = SharedLinkEvent(text = prefillUrl)
            return
        }

        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
            if (!sharedText.isNullOrBlank()) {
                pendingSharedLink = SharedLinkEvent(text = sharedText)
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    companion object {
        const val EXTRA_PREFILL_URL = "extra_prefill_url"
    }
}
