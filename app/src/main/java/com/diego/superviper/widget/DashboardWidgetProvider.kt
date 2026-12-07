package com.diego.superviper.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import com.diego.superviper.SuperViperApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Widget panel multimedia (4x2) con acceso rápido, última descarga y estadísticas en vivo.
 */
class DashboardWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val items = runCatching {
                    (appContext as? SuperViperApp)
                        ?.historyRepository
                        ?.historyFlow
                        ?.first()
                        .orEmpty()
                }.getOrDefault(emptyList())

                val views = SuperViperWidgetUpdater.buildDashboardViews(appContext, items)
                appWidgetIds.forEach { appWidgetId ->
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
