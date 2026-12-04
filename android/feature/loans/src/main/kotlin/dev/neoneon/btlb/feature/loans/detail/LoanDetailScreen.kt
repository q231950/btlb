package dev.neoneon.btlb.feature.loans.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import dev.neoneon.btlb.core.model.DueStatus
import dev.neoneon.btlb.core.model.LibraryError
import dev.neoneon.btlb.core.model.Loan
import dev.neoneon.btlb.core.model.LoanInfo
import dev.neoneon.btlb.core.model.NextReminder
import dev.neoneon.btlb.core.model.ReminderKind
import dev.neoneon.btlb.core.ui.ProgressButton
import dev.neoneon.btlb.core.ui.dueStatusText
import dev.neoneon.btlb.core.ui.formattedDueDate
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.loans.LoansDependencies
import dev.neoneon.btlb.feature.loans.R
import java.time.LocalDate
import java.time.ZoneId
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * The loan with the given ID with its details and its renewal, with its own view model.
 *
 * @param onBack goes back to where the loan was opened from
 * @param onRequestReview asks for a rating of the app, after enough renewals
 */
@Composable
fun LoanDetailRoute(
    loanId: Long,
    dependencies: LoansDependencies,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestReview: () -> Unit = {},
) {
    val viewModel: LoanDetailViewModel =
        viewModel(factory = LoanDetailViewModel.factory(loanId, dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnRequestReview by rememberUpdatedState(onRequestReview)

    val requestsReview = (state as? LoanDetailUiState.Loaded)?.requestsReview == true
    LaunchedEffect(requestsReview) {
        if (requestsReview) {
            currentOnRequestReview()
            viewModel.onReviewRequested()
        }
    }

    LoanDetailScreen(
        state = state,
        onBack = onBack,
        onRenewRequested = viewModel::onRenewRequested,
        onRenewCancelled = viewModel::onRenewCancelled,
        onRenewConfirmed = viewModel::onRenewConfirmed,
        onRenewalFeedbackGiven = viewModel::onRenewalFeedbackGiven,
        modifier = modifier,
        onToggleBookmark = viewModel::onToggleBookmark,
    )
}

/**
 * A loan with its details, the counterpart of `LoanDetailView` on iOS (with a bookmark toggle in the top bar): the cover, title and author,
 * renewal, due date with due status, renewals, reservations, volume, barcode, shelf mark and what
 * else the library says about it.
 *
 * "Renew" asks first, shows progress, then the new due date or why the renewal failed, with a
 * haptic; TalkBack reads the result as it appears. A loan that can't be renewed says so instead of
 * offering the button.
 */
@Composable
fun LoanDetailScreen(
    state: LoanDetailUiState,
    onBack: () -> Unit,
    onRenewRequested: () -> Unit,
    onRenewCancelled: () -> Unit,
    onRenewConfirmed: () -> Unit,
    onRenewalFeedbackGiven: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleBookmark: () -> Unit = {},
) {
    val loaded = state as? LoanDetailUiState.Loaded
    val haptic = LocalHapticFeedback.current
    RenewalFeedback(renewal = loaded?.renewal, onFeedbackGiven = onRenewalFeedbackGiven)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    if (loaded != null) {
                        Text(loaded.loan.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_arrow_back),
                            contentDescription = stringResource(UiR.string.back),
                        )
                    }
                },
                actions = {
                    if (loaded != null) {
                        // The label says what the button does now, as a toggle's state changes
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(
                                    if (loaded.isBookmarked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                                )
                                onToggleBookmark()
                            },
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (loaded.isBookmarked) UiR.drawable.ic_bookmark else UiR.drawable.ic_bookmark_border,
                                ),
                                contentDescription = stringResource(
                                    if (loaded.isBookmarked) R.string.loan_remove_bookmark else R.string.loan_add_bookmark,
                                ),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (state) {
            // Reading the loan takes a moment.
            LoanDetailUiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
            LoanDetailUiState.NotFound -> Text(
                text = stringResource(R.string.loan_detail_not_found),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .padding(padding)
                    .padding(16.dp),
            )
            is LoanDetailUiState.Loaded -> LoanDetailContent(
                state = state,
                onRenewRequested = onRenewRequested,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
        }
    }

    if (loaded?.renewal == RenewalState.Confirming) {
        AlertDialog(
            onDismissRequest = onRenewCancelled,
            title = { Text(stringResource(R.string.renewal_confirmation_title)) },
            confirmButton = {
                TextButton(onClick = onRenewConfirmed) {
                    Text(stringResource(R.string.renewal_renew))
                }
            },
            dismissButton = {
                TextButton(onClick = onRenewCancelled) {
                    Text(stringResource(UiR.string.cancel))
                }
            },
        )
    }
}

/**
 * The haptic for a renewal's result, given once, as `FeedbackController` gives it on iOS: a
 * confirmation when it was renewed, a rejection when it failed.
 */
@Composable
private fun RenewalFeedback(renewal: RenewalState?, onFeedbackGiven: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val currentOnFeedbackGiven by rememberUpdatedState(onFeedbackGiven)

    LaunchedEffect(renewal) {
        val feedback = when (renewal) {
            is RenewalState.Renewed -> HapticFeedbackType.Confirm.takeUnless { renewal.isFeedbackGiven }
            is RenewalState.Failed -> HapticFeedbackType.Reject.takeUnless { renewal.isFeedbackGiven }
            else -> null
        }
        if (feedback != null) {
            haptic.performHapticFeedback(feedback)
            currentOnFeedbackGiven()
        }
    }
}

@Composable
private fun LoanDetailContent(
    state: LoanDetailUiState.Loaded,
    onRenewRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loan = state.loan

    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        loan.coverUrl?.let { url ->
            // Decoration, the title follows; TalkBack would otherwise read the cover as "image".
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .padding(top = 16.dp),
            )
        }

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = loan.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            if (loan.author.isNotBlank()) {
                Text(
                    text = loan.author,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        RenewalSection(
            loan = loan,
            renewal = state.renewal,
            onRenewRequested = onRenewRequested,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        HorizontalDivider(modifier = Modifier.padding(top = 16.dp))

        LoanDetails(loan = loan, today = state.today, nextReminder = state.nextReminder)
    }
}

@Composable
private fun RenewalSection(
    loan: Loan,
    renewal: RenewalState,
    onRenewRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (loan.canRenew) {
            ProgressButton(
                text = stringResource(R.string.renewal_renew),
                onClick = onRenewRequested,
                inProgress = renewal == RenewalState.Renewing,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(
                text = stringResource(R.string.renewal_not_renewable),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        when (renewal) {
            is RenewalState.Renewed -> RenewalResultCard(
                title = renewal.newDueDate
                    ?.let { stringResource(R.string.renewal_renewed_now_due, formattedDueDate(it)) }
                    ?: stringResource(R.string.renewal_renewed),
                message = null,
                isFailure = false,
            )
            is RenewalState.Failed -> RenewalResultCard(
                title = stringResource(R.string.renewal_failed),
                message = renewalFailureMessage(renewal.error),
                isFailure = true,
            )
            else -> Unit
        }
    }
}

/**
 * The result of a renewal. TalkBack reads it when it appears, as VoiceOver announces it on iOS
 * (`RenewalAnnouncement`): a failure interrupts, a success waits its turn.
 */
@Composable
private fun RenewalResultCard(title: String, message: String?, isFailure: Boolean) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                liveRegion = if (isFailure) LiveRegionMode.Assertive else LiveRegionMode.Polite
            },
        colors = if (isFailure) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        } else {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (message != null) {
                Text(text = message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun LoanDetails(loan: Loan, today: LocalDate, nextReminder: NextReminder?) {
    val dueStatus = loan.dueDate?.let { DueStatus.of(it, today) }

    DetailRow(
        label = stringResource(R.string.loan_detail_loaned_until),
        value = loan.dueDate?.let { formattedDueDate(it) } ?: stringResource(R.string.loan_no_due_date),
        supporting = dueStatus?.let { dueStatusText(it) },
        isSupportingUrgent = dueStatus is DueStatus.Overdue || dueStatus == DueStatus.DueToday,
    )
    val dueDate = loan.dueDate
    if (nextReminder != null && dueDate != null) {
        ReminderRow(text = nextReminderText(nextReminder, dueDate = dueDate, today = today))
    }
    DetailRow(
        label = stringResource(R.string.loan_detail_renewals),
        value = loan.renewalsCount.toString(),
    )
    DetailRow(
        label = stringResource(R.string.loan_detail_reservations),
        value = stringResource(
            if (loan.lockedByPreorder) {
                R.string.loan_detail_locked_by_preorder
            } else {
                R.string.loan_detail_not_locked_by_preorder
            },
        ),
    )
    // Missing details have no row, as on iOS for the volume: an empty value says nothing.
    loan.volume?.takeIf { it.isNotBlank() }?.let {
        DetailRow(label = stringResource(R.string.loan_detail_volume), value = it)
    }
    loan.barcode.takeIf { it.isNotBlank() }?.let {
        DetailRow(label = stringResource(R.string.loan_detail_barcode), value = it)
    }
    loan.shelfMark?.takeIf { it.isNotBlank() }?.let {
        DetailRow(label = stringResource(R.string.loan_detail_shelf_mark), value = it)
    }
    loan.extraInfo.filter { it.value.isNotBlank() }.forEach { info ->
        DetailRow(label = info.label, value = info.value)
    }
}

/**
 * When the loan is reminded of next, in iOS's words (`LoanViewModel.notificationDescription`): the
 * day of the next reminder, or that the loan is due today or tomorrow.
 */
@Composable
private fun nextReminderText(nextReminder: NextReminder, dueDate: LocalDate, today: LocalDate): String =
    when {
        dueDate == today -> stringResource(R.string.loan_detail_reminder_due_today)
        dueDate == today.plusDays(1) -> stringResource(R.string.loan_detail_reminder_due_tomorrow)
        dueDate.isBefore(today) -> stringResource(
            R.string.loan_detail_reminder_overdue,
            formattedDueDate(nextReminder.at.toLocalDate()),
        )
        else -> stringResource(
            R.string.loan_detail_reminder_on,
            formattedDueDate(nextReminder.at.toLocalDate()),
        )
    }

/** The next reminder, with a clock as on iOS; the icon is decoration, the text says it all. */
@Composable
private fun ReminderRow(text: String) {
    ListItem(
        leadingContent = {
            Icon(painter = painterResource(UiR.drawable.ic_schedule), contentDescription = null)
        },
        headlineContent = { Text(text) },
    )
}

/** A label and its value, read by TalkBack as one item, for example "Barcode, M12345". */
@Composable
private fun DetailRow(
    label: String,
    value: String,
    supporting: String? = null,
    isSupportingUrgent: Boolean = false,
) {
    val overline: (@Composable () -> Unit)? = if (label.isNotBlank()) {
        { Text(label) }
    } else {
        null
    }
    val supportingText: (@Composable () -> Unit)? = if (supporting != null) {
        {
            Text(
                text = supporting,
                fontWeight = FontWeight.Medium,
                color = if (isSupportingUrgent) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    } else {
        null
    }

    ListItem(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        overlineContent = overline,
        headlineContent = { Text(value) },
        supportingContent = supportingText,
    )
}

@Preview(showBackground = true)
@Composable
private fun LoanDetailScreenPreview() {
    val today = LocalDate.of(2026, 11, 3)
    BtlbTheme(dynamicColor = false) {
        LoanDetailScreen(
            state = LoanDetailUiState.Loaded(
                loan = Loan(
                    title = "Effi Briest",
                    author = "Theodor Fontane",
                    barcode = "DEMO-0002",
                    dueDate = today.plusDays(9),
                    canRenew = true,
                    renewalsCount = 1,
                    renewalToken = null,
                    lockedByPreorder = false,
                    shelfMark = "DE 5 FON",
                    extraInfo = listOf(LoanInfo(label = "Standort", value = "Erwachsenenbibliothek")),
                ),
                today = today,
                renewal = RenewalState.Failed(LibraryError.RenewalRefused(reason = null)),
                nextReminder = NextReminder(
                    at = today.plusDays(6).atTime(6, 0).atZone(ZoneId.of("Europe/Berlin")),
                    kind = ReminderKind.DUE_SOON,
                ),
            ),
            onBack = {},
            onRenewRequested = {},
            onRenewCancelled = {},
            onRenewConfirmed = {},
            onRenewalFeedbackGiven = {},
        )
    }
}
