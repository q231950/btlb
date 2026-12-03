package dev.neoneon.btlb.core.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * An amount of money in euros, kept in cents, so amounts compare and add up exactly. All libraries
 * BTLB supports are in Germany and charge in euros; iOS formats charges as `EUR` too.
 */
@JvmInline
value class Euros(val cents: Long) {

    operator fun plus(other: Euros): Euros = Euros(cents + other.cents)

    /** Whether the amount is more than nothing */
    val isPositive: Boolean get() = cents > 0

    /** The amount in euros, for example `1.50` */
    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(cents, 2)

    /**
     * The amount as people read it in the given locale, for example `1,50 €` in German and `€1.50`
     * in English, like iOS's `.currency(code: "EUR")`. German puts a no-break space before the euro
     * sign.
     */
    fun format(locale: Locale): String {
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = EUR
        format.minimumFractionDigits = 2
        format.maximumFractionDigits = 2
        return format.format(toBigDecimal())
    }

    companion object {

        val ZERO = Euros(0)

        private val EUR: Currency = Currency.getInstance("EUR")

        /**
         * The amount of an amount in euros as paper sends charges, for example `1.5`, rounded to
         * cents. Something that isn't a number is nothing.
         */
        fun of(amount: Double): Euros {
            if (!amount.isFinite()) return ZERO

            return Euros(
                BigDecimal.valueOf(amount).movePointRight(2).setScale(0, RoundingMode.HALF_UP)
                    .toLong(),
            )
        }

        /**
         * The amount of a text with an amount in euros, as libraries send their totals, the
         * counterpart of `String.euroValue()` in `String+CurrencyConversion.swift` on iOS:
         * `1.00 EUR` from PAIA, `1,50 €` and `-2,00 €` from Bücherhallen Hamburg, also `1.234,56 €`
         * and `1,234.56`.
         *
         * The euro sign, `EUR` and spaces are left out. With both `.` and `,` in the number, the
         * last one separates the cents; with only one of them, once, it separates the cents
         * (`1.00`, `1,50`); several times, it groups thousands (`1.234.567`). More than two
         * decimals are rounded to cents.
         *
         * @return the amount, `null` if the text has none or something else than an amount (iOS
         * reads such texts as 0)
         */
        fun parse(text: String): Euros? {
            var number = text
                .replace("EUR", "", ignoreCase = true)
                .replace("€", "")
                .filterNot { it.isWhitespace() }

            val isNegative = number.startsWith('-') || number.startsWith('−')
            if (isNegative || number.startsWith('+')) {
                number = number.substring(1)
            }
            if (number.isEmpty() || number.any { it !in '0'..'9' && it != '.' && it != ',' }) {
                return null
            }

            val decimalSeparator = decimalSeparatorIndex(number)
            val integerPart: String
            val fractionPart: String
            if (decimalSeparator == null) {
                integerPart = number.filter { it in '0'..'9' }
                fractionPart = ""
            } else {
                val integerWithGrouping = number.substring(0, decimalSeparator)
                // The separator of the cents comes once, after the thousands
                if (number[decimalSeparator] in integerWithGrouping) return null
                integerPart = integerWithGrouping.filter { it in '0'..'9' }
                fractionPart = number.substring(decimalSeparator + 1)
            }
            if (fractionPart.any { it !in '0'..'9' }) return null
            if (integerPart.isEmpty() && fractionPart.isEmpty()) return null

            val amount = BigDecimal("${integerPart.ifEmpty { "0" }}.${fractionPart.ifEmpty { "0" }}")
            val cents = amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
            return Euros(if (isNegative) -cents else cents)
        }

        /** The index of the separator of the cents, `null` if the number has none */
        private fun decimalSeparatorIndex(number: String): Int? {
            val lastDot = number.lastIndexOf('.')
            val lastComma = number.lastIndexOf(',')
            if (lastDot >= 0 && lastComma >= 0) return maxOf(lastDot, lastComma)

            val separator = if (lastDot >= 0) '.' else if (lastComma >= 0) ',' else return null
            return if (number.count { it == separator } == 1) number.indexOf(separator) else null
        }
    }
}
