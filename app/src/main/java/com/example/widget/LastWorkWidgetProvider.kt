package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.LastWorkStore
import com.example.model.LastWorkRecord
import com.example.util.ArabicUtils

class LastWorkWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val store = LastWorkStore(context)
    val latest = store.getLatestWork()
    appWidgetIds.forEach { widgetId ->
      updateWidget(context, appWidgetManager, widgetId, latest)
    }
  }

  companion object {
    const val EXTRA_OPEN_DOC_ID = "extra_open_doc_id"

    fun updateAll(context: Context) {
      try {
        val appWidgetManager = AppWidgetManager.getInstance(context) ?: return
        val componentName = ComponentName(context, LastWorkWidgetProvider::class.java)
        val ids = appWidgetManager.getAppWidgetIds(componentName)
        if (ids != null && ids.isNotEmpty()) {
          val store = LastWorkStore(context)
          val latest = store.getLatestWork()
          ids.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId, latest)
          }
        }
      } catch (_: Exception) {}
    }

    fun updateWidget(
      context: Context,
      appWidgetManager: AppWidgetManager,
      widgetId: Int,
      record: LastWorkRecord?,
    ) {
      val views = RemoteViews(context.packageName, R.layout.widget_last_work)
      if (record != null) {
        views.setViewVisibility(R.id.widget_content_container, View.VISIBLE)
        views.setViewVisibility(R.id.widget_empty_container, View.GONE)
        views.setTextViewText(R.id.widget_doc_name, record.docName)

        val actionLabel = context.getString(record.action.labelRes)
        val timeStr = ArabicUtils.formatRelativeTime(record.timestampEpochMs)
        views.setTextViewText(R.id.widget_doc_status, "$actionLabel • $timeStr")

        val intent = Intent(context, MainActivity::class.java).apply {
          action = Intent.ACTION_VIEW
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
          putExtra(EXTRA_OPEN_DOC_ID, record.docId)
        }
        val pendingIntent = PendingIntent.getActivity(
          context,
          widgetId,
          intent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
        views.setOnClickPendingIntent(R.id.widget_btn_continue, pendingIntent)
      } else {
        views.setViewVisibility(R.id.widget_content_container, View.GONE)
        views.setViewVisibility(R.id.widget_empty_container, View.VISIBLE)

        val intent = Intent(context, MainActivity::class.java).apply {
          action = Intent.ACTION_VIEW
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
          context,
          widgetId,
          intent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
      }
      appWidgetManager.updateAppWidget(widgetId, views)
    }
  }
}
