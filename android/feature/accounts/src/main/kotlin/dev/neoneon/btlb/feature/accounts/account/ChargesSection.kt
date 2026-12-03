package dev.neoneon.btlb.feature.accounts.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.neoneon.btlb.core.model.Charge
import dev.neoneon.btlb.core.model.Euros
import dev.neoneon.btlb.core.model.sum
import dev.neoneon.btlb.core.ui.formattedDueDate
import dev.neoneon.btlb.core.ui.theme.BtlbTheme
import dev.neoneon.btlb.feature.accounts.R
import java.time.LocalDate
import java.util.Locale

/**
 * From this font scale on, a charge's amount goes below its reason instead of beside it, like
 * `AdaptiveStack` on iOS stacks them at accessibility text sizes.
 */
private const val STACKED_FONT_SCALE = 1.5f

/**
 * The charges of an account below its loans, the counterpart of `AccountChargesRows` on iOS: a
 * "Charges" heading, a row for each charge with its reason, item, day and amount, then what is owed
 * together, or iOS's congratulation when every charge is settled. Nothing at all when the account
 * has no charges.
 *
 * Each row and the sum are read by TalkBack as one item, for example "Säumnisgebühr. Kinder- und
 * Hausmärchen. 3 November 2026. €1.50".
 *
 * @param keyPrefix keeps the items' keys apart from those of other accounts in the same list
 */
internal fun LazyListScope.chargesSection(charges: List<Charge>, keyPrefix: String = "") {
    if (charges.isEmpty()) return

    item(key = "${keyPrefix}charges") {
        Text(
            text = stringResource(R.string.charges),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 8.dp)
                .semantics { heading() },
        )
    }
    itemsIndexed(charges, key = { index, _ -> "${keyPrefix}charge-$index" }) { _, charge ->
        ChargeRow(charge)
    }
    item(key = "${keyPrefix}charges-sum") {
        ChargesSum(charges.sum)
    }
}

@Composable
private fun ChargeRow(charge: Charge) {
    val locale = appLocale()
    val stacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE
    // The reason, else the item, as the headline; the item below it when it isn't the headline
    val reason = charge.reason.takeIf { it.isNotBlank() }
    val item = charge.item.takeIf { it.isNotBlank() }
    val title = reason ?: item ?: stringResource(R.string.charge_without_reason)
    val headline = if (charge.isSettled) stringResource(R.string.charge_settled, title) else title
    val amount = charge.amount.format(locale)

    ListItem(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        headlineContent = { Text(headline) },
        supportingContent = {
            Column {
                if (reason != null && item != null) {
                    Text(item)
                }
                charge.date?.let { Text(formattedDueDate(it)) }
                if (stacked) {
                    Text(amount, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
        trailingContent = if (stacked) {
            null
        } else {
            { Text(amount, style = MaterialTheme.typography.bodyLarge) }
        },
    )
}

/** What is owed for all charges together, or iOS's congratulation when nothing is */
@Composable
private fun ChargesSum(sum: Euros?) {
    if (sum == null) {
        Text(
            text = stringResource(R.string.charges_all_settled),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
        )
        return
    }

    val stacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE
    val amount = sum.format(appLocale())
    ListItem(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        headlineContent = { Text(stringResource(R.string.charges_sum), fontWeight = FontWeight.Bold) },
        supportingContent = if (stacked) {
            { Text(amount, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }
        } else {
            null
        },
        trailingContent = if (stacked) {
            null
        } else {
            { Text(amount, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold) }
        },
    )
}

/** The app's language, which amounts are formatted in, as due dates are */
@Composable
private fun appLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()

@Preview(showBackground = true)
@Preview(showBackground = true, fontScale = 2f)
@Composable
private fun ChargesSectionPreview() {
    val today = LocalDate.of(2026, 11, 3)
    BtlbTheme(dynamicColor = false) {
        LazyColumn {
            chargesSection(
                listOf(
                    Charge("Säumnisgebühr", "Kinder- und Hausmärchen", today, Euros(150)),
                    Charge("Vormerkgebühr", "Clark, Polly / Tiger", today.minusDays(9), Euros.ZERO),
                    Charge("", "Effi Briest", null, Euros(80)),
                ),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettledChargesPreview() {
    BtlbTheme(dynamicColor = false) {
        LazyColumn {
            chargesSection(
                listOf(Charge("Vormerkgebühr", "Clark, Polly / Tiger", null, Euros.ZERO)),
            )
        }
    }
}
