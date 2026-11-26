package com.penny.app.domain.parser

import com.penny.app.domain.model.DetectionSource
import com.penny.app.domain.model.ParsedTransactionCandidate
import com.penny.app.domain.model.TransactionType
import com.penny.app.domain.util.MoneyUtils
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure Kotlin on-device parser for Indian bank & UPI notifications / SMS text.
 * Designed to run ephemerally in memory; raw message bodies are discarded after parsing.
 */
@Singleton
class TransactionParser @Inject constructor() {

    companion object {
        val SUPPORTED_PACKAGES = setOf(
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app",                        // PhonePe
            "net.one97.paytm",                        // Paytm
            "in.org.npci.upiapp",                     // BHIM
            "com.amazon.mShop.android.shopping",      // Amazon Pay
            "com.dreamplug.androidapp",               // CRED
            "com.snapwork.hdfc",                      // HDFC Bank
            "com.csam.icici.bank.imobile",            // ICICI iMobile
            "com.sbi.lotusintouch",                   // YONO SBI
            "com.axis.mobile",                        // Axis Mobile
            "com.msf.kbank.mobile",                   // Kotak
            "com.google.android.apps.messaging"       // Messages (optional notification fallback)
        )

        private val OTP_OR_PROMO_REGEX = Regex(
            """\b(otp|one time password|verification code|cvv|pin|offer|cashback up to|pre-approved|apply now|missed call)\b""",
            RegexOption.IGNORE_CASE
        )

        private val AMOUNT_REGEX = Regex(
            """(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
            RegexOption.IGNORE_CASE
        )

        private val DEBIT_KEYWORDS = listOf(
            "debited", "spent", "paid", "sent", "withdrawn", "purchase", "txn of", "deducted", "charged"
        )
        private val CREDIT_KEYWORDS = listOf(
            "credited", "received", "deposited", "salary"
        )
        private val REFUND_KEYWORDS = listOf(
            "refund", "reversed", "reversal", "cashback credited"
        )
        private val CC_REPAYMENT_KEYWORDS = listOf(
            "credit card bill", "card payment received", "cc payment", "cred payment"
        )
        private val ATM_KEYWORDS = listOf(
            "atm", "cash withdrawal", "withdrawn at"
        )

        private val MERCHANT_REGEXES = listOf(
            Regex("""(?:at|to|towards|for|on|via)\s+([A-Za-z0-9&._\- ]{2,32}?)(?:\s+(?:on|via|using|ref|upi|avl|bal|from|dated|\.)|$)""", RegexOption.IGNORE_CASE),
            Regex("""(?:paid|sent)\s+([A-Za-z0-9&._\- ]{2,32}?)\s+(?:₹|rs|inr)""", RegexOption.IGNORE_CASE)
        )

        private val ACCOUNT_HINT_REGEX = Regex(
            """(?:a/c|acct|account|card|xx|ending)\s*(?:no\.?\s*)?(?:xx+|\*+)?([0-9]{3,4})""",
            RegexOption.IGNORE_CASE
        )

        private val REF_ID_REGEX = Regex(
            """(?:utr|ref(?:\s*no)?|rrn|upi\s*ref)[:\s#-]*([A-Za-z0-9]{6,22})""",
            RegexOption.IGNORE_CASE
        )
    }

    fun parse(
        title: String,
        body: String,
        sourcePackage: String,
        timestampEpochMillis: Long,
        source: DetectionSource
    ): ParsedTransactionCandidate? {
        val combined = "$title $body".trim()
        if (combined.isBlank()) return null

        // Never parse OTPs, PIN prompts, or promotional spam
        if (OTP_OR_PROMO_REGEX.containsMatchIn(combined)) return null

        val amountMatch = AMOUNT_REGEX.find(combined) ?: return null
        val amountPaise = MoneyUtils.parseRupeesToPaise(amountMatch.groupValues[1]) ?: return null
        if (amountPaise <= 0L) return null

        val lower = combined.lowercase()
        val hasDebit = DEBIT_KEYWORDS.any { lower.contains(it) }
        val hasCredit = CREDIT_KEYWORDS.any { lower.contains(it) }
        val hasRefund = REFUND_KEYWORDS.any { lower.contains(it) }
        val hasCcRepayment = CC_REPAYMENT_KEYWORDS.any { lower.contains(it) }
        val hasAtm = ATM_KEYWORDS.any { lower.contains(it) }

        if (!hasDebit && !hasCredit && !hasRefund && !hasCcRepayment) return null

        val type = when {
            hasRefund -> TransactionType.REFUND
            hasCcRepayment -> TransactionType.CREDIT_CARD_REPAYMENT
            hasAtm && hasDebit -> TransactionType.CASH_WITHDRAWAL
            hasDebit -> TransactionType.EXPENSE
            else -> TransactionType.INCOME
        }

        val merchant = extractMerchant(title, body)
        val accountHint = ACCOUNT_HINT_REGEX.find(combined)?.groupValues?.getOrNull(1)
        val referenceId = REF_ID_REGEX.find(combined)?.groupValues?.getOrNull(1)?.uppercase()

        var confidence = 0.50f
        if (sourcePackage in SUPPORTED_PACKAGES || source == DetectionSource.SMS) confidence += 0.15f
        if (merchant != "Unknown Merchant") confidence += 0.15f
        if (accountHint != null) confidence += 0.10f
        if (referenceId != null) confidence += 0.10f

        return ParsedTransactionCandidate(
            amountPaise = amountPaise,
            type = type,
            merchant = merchant,
            accountHint = accountHint,
            timestampEpochMillis = timestampEpochMillis,
            sourcePackage = sourcePackage,
            source = source,
            confidenceScore = confidence.coerceIn(0.0f, 1.0f),
            referenceId = referenceId
        )
    }

    private fun extractMerchant(title: String, body: String): String {
        for (regex in MERCHANT_REGEXES) {
            val match = regex.find(body) ?: regex.find(title)
            val raw = match?.groupValues?.getOrNull(1)?.trim()
            if (!raw.isNullOrBlank() && raw.length >= 2) {
                val cleaned = raw.replace(Regex("""\s+"""), " ").trim('.', '-', ' ')
                if (cleaned.length >= 2 && !cleaned.all { it.isDigit() }) {
                    return cleaned.take(36)
                }
            }
        }
        val cleanTitle = title.trim()
        if (cleanTitle.length in 2..32 && !cleanTitle.contains("bank", ignoreCase = true)) {
            return cleanTitle
        }
        return "Unknown Merchant"
    }
}
