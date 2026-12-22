package dev.neoneon.btlb.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent

/**
 * BTLB's home screen widget (ADR 0017): the days until the next due date and, where there is room,
 * the loans due soonest. One widget with [responsive sizes][sizeMode] stands for iOS's small,
 * medium and large families; the layouts are in [BtlbWidgetContent].
 *
 * Every time the widget is drawn it reads its state from Room, through the app's container
 * ([WidgetDependenciesProvider]); [updateWidgetsOnChanges] draws it again after every refresh and
 * renewal.
 */
class BtlbWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dependencies = (context.applicationContext as WidgetDependenciesProvider).widgetDependencies
        val state = dependencies.currentWidgetState()

        provideContent { BtlbWidgetContent(state) }
    }

    companion object {

        /** About 2 by 2 cells: the days until the next due date */
        val SMALL = DpSize(110.dp, 110.dp)

        /** About 4 by 2 cells: the days and the two loans due soonest */
        val MEDIUM = DpSize(250.dp, 110.dp)

        /** About 4 by 4 cells: the days and the four loans due soonest */
        val LARGE = DpSize(250.dp, 250.dp)
    }
}

/** Android makes the widget through this receiver, which the manifest declares. */
class BtlbWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = BtlbWidget()
}
