package com.offlinecurrencyconverter.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.offlinecurrencyconverter.app.MainActivity
import com.offlinecurrencyconverter.app.R
import com.offlinecurrencyconverter.app.ui.components.NumberFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CurrencyWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                render(context.applicationContext, appWidgetManager, appWidgetIds)
            } catch (error: Exception) {
                Log.w("CurrencyWidget", "Widget update failed", error)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        suspend fun updateAllWidgets(context: Context) = withContext(Dispatchers.IO) {
            val manager = AppWidgetManager.getInstance(context)
            val provider = ComponentName(context, CurrencyWidgetProvider::class.java)
            render(context, manager, manager.getAppWidgetIds(provider))
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            val views = RemoteViews(context.packageName, R.layout.widget_currency_converter)
            val openConverter = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_rate, openConverter)
            val label = try {
                val entryPoint = WidgetEntryPoint.from(context)
                val preferences = entryPoint.preferencesManager()
                val source = preferences.sourceCurrency.first() ?: "USD"
                val target = preferences.targetCurrency.first() ?: "EUR"
                val rate = entryPoint.exchangeRates().getRate(source, target)?.rate
                val formatted = rate?.let(NumberFormatter::formatRowAmount) ?: "--"
                "1 $source = $formatted $target"
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("CurrencyWidget", "Could not read the cached rate", error)
                "--"
            }
            views.setTextViewText(R.id.widget_rate, label)
            manager.updateAppWidget(ids, views)
        }
    }
}
