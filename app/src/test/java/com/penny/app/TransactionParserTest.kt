package com.penny.app

import com.google.common.truth.Truth.assertThat
import com.penny.app.domain.model.DetectionSource
import com.penny.app.domain.model.TransactionType
import com.penny.app.domain.parser.TransactionParser
import org.junit.Test

class TransactionParserTest {

    private val parser = TransactionParser()

    @Test
    fun `parses HDFC bank debit SMS accurately`() {
        val candidate = parser.parse(
            title = "HDFCBK",
            body = "Rs. 459.50 debited from A/c XX4821 at SWIGGY BANGALORE on 26-11-26. UPI Ref 632918273645.",
            sourcePackage = "sms:HDFCBK",
            timestampEpochMillis = 1_700_000_000_000L,
            source = DetectionSource.SMS
        )
        assertThat(candidate).isNotNull()
        assertThat(candidate!!.amountPaise).isEqualTo(45_950L)
        assertThat(candidate.type).isEqualTo(TransactionType.EXPENSE)
        assertThat(candidate.accountHint).isEqualTo("4821")
        assertThat(candidate.referenceId).isEqualTo("632918273645")
        assertThat(candidate.confidenceScore).isAtLeast(0.85f)
    }

    @Test
    fun `rejects OTP and promotional notifications`() {
        val otp = parser.parse(
            title = "HDFC Bank",
            body = "Your OTP for Rs. 2,500.00 transaction is 482910. Do not share.",
            sourcePackage = "com.snapwork.hdfc",
            timestampEpochMillis = 1_000L,
            source = DetectionSource.NOTIFICATION
        )
        assertThat(otp).isNull()
    }

    @Test
    fun `parses refund alert as REFUND`() {
        val refund = parser.parse(
            title = "Google Pay",
            body = "Refund of ₹349.00 received from Zomato to account XX1234",
            sourcePackage = "com.google.android.apps.nbu.paisa.user",
            timestampEpochMillis = 2_000L,
            source = DetectionSource.NOTIFICATION
        )
        assertThat(refund).isNotNull()
        assertThat(refund!!.type).isEqualTo(TransactionType.REFUND)
        assertThat(refund.amountPaise).isEqualTo(34_900L)
    }
}
