package com.lunaru.controlfinanciero.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.lunaru.controlfinanciero.R
import java.util.Locale

/**
 * Fuente de datos de la grilla del calendario. RemoteViews solo permite una
 * plantilla de click para toda la colección: el día concreto viaja en el
 * fill-in intent de cada celda. Así el launcher no maneja 31 acciones distintas.
 */
class CitasCalendarService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        CitasCalendarFactory(applicationContext)
}

private class CitasCalendarFactory(
    private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

    private var snapshot: CalendarSnapshot? = null

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        snapshot = WidgetStore(context).loadCalendarSnapshot()
        val data = snapshot
        android.util.Log.d(
            "CitasCalendar",
            "Grilla actualizada: mes=${data?.monthKey} días=${data?.daysInMonth} " +
                "seleccionado=${data?.selectedDate}",
        )
    }

    override fun onDestroy() {
        snapshot = null
    }

    override fun getCount(): Int {
        val data = snapshot ?: return 0
        val used = data.firstDayOffset + data.daysInMonth
        if (used <= 0) return 0
        // Rellenar hasta completar semanas de 7 para que la grilla quede alineada.
        return ((used + 6) / 7) * 7
    }

    override fun getViewAt(position: Int): RemoteViews {
        val data = snapshot
        val layoutId = when (data?.cellSize ?: 1) {
            0 -> R.layout.citas_widget_day_small
            2 -> R.layout.citas_widget_day_large
            3 -> R.layout.citas_widget_day_xlarge
            else -> R.layout.citas_widget_day
        }
        val views = RemoteViews(context.packageName, layoutId)
        views.setViewVisibility(R.id.widget_day_selected_bg, View.GONE)
        views.setViewVisibility(R.id.widget_day_dot, View.GONE)

        if (data == null) {
            views.setTextViewText(R.id.widget_day_number, "")
            return views
        }

        val day = position - data.firstDayOffset + 1
        if (day < 1 || day > data.daysInMonth) {
            views.setTextViewText(R.id.widget_day_number, "")
            return views
        }

        val dateKey = String.format(Locale.US, "%s-%02d", data.monthKey, day)
        val isSelected = dateKey == data.selectedDate
        val isToday = dateKey == data.todayStr
        val hasCita = dateKey in data.occupiedDates
        val accent = data.accentArgb
        val textColor = when {
            isSelected -> contrastingTextColor(accent)
            isToday -> accent
            hasCita -> AndroidColor.WHITE
            else -> 0xFFA1A1AA.toInt()
        }

        views.setTextViewText(R.id.widget_day_number, day.toString())
        views.setTextColor(R.id.widget_day_number, textColor)

        if (isSelected) {
            views.setViewVisibility(R.id.widget_day_selected_bg, View.VISIBLE)
            views.setInt(R.id.widget_day_selected_bg, "setColorFilter", accent)
        }

        if (hasCita) {
            views.setViewVisibility(R.id.widget_day_dot, View.VISIBLE)
            views.setInt(
                R.id.widget_day_dot,
                "setColorFilter",
                if (isSelected) contrastingTextColor(accent) else accent,
            )
        }

        views.setOnClickFillInIntent(
            R.id.widget_day_cell,
            Intent().putExtra(EXTRA_SELECTED_DATE, dateKey),
        )
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 4

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = false
}
