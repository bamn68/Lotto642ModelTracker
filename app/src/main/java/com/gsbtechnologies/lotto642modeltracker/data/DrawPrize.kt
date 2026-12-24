package com.gsbtechnologies.lotto642modeltracker.data

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

object DrawPrize {
    fun parseCentavos(raw: String): Long? = runCatching {
        val amount=raw.trim().replace(Regex("^(?:PHP|₱)\\s*",RegexOption.IGNORE_CASE),"")
        require(amount.length<=32 && amount.matches(Regex("(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.[0-9]{1,2})?")))
        BigDecimal(amount.replace(",","")).movePointRight(2).longValueExact().also { require(it>0) }
    }.getOrNull()
    fun parseWinners(raw: String): Int? = runCatching {
        val value=raw.trim()
        require(value.matches(Regex("(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)")))
        value.replace(",","").toInt().also { require(it>=0) }
    }.getOrNull()
    fun formatCentavos(value: Long): String = NumberFormat.getCurrencyInstance(Locale("en","PH")).format(BigDecimal.valueOf(value,2))
}
