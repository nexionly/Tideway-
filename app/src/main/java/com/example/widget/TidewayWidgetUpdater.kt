package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.util.MarineLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Coordinates deep-link intents, manual refresh actions, and broadcast updates across all 8 Tideway widgets.
 */
object TidewayWidgetUpdater {
    const val ACTION_WIDGET_REFRESH = "com.example.widget.ACTION_WIDGET_REFRESH"
    const val EXTRA_WIDGET_ROUTE = "extra_widget_route"
    const val EXTRA_WIDGET_LOCATION_ENCODED = "extra_widget_location_encoded"

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val allProviderClasses: List<Class<out BaseTidewayWidgetProvider>> = listOf(
        TideGlanceWidgetProvider::class.java,
        CoastalSnapshotWidgetProvider::class.java,
        SunSkyWidgetProvider::class.java,
        UvSafeSunWidgetProvider::class.java,
        WaterSwellWidgetProvider::class.java,
        MoonTidesWidgetProvider::class.java,
        VancouverBeachWidgetProvider::class.java,
        FavoriteLocationsWidgetProvider::class.java,
    )

    fun buildOpenAppPendingIntent(
        context: Context,
        route: String,
        location: MarineLocation? = null,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WIDGET_ROUTE, route)
            if (location != null) {
                putExtra(EXTRA_WIDGET_LOCATION_ENCODED, MarineLocation.encodeFavorites(listOf(location)))
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun buildRefreshPendingIntent(
        context: Context,
        providerClass: Class<out AppWidgetProvider>,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, providerClass).apply {
            action = ACTION_WIDGET_REFRESH
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Requests a lightweight cache-backed re-render of every currently placed Tideway widget.
     * Safe to invoke after in-app refreshes, unit changes, or location switches.
     */
    fun requestUpdateAll(context: Context, forceNetworkRefresh: Boolean = false) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val activeProviders = allProviderClasses.mapNotNull { cls ->
            val ids = manager.getAppWidgetIds(ComponentName(appContext, cls))
            if (ids.isNotEmpty()) cls to ids else null
        }
        if (activeProviders.isEmpty()) return

        widgetScope.launch {
            runCatching {
                val data = WidgetDataLoader.loadSnapshot(appContext, forceNetworkRefresh = forceNetworkRefresh)
                activeProviders.forEach { (cls, ids) ->
                    val provider = cls.getDeclaredConstructor().newInstance()
                    provider.renderInstances(appContext, manager, ids, data, forceNetworkRefresh)
                }
            }
        }
    }
}

abstract class BaseTidewayWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val data = WidgetDataLoader.loadSnapshot(context, forceNetworkRefresh = false)
                renderInstances(context, appWidgetManager, appWidgetIds, data, forceNetworkRefresh = false)
            } catch (_: Throwable) {
                // Keep previous widget frame intact on unexpected failure
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == TidewayWidgetUpdater.ACTION_WIDGET_REFRESH) {
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val appContext = context.applicationContext
                    val manager = AppWidgetManager.getInstance(appContext)
                    val data = WidgetDataLoader.loadSnapshot(appContext, forceNetworkRefresh = true)
                    // Refresh this widget and all sibling Tideway widgets using the fresh data
                    val ids = manager.getAppWidgetIds(ComponentName(appContext, this@BaseTidewayWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        renderInstances(appContext, manager, ids, data, forceNetworkRefresh = true)
                    }
                    TidewayWidgetUpdater.requestUpdateAll(appContext, forceNetworkRefresh = false)
                } catch (_: Throwable) {
                    // Ignore transient network errors gracefully
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    internal suspend fun renderInstances(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ) {
        for (widgetId in appWidgetIds) {
            val options = appWidgetManager.getAppWidgetOptions(widgetId)
            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180)
            val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            val views = buildRemoteViews(
                context = context,
                widgetId = widgetId,
                minWidthDp = minWidthDp,
                minHeightDp = minHeightDp,
                data = data,
                forceNetworkRefresh = forceNetworkRefresh,
            )
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    protected abstract suspend fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ): RemoteViews
}
