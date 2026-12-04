package dev.neoneon.btlb.feature.loans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import dev.neoneon.btlb.core.model.DueStatus
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.ui.dueStatusText
import dev.neoneon.btlb.core.ui.formattedDueDate
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import java.time.LocalDate
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * A loan in a list: its title, author, due date and due status, for example "Due in 3 days".
 *
 * TalkBack reads the row as one item, for example "Effi Briest. Theodor Fontane. Due date:
 * 17 November 2026. Due in 3 days", so the status is never only in its colour.
 *
 * With [onToggleBookmark] the row has a bookmark button, like iOS's bookmark action on a loan row;
 * TalkBack, which reads the row as one item, offers it as an action of the row ("Add bookmark" or
 * "Remove bookmark") and says that the loan is bookmarked. Toggling gives a haptic.
 *
 * @param today the day the due status is counted from
 * @param onClick opens the loan's details; without it the row can't be pressed
 * @param isBookmarked whether the loan is bookmarked
 * @param onToggleBookmark bookmarks the loan or removes its bookmark; without it the row has no
 * bookmark button
 */
@Composable
fun LoanRow(
    loan: Loan,
    today: LocalDate,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    isBookmarked: Boolean = false,
    onToggleBookmark: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val bookmarkActionLabel = stringResource(
        if (isBookmarked) R.string.loan_remove_bookmark else R.string.loan_add_bookmark,
    )
    val toggleBookmark = {
        haptic.performHapticFeedback(
            if (isBookmarked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
        )
        onToggleBookmark?.invoke()
        Unit
    }
    val dueStatus = loan.dueDate?.let { DueStatus.of(it, today) }
    val dueDateText = loan.dueDate?.let { formattedDueDate(it) }
    val dueStatusText = dueStatus?.let { dueStatusText(it) }

    val description = listOfNotNull(
        loan.title,
        loan.author.takeIf { it.isNotBlank() },
        dueDateText?.let { stringResource(R.string.loan_due_date, it) }
            ?: stringResource(R.string.loan_no_due_date),
        dueStatusText,
        stringResource(R.string.loan_bookmarked).takeIf { isBookmarked },
    ).joinToString(separator = ". ")

    // The click goes before clearAndSetSemantics, which would otherwise clear its action too; the
    // action is also set again, so TalkBack offers it on the row it reads as one item.
    val clickable = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    ListItem(
        modifier = modifier
            .then(clickable)
            .clearAndSetSemantics {
                contentDescription = description
                if (onToggleBookmark != null) {
                    customActions = listOf(
                        CustomAccessibilityAction(label = bookmarkActionLabel) {
                            toggleBookmark()
                            true
                        },
                    )
                }
                if (onClick != null) {
                    // this.onClick: the semantics action, not the parameter of the same name
                    this.onClick(
                        label = null,
                        action = {
                            onClick()
                            true
                        },
                    )
                }
            },
        headlineContent = { Text(loan.title) },
        trailingContent = if (onToggleBookmark != null) {
            {
                // TalkBack uses the row's action; the button is for touch.
                IconButton(onClick = toggleBookmark) {
                    Icon(
                        painter = painterResource(
                            if (isBookmarked) UiR.drawable.ic_bookmark else UiR.drawable.ic_bookmark_border,
                        ),
                        contentDescription = null,
                    )
                }
            }
        } else {
            null
        },
        supportingContent = {
            Column {
                if (loan.author.isNotBlank()) {
                    Text(loan.author)
                }
                Text(dueDateText ?: stringResource(R.string.loan_no_due_date))
                if (dueStatus != null && dueStatusText != null) {
                    Text(
                        text = dueStatusText,
                        fontWeight = FontWeight.Medium,
                        color = if (dueStatus.isUrgent) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        },
    )
}

/** Overdue or due today: shown in the error colour */
private val DueStatus.isUrgent: Boolean
    get() = this is DueStatus.Overdue || this == DueStatus.DueToday

@Preview(showBackground = true)
@Composable
private fun LoanRowPreview() {
    val today = LocalDate.of(2026, 11, 3)
    BtlbTheme(dynamicColor = false) {
        Column {
            LoanRow(
                loan = Loan(
                    title = "Effi Briest",
                    author = "Theodor Fontane",
                    barcode = "M1",
                    dueDate = today.plusDays(3),
                    canRenew = true,
                    renewalsCount = 0,
                    renewalToken = null,
                    lockedByPreorder = false,
                ),
                today = today,
            )
            LoanRow(
                loan = Loan(
                    title = "Kinder- und Hausmärchen",
                    author = "Jacob Grimm, Wilhelm Grimm",
                    barcode = "M2",
                    dueDate = today.minusDays(3),
                    canRenew = false,
                    renewalsCount = 0,
                    renewalToken = null,
                    lockedByPreorder = false,
                ),
                today = today,
            )
        }
    }
}
