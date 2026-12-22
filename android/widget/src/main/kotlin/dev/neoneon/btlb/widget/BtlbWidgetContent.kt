package dev.neoneon.btlb.widget

import android.content.Context
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import dev.neoneon.btlb.core.model.DueStatus
import dev.neoneon.btlb.core.ui.text
import dev.neoneon.btlb.widget.WidgetState.NextReturn

/** The layouts of the widget, one for each size it can be given, see [BtlbWidget.sizeMode] */
internal enum class WidgetSize(
    /** How many loans the layout lists */
    val itemLimit: Int,
) {
    /** Only the days until the next due date */
    SMALL(itemLimit = 0),

    /** The days on the left, two loans on the right */
    MEDIUM(itemLimit = 2),

    /** The days on top, four loans below */
    LARGE(itemLimit = 4);

    companion object {

        /** The layout for a widget of the given size, as Glance reports it in [LocalSize] */
        fun of(size: DpSize): WidgetSize = when {
            size.width < BtlbWidget.MEDIUM.width -> SMALL
            size.height < BtlbWidget.LARGE.height -> MEDIUM
            else -> LARGE
        }
    }
}

/**
 * The widget for the given state, in the layout of its current size ([LocalSize]): the counterpart
 * of iOS's small, medium and large widget views. Without an account, or without an active one, it
 * says so and tapping it opens the accounts; otherwise it shows the days until the next due date
 * and the loans due soonest, each of which opens the loan in the app.
 *
 * A screen reader gets the days as a sentence ("3 days until the next return date"), where the
 * widget shows the number alone, or the panda when there is no loan, as on iOS.
 */
@Composable
fun BtlbWidgetContent(state: WidgetState) {
    val context = LocalContext.current
    val size = WidgetSize.of(LocalSize.current)

    GlanceTheme {
        WidgetBackground {
            when (state) {
                WidgetState.NoAccount ->
                    Hint(
                        text = context.getString(
                            if (size == WidgetSize.SMALL) R.string.widget_no_account else R.string.widget_no_account_long,
                        ),
                    )
                is WidgetState.NoActiveAccount ->
                    Hint(
                        text = context.getString(
                            when {
                                state.accountCount == 1 && size == WidgetSize.SMALL -> R.string.widget_account_not_active
                                state.accountCount == 1 -> R.string.widget_account_not_active_long
                                size == WidgetSize.SMALL -> R.string.widget_no_active_accounts
                                else -> R.string.widget_no_active_accounts_long
                            },
                        ),
                    )
                is WidgetState.Content -> when (size) {
                    WidgetSize.SMALL -> SmallContent(state)
                    WidgetSize.MEDIUM -> MediumContent(state)
                    WidgetSize.LARGE -> LargeContent(state)
                }
            }
        }
    }
}

/** The widget's background and padding around its layout */
@Composable
private fun WidgetBackground(content: @Composable () -> Unit) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .padding(12.dp),
        content = content,
    )
}

/** No account or no active account: a sentence, and a tap opens the accounts */
@Composable
private fun Hint(text: String) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionStartActivity(WidgetLinks.accounts(context))),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, textAlign = TextAlign.Center),
        )
    }
}

@Composable
private fun SmallContent(state: WidgetState.Content) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionStartActivity(WidgetLinks.accounts(context))),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NextReturnSummary(state, isLong = false, alignment = Alignment.CenterHorizontally)
    }
}

@Composable
private fun MediumContent(state: WidgetState.Content) {
    Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = GlanceModifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            NextReturnSummary(state, isLong = true, alignment = Alignment.CenterHorizontally)
        }
        Spacer(GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Loans(state, WidgetSize.MEDIUM)
        }
    }
}

@Composable
private fun LargeContent(state: WidgetState.Content) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            NextReturnSummary(state, isLong = true, alignment = Alignment.Start, isInline = true)
        }
        Spacer(GlanceModifier.height(8.dp))
        Loans(state, WidgetSize.LARGE)
    }
}

