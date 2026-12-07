package com.diego.superviper.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.diego.superviper.MainActivity
import com.diego.superviper.R
import com.diego.superviper.SuperViperApp
import com.diego.superviper.domain.model.DownloadItem
import com.diego.superviper.domain.model.DownloadMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Construye las vistas RemoteViews de ambos widgets y los sincroniza con el historial local.
 */
object SuperViperWidgetUpdater {

    private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun buildQuickBarViews(context: Context): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_quick_bar).apply {
            setOnClickPendingIntent(R.id.widget_logo, openAppPendingIntent(context))
            setOnClickPendingIntent(R.id.widget_paste_button, pasteAndAnalyzePendingIntent(context))
            setOnClickPendingIntent(R.id.widget_history_button, openHistoryPendingIntent(context))
        }
    }

    fun buildDashboardViews(context: Context, items: List<DownloadItem>): RemoteViews {
        val total = items.size
        val mediaCount = items.count {
            it.mode == DownloadMode.VIDEO ||
                it.mode == DownloadMode.AUDIO ||
                it.mode == DownloadMode.AUDIO_M4A
        }
        val imageCount = items.count { it.mode == DownloadMode.IMAGE }
        val latest = items.firstOrNull()
        val lastText = if (latest != null) {
            "Último: ${latest.title}"
        } else {
            "Sin descargas aún"
        }
        val statsText = "$mediaCount medios • $imageCount fotos"

        return RemoteViews(context.packageName, R.layout.widget_dashboard).apply {
            setTextViewText(R.id.widget_count_badge, total.toString())
            setTextViewText(R.id.widget_last_title, lastText)
            setTextViewText(R.id.widget_stats_text, statsText)

            setOnClickPendingIntent(R.id.widget_logo, openAppPendingIntent(context))
            setOnClickPendingIntent(R.id.widget_paste_button, pasteAndAnalyzePendingIntent(context))
            setOnClickPendingIntent(R.id.widget_history_button, openHistoryPendingIntent(context))
            setOnClickPendingIntent(R.id.widget_footer_container, openHistoryPendingIntent(context))
        }
    }

    fun updateAllWidgets(context: Context, items: List<DownloadItem>) {
        val appWidgetManager = AppWidgetManager.getInstance(context) ?: return

        val quickIds = appWidgetManager.getAppWidgetIds(
            ComponentName(context, QuickDownloadWidgetProvider::class.java)
        )
        if (quickIds.isNotEmpty()) {
            val quickViews = buildQuickBarViews(context)
            quickIds.forEach { id ->
                appWidgetManager.updateAppWidget(id, quickViews)
            }
        }

        val dashboardIds = appWidgetManager.getAppWidgetIds(
            ComponentName(context, DashboardWidgetProvider::class.java)
        )
        if (dashboardIds.isNotEmpty()) {
            val dashboardViews = buildDashboardViews(context, items)
            dashboardIds.forEach { id ->
                appWidgetManager.updateAppWidget(id, dashboardViews)
            }
        }
    }

    fun requestUpdate(context: Context) {
        val appContext = context.applicationContext
        updateScope.launch {
            val items = runCatching {
                (appContext as? SuperViperApp)
                    ?.historyRepository
                    ?.historyFlow
                    ?.first()
                    .orEmpty()
            }.getOrDefault(emptyList())
            updateAllWidgets(appContext, items)
        }
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQ_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun pasteAndAnalyzePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_AUTO_PASTE_AND_ANALYZE, true)
        }
        return PendingIntent.getActivity(
            context,
            REQ_PASTE_AND_ANALYZE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openHistoryPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, "history")
        }
        return PendingIntent.getActivity(
            context,
            REQ_OPEN_HISTORY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private const val REQ_OPEN_APP = 2001
    private const val REQ_PASTE_AND_ANALYZE = 2002
    private const val REQ_OPEN_HISTORY = 2003
}
