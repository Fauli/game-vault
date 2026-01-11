package ch.sbebe.boardgames.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * Broadcast receiver for the Game of the Day widget.
 * Handles widget lifecycle events (add, update, delete).
 */
class GameOfDayWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = GameOfDayWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        // First widget instance added - trigger initial data load
        GameOfDayWidgetUpdater.requestImmediateUpdate(context)
    }
}
