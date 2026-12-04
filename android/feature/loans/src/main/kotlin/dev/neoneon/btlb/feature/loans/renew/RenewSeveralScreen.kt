package dev.neoneon.btlb.feature.loans.renew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.neoneon.btlb.core.model.DueStatus
import dev.neoneon.btlb.core.ui.dueStatusText
import dev.neoneon.btlb.core.ui.formattedDueDate
import dev.neoneon.btlb.feature.loans.LoansDependencies
import dev.neoneon.btlb.feature.loans.R
import dev.neoneon.btlb.feature.loans.detail.renewalFailureMessage
import java.time.LocalDate
import dev.neoneon.btlb.core.ui.R as UiR

/**
 * "Renew Items" with its own view model: all renewable loans of the active accounts to choose from,
 * renewed together.
 *
 * @param onBack leaves the screen, from the back button and from "Done"
 */
@Composable
fun RenewSeveralRoute(
    dependencies: LoansDependencies,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: RenewSeveralViewModel = viewModel(factory = RenewSeveralViewModel.factory(dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    RenewSeveralScreen(
        state = state,
        onBack = onBack,
        onToggle = viewModel::onToggle,
        onSelectAll = viewModel::onSelectAll,
        onClearSelection = viewModel::onClearSelection,
        onRenew = viewModel::onRenew,
        onRenewMore = viewModel::onRenewMore,
        modifier = modifier,
    )
}

/**
 * The counterpart of iOS's "Renew items" Shortcut as a screen (ADR 0017): the renewable loans with
 * their accounts and due status, each with a checkbox, and a button that renews the chosen ones.
 * Renewing without choosing says that nothing was chosen. The result says whether all, some or none
 * were renewed, with the new due date or the reason for each loan; TalkBack reads it as it appears.
 */
@Composable
fun RenewSeveralScreen(
    state: RenewSeveralUiState,
    onBack: () -> Unit,
    onToggle: (loanId: Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onRenew: () -> Unit,
    onRenewMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.renew_several_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(UiR.drawable.ic_arrow_back),
                            contentDescription = stringResource(UiR.string.back),
                        )
                    }
                },
                actions = {
                    if (state is RenewSeveralUiState.Choosing) {
                        val allSelected = state.selected.size == state.items.size
                        TextButton(onClick = if (allSelected) onClearSelection else onSelectAll) {
                            Text(
                                stringResource(
                                    if (allSelected) R.string.renew_several_clear_selection else R.string.renew_several_select_all,
                                ),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        val content = Modifier
            .fillMaxSize()
            .padding(padding)
        when (state) {
            // Reading the accounts takes a moment.
            RenewSeveralUiState.Loading -> Box(content)
            RenewSeveralUiState.NothingRenewable ->
                Message(
                    title = stringResource(R.string.renew_several_nothing_renewable),
                    hint = stringResource(R.string.renew_several_nothing_renewable_hint),
                    modifier = content,
                )
            is RenewSeveralUiState.Choosing ->
                Choosing(state, onToggle = onToggle, onRenew = onRenew, modifier = content)
            is RenewSeveralUiState.Renewing -> Renewing(state.count, modifier = content)
            is RenewSeveralUiState.Done ->
                Done(state.outcome, onDone = onBack, onRenewMore = onRenewMore, modifier = content)
        }
    }
}

/** A title and a hint under it, centred, as iOS's empty and "nothing selected" views say it */
@Composable
private fun Message(title: String, hint: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(text = hint, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Choosing(
    state: RenewSeveralUiState.Choosing,
    onToggle: (loanId: Long) -> Unit,
    onRenew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(state.items, key = { it.loan.id }) { item ->
                RenewableRow(
                    item = item,
                    today = state.today,
                    isSelected = item.loan.id in state.selected,
                    onToggle = { onToggle(item.loan.id) },
                )
                HorizontalDivider()
            }
        }
        if (state.showsNoSelectionHint) {
            // A live region, so TalkBack says it when the button was pressed without a choice
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(
                    text = stringResource(R.string.renew_several_none_selected),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.renew_several_none_selected_hint),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        val count = state.selected.size
        Button(
            onClick = onRenew,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                if (count == 0) {
                    stringResource(R.string.renewal_renew)
                } else {
                    pluralStringResource(R.plurals.renew_several_button, count, count)
                },
            )
        }
    }
}

/** A renewable loan with a checkbox; the whole row is the checkbox for touch and for TalkBack */
@Composable
private fun RenewableRow(
    item: RenewableItem,
    today: LocalDate,
    isSelected: Boolean,
    onToggle: () -> Unit,
) {
    val loan = item.loan
    val status = loan.dueDate?.let { DueStatus.of(it, today) }
    ListItem(
        modifier = Modifier.toggleable(value = isSelected, role = Role.Checkbox, onValueChange = { onToggle() }),
        leadingContent = { Checkbox(checked = isSelected, onCheckedChange = null) },
        headlineContent = { Text(loan.title) },
        supportingContent = {
            Column {
                Text(stringResource(R.string.renew_several_item_account, item.accountTitle))
                Text(
                    text = status?.let { dueStatusText(it) } ?: stringResource(R.string.loan_no_due_date),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
private fun Renewing(count: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(
            text = pluralStringResource(R.plurals.renew_several_renewing, count, count),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun Done(
    outcome: RenewalOutcome,
    onDone: () -> Unit,
    onRenewMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chosen = outcome.chosenCount
    val headline = when {
        outcome.isAllRenewed -> pluralStringResource(R.plurals.renew_several_all_renewed, chosen, chosen)
        outcome.isNoneRenewed -> pluralStringResource(R.plurals.renew_several_none_renewed, chosen, chosen)
        else -> stringResource(R.string.renew_several_some_renewed, outcome.renewed.size, chosen)
    }

    Column(modifier = modifier) {
        LazyColumn(modifier = Modifier.weight(1f)) {
            item(key = "headline") {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .padding(16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (outcome.renewed.isNotEmpty()) {
                item(key = "renewed-heading") { SectionHeading(stringResource(R.string.renew_several_renewed_heading)) }
                items(outcome.renewed.size, key = { "renewed-$it" }) { index ->
                    val renewed = outcome.renewed[index]
                    ListItem(
                        headlineContent = { Text(renewed.title) },
                        supportingContent = {
                            Text(
                                renewed.newDueDate?.let { stringResource(R.string.renewal_renewed_now_due, formattedDueDate(it)) }
                                    ?: stringResource(R.string.renewal_renewed),
                            )
                        },
                    )
                }
            }
            if (outcome.failed.isNotEmpty()) {
                item(key = "failed-heading") { SectionHeading(stringResource(R.string.renew_several_failed_heading)) }
                items(outcome.failed.size, key = { "failed-$it" }) { index ->
                    val failed = outcome.failed[index]
                    ListItem(
                        headlineContent = { Text(failed.title) },
                        supportingContent = { Text(renewalFailureMessage(failed.error)) },
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(onClick = onRenewMore) { Text(stringResource(R.string.renew_several_renew_more)) }
            Button(onClick = onDone) { Text(stringResource(R.string.renew_several_done)) }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { heading() },
    )
}
