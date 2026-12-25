package com.androgent.nova.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

const val EXTRA_WIDGET_ROUTE = "com.androgent.nova.EXTRA_WIDGET_ROUTE"
const val EXTRA_AUTO_VOICE = "com.androgent.nova.EXTRA_AUTO_VOICE"

private fun buildLaunchIntent(context: Context, route: String, autoVoice: Boolean, requestCode: Int): PendingIntent {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName)
    launch.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        putExtra(EXTRA_WIDGET_ROUTE, route)
        putExtra(EXTRA_AUTO_VOICE, autoVoice)
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        launch,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class AndrogentVoiceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_voice)
            views.setOnClickPendingIntent(
                R.id.widget_voice_root,
                buildLaunchIntent(context, route = "voice", autoVoice = true, requestCode = 1001 + id)
            )
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}

class AndrogentQuickCommandWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_command)
            views.setOnClickPendingIntent(
                R.id.btn_widget_chat,
                buildLaunchIntent(context, route = "chat", autoVoice = false, requestCode = 2001 + id)
            )
            views.setOnClickPendingIntent(
                R.id.btn_widget_mic,
                buildLaunchIntent(context, route = "voice", autoVoice = true, requestCode = 3001 + id)
            )
            views.setOnClickPendingIntent(
                R.id.btn_widget_notes,
                buildLaunchIntent(context, route = "memory", autoVoice = false, requestCode = 4001 + id)
            )
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
