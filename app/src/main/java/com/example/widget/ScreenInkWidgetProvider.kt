package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.overlay.ScreenDrawOverlayService

class ScreenInkWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_START_OVERLAY) {
            if (Settings.canDrawOverlays(context)) {
                ScreenDrawOverlayService.start(context)
            } else {
                val open = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(MainActivity.EXTRA_ACTION, MainActivity.ACTION_REQUEST_OVERLAY)
                }
                context.startActivity(open)
            }
        }
    }

    companion object {
        private const val ACTION_START_OVERLAY = "com.example.widget.ACTION_START_OVERLAY"

        fun updateWidget(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_screenink)

            val drawIntent = Intent(context, ScreenInkWidgetProvider::class.java).apply {
                action = ACTION_START_OVERLAY
            }
            val drawPending = PendingIntent.getBroadcast(
                context,
                301,
                drawIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_start_draw_btn, drawPending)

            val notebookIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_ACTION, MainActivity.ACTION_OPEN_NOTEBOOKS)
            }
            val notebookPending = PendingIntent.getActivity(
                context,
                302,
                notebookIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_notebook_btn, notebookPending)

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
