package com.penny.app.domain.parser

import com.penny.app.domain.model.ParsedTransactionCandidate
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Prevents double-counting when the same transaction arrives via both
 * a bank/UPI notification and an SMS (or duplicate notification re-posts).
 *
 * Strategy:
 * 1. Exact Reference/UTR ID match (if both carry a UTR/RRN) -> definite duplicate.
 * 2. Canonical SHA-256 fingerprint over (amountPaise + transactionType + 3-minute time bucket + normalized merchant/account).
 * 3. Fuzzy cross-channel window match: same amountPaise + same type within 3 minutes (180_000 ms),
 *    where either accountHint matches or merchant tokens overlap (or one merchant is generic).
 */
@Singleton
class DeduplicationEngine @Inject constructor() {

    companion object {
        const val DUPLICATE_WINDOW_MILLIS = 3 * 60 * 1000L // 3 minutes
    }

    fun computeFingerprint(candidate: ParsedTransactionCandidate): String {
        val bucket = candidate.timestampEpochMillis / DUPLICATE_WINDOW_MILLIS
        val normalizedMerchant = normalizeToken(candidate.merchant)
        val key = if (!candidate.referenceId.isNullOrBlank()) {
            "REF|${candidate.referenceId.uppercase()}|${candidate.amountPaise}|${candidate.type.name}"
        } else {
            "TXN|${candidate.amountPaise}|${candidate.type.name}|$bucket|${candidate.accountHint.orEmpty()}|$normalizedMerchant"
        }
        return sha256Hex(key)
    }

    fun isLikelyDuplicate(
        incoming: ParsedTransactionCandidate,
        existingAmountPaise: Long,
        existingTypeName: String,
        existingTimestampMillis: Long,
        existingMerchant: String,
        existingAccountHint: String?,
        existingReferenceId: String?
    ): Boolean {
        if (incoming.amountPaise != existingAmountPaise) return false
        if (incoming.type.name != existingTypeName) return false

        // 1. Exact UTR / Reference match
        if (!incoming.referenceId.isNullOrBlank() &&
            !existingReferenceId.isNullOrBlank() &&
            incoming.referenceId.equals(existingReferenceId, ignoreCase = true)
        ) {
            return true
        }

        // 2. Time window check
        if (abs(incoming.timestampEpochMillis - existingTimestampMillis) > DUPLICATE_WINDOW_MILLIS) {
            return false
        }

        // 3. Same last-4 account/card digits within window -> duplicate across SMS & Notification
        if (!incoming.accountHint.isNullOrBlank() &&
            !existingAccountHint.isNullOrBlank() &&
            incoming.accountHint == existingAccountHint
        ) {
            return true
        }

        // 4. Merchant token overlap or one side generic
        val incomingNorm = normalizeToken(incoming.merchant)
        val existingNorm = normalizeToken(existingMerchant)
        if (incomingNorm == "unknownmerchant" || existingNorm == "unknownmerchant") {
            return true
        }
        return incomingNorm.contains(existingNorm) || existingNorm.contains(incomingNorm)
    }

    private fun normalizeToken(value: String): String =
        value.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
