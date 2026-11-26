package com.penny.app

import com.google.common.truth.Truth.assertThat
import com.penny.app.domain.model.DetectionSource
import com.penny.app.domain.parser.DeduplicationEngine
import com.penny.app.domain.parser.TransactionParser
import org.junit.Test

class DeduplicationEngineTest {

    private val parser = TransactionParser()
    private val dedup = DeduplicationEngine()

    @Test
    fun `same transaction received via both Notification and SMS does not double count`() {
        val baseTime = 1_732_640_000_000L
        val notif = parser.parse(
            title = "Google Pay",
            body = "Paid ₹459.50 to Swiggy using A/c XX4821. UPI Ref 632918273645",
            sourcePackage = "com.google.android.apps.nbu.paisa.user",
            timestampEpochMillis = baseTime,
            source = DetectionSource.NOTIFICATION
        )!!
        val sms = parser.parse(
            title = "HDFCBK",
            body = "Rs. 459.50 debited from A/c XX4821 at SWIGGY on 26-11-26. Ref No 632918273645",
            sourcePackage = "sms:HDFCBK",
            timestampEpochMillis = baseTime + 25_000L, // 25s later
            source = DetectionSource.SMS
        )!!

        // Exact fingerprint matches via UTR
        assertThat(dedup.computeFingerprint(notif)).isEqualTo(dedup.computeFingerprint(sms))
        assertThat(
            dedup.isLikelyDuplicate(
                incoming = sms,
                existingAmountPaise = notif.amountPaise,
                existingTypeName = notif.type.name,
                existingTimestampMillis = notif.timestampEpochMillis,
                existingMerchant = notif.merchant,
                existingAccountHint = notif.accountHint,
                existingReferenceId = notif.referenceId
            )
        ).isTrue()
    }

    @Test
    fun `two separate coffees 20 minutes apart are NOT marked as duplicates`() {
        val baseTime = 1_732_640_000_000L
        val first = parser.parse(
            title = "PhonePe",
            body = "Paid ₹120 to Third Wave Coffee from A/c XX4821",
            sourcePackage = "com.phonepe.app",
            timestampEpochMillis = baseTime,
            source = DetectionSource.NOTIFICATION
        )!!
        val second = parser.parse(
            title = "PhonePe",
            body = "Paid ₹120 to Third Wave Coffee from A/c XX4821",
            sourcePackage = "com.phonepe.app",
            timestampEpochMillis = baseTime + (20 * 60 * 1000L),
            source = DetectionSource.NOTIFICATION
        )!!

        assertThat(
            dedup.isLikelyDuplicate(
                incoming = second,
                existingAmountPaise = first.amountPaise,
                existingTypeName = first.type.name,
                existingTimestampMillis = first.timestampEpochMillis,
                existingMerchant = first.merchant,
                existingAccountHint = first.accountHint,
                existingReferenceId = first.referenceId
            )
        ).isFalse()
    }
}