/**
 * The days until the next due date, as a number ("!" when it has passed, the panda when there is no
 * loan) with its subtitle, read by a screen reader as one sentence
 */
@Composable
private fun NextReturnSummary(
    state: WidgetState.Content,
    isLong: Boolean,
    alignment: Alignment.Horizontal,
    isInline: Boolean = false,
) {
    val context = LocalContext.current
    val resources = context.resources
    val digits = state.nextReturn.digits()
    val subtitle = state.nextReturn.subtitle(context, isLong)
    val description = state.nextReturn.description(resources)

    val digitsText: @Composable () -> Unit = {
        Text(
            text = digits,
            style = TextStyle(
                color = if (state.nextReturn == NextReturn.Overdue) GlanceTheme.colors.error else GlanceTheme.colors.onSurface,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
    val subtitleText: @Composable () -> Unit = {
        Text(
            text = subtitle,
            maxLines = 2,
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 12.sp,
                textAlign = if (alignment == Alignment.Start) TextAlign.Start else TextAlign.Center,
            ),
        )
    }

    if (isInline) {
        Row(
            modifier = GlanceModifier.semantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            digitsText()
            Spacer(GlanceModifier.width(12.dp))
            subtitleText()
        }
    } else {
        Column(
            modifier = GlanceModifier.semantics { contentDescription = description },
            horizontalAlignment = alignment,
        ) {
            digitsText()
            subtitleText()
        }
    }
}

/** The loans the layout has room for, then "and 3 more" for the others */
@Composable
private fun Loans(state: WidgetState.Content, size: WidgetSize) {
    val context = LocalContext.current
    val shown = state.items.take(size.itemLimit)

    if (shown.isEmpty()) return

    shown.forEach { item -> LoanItem(item, state) }
    val hidden = state.hiddenCount(shown.size)
    if (hidden > 0) {
        Text(
            text = context.resources.getQuantityString(R.plurals.widget_and_more, hidden, hidden),
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
        )
    }
}

/** A loan: its title and when it is due; tapping it opens it in the app */
@Composable
private fun LoanItem(item: WidgetState.Item, state: WidgetState.Content) {
    val context = LocalContext.current
    val status = item.dueDate?.let { DueStatus.of(it, state.today) }
    val statusText = status?.text(context.resources) ?: context.getString(R.string.widget_no_due_date)
    val isUrgent = status is DueStatus.Overdue || status == DueStatus.DueToday

    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .semantics { contentDescription = "${item.title}. $statusText" }
            .clickable(actionStartActivity(WidgetLinks.loan(context, item.loanId))),
    ) {
        Text(
            text = item.title,
            maxLines = 1,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium),
        )
        Text(
            text = statusText,
            maxLines = 1,
            style = TextStyle(
                color = if (isUrgent) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
                fontSize = 12.sp,
            ),
        )
    }
}

// The texts of NextReturn, the counterpart of iOS's daysUntilNextReturnDate... properties

/** The number of days for the small summary: "!" when overdue, the panda when there is no loan */
internal fun NextReturn.digits(): String = when (this) {
    NextReturn.None -> PANDA
    NextReturn.Overdue -> "!"
    is NextReturn.InDays -> days.toString()
}

/** What a screen reader says for the summary, a sentence where the widget shows a number */
internal fun NextReturn.description(resources: Resources): String = when (this) {
    NextReturn.None -> resources.getString(R.string.widget_no_loans)
    NextReturn.Overdue -> resources.getString(R.string.widget_overdue)
    is NextReturn.InDays -> resources.getQuantityString(R.plurals.widget_days_until_next_return_date, days, days)
}

/** What stands under the number; the small layout has less room than the others */
internal fun NextReturn.subtitle(context: Context, isLong: Boolean): String = when (this) {
    NextReturn.None -> context.getString(R.string.widget_nothing_loaned)
    NextReturn.Overdue -> context.getString(R.string.widget_overdue_subtitle)
    is NextReturn.InDays ->
        context.getString(if (isLong) R.string.widget_until_next_return_date_long else R.string.widget_until_next_return_date)
}

private const val PANDA = "🐼"
