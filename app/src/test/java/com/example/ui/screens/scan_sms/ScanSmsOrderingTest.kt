package com.example.ui.screens.scan_sms

import com.example.data.local.entity.TransactionType
import com.example.util.DetectedTransfer
import com.example.util.ParsedSms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanSmsOrderingTest {

    private fun item(id: String, date: Long, isRegistered: Boolean): ScannedSmsItem {
        return ScannedSmsItem(
            id = id,
            parsedSms = ParsedSms(
                bankName = "مهر ایران",
                transactionType = TransactionType.EXPENSE,
                amount = 100_000L,
                date = date
            ),
            rawText = "test $id",
            smsHash = id,
            date = date,
            isRegistered = isRegistered
        )
    }

    @Test
    fun sortScannedItems_placesUnregisteredFirstAndPreservesNewestFirstWithinEachGroup() {
        val input = listOf(
            item("reg_newest", date = 5000L, isRegistered = true),
            item("unreg_older", date = 2000L, isRegistered = false),
            item("reg_middle", date = 4000L, isRegistered = true),
            item("unreg_newest", date = 3000L, isRegistered = false),
            item("reg_oldest", date = 1000L, isRegistered = true)
        )

        val sorted = ScanSmsViewModel.sortScannedItems(input)

        assertEquals(
            listOf("unreg_newest", "unreg_older", "reg_newest", "reg_middle", "reg_oldest"),
            sorted.map { it.id }
        )
        assertFalse(sorted[0].isRegistered)
        assertFalse(sorted[1].isRegistered)
        assertTrue(sorted[2].isRegistered)
        assertTrue(sorted[3].isRegistered)
        assertTrue(sorted[4].isRegistered)
    }

    @Test
    fun sortDetectedTransfers_placesUnregisteredTransfersFirst() {
        val tReg = DetectedTransfer(
            id = "t_reg",
            withdrawalItem = item("w1", 9000L, true),
            depositItem = item("d1", 9001L, true),
            sourceAccount = null,
            destAccount = null,
            transferAmount = 500_000L,
            feeAmount = 0L,
            isRegistered = true
        )
        val tUnregOld = DetectedTransfer(
            id = "t_unreg_old",
            withdrawalItem = item("w2", 3000L, false),
            depositItem = item("d2", 3001L, false),
            sourceAccount = null,
            destAccount = null,
            transferAmount = 500_000L,
            feeAmount = 0L,
            isRegistered = false
        )
        val tUnregNew = DetectedTransfer(
            id = "t_unreg_new",
            withdrawalItem = item("w3", 6000L, false),
            depositItem = item("d3", 6001L, false),
            sourceAccount = null,
            destAccount = null,
            transferAmount = 500_000L,
            feeAmount = 0L,
            isRegistered = false
        )

        val sorted = ScanSmsViewModel.sortDetectedTransfers(listOf(tReg, tUnregOld, tUnregNew))
        assertEquals(listOf("t_unreg_new", "t_unreg_old", "t_reg"), sorted.map { it.id })
    }

    @Test
    fun buildUnifiedFeed_placesTransfersInlineChronologicallyWithinUnregisteredAndRegisteredSections() {
        val smsUnregNewest = item("sms_unreg_new", date = 9000L, isRegistered = false)
        val trUnregW = item("tr_unreg_w", date = 7000L, isRegistered = false)
        val trUnregD = item("tr_unreg_d", date = 7100L, isRegistered = false)
        val smsUnregOldest = item("sms_unreg_old", date = 5000L, isRegistered = false)

        val smsRegNewest = item("sms_reg_new", date = 8500L, isRegistered = true)
        val trRegW = item("tr_reg_w", date = 6000L, isRegistered = true)
        val trRegD = item("tr_reg_d", date = 6100L, isRegistered = true)
        val smsRegOldest = item("sms_reg_old", date = 4000L, isRegistered = true)

        val unregTransfer = DetectedTransfer(
            id = "t_unreg",
            withdrawalItem = trUnregW,
            depositItem = trUnregD,
            sourceAccount = null,
            destAccount = null,
            transferAmount = 500_000L,
            isRegistered = false
        )
        val regTransfer = DetectedTransfer(
            id = "t_reg",
            withdrawalItem = trRegW,
            depositItem = trRegD,
            sourceAccount = null,
            destAccount = null,
            transferAmount = 300_000L,
            isRegistered = true
        )

        val feed = ScanSmsViewModel.buildUnifiedFeed(
            items = listOf(
                smsRegOldest, trRegW, trRegD, smsRegNewest,
                smsUnregOldest, trUnregW, trUnregD, smsUnregNewest
            ),
            transfers = listOf(regTransfer, unregTransfer)
        )

        // Unregistered section comes first (with unreg transfer inline between 9000 and 5000),
        // followed by Registered section (with reg transfer inline between 8500 and 4000).
        // Constituent SMS items of collapsed transfers are not duplicated.
        assertEquals(
            listOf(
                "sms_sms_unreg_new",
                "transfer_t_unreg",
                "sms_sms_unreg_old",
                "sms_sms_reg_new",
                "transfer_t_reg",
                "sms_sms_reg_old"
            ),
            feed.map { it.stableKey }
        )
    }

    @Test
    fun buildUnifiedFeed_splittingTransferRestoresIndividualSmsChronologically() {
        val w = item("w1", date = 7000L, isRegistered = false)
        val d = item("d1", date = 7200L, isRegistered = false)
        val tr = DetectedTransfer(
            id = "t_split",
            withdrawalItem = w,
            depositItem = d,
            sourceAccount = null,
            destAccount = null,
            transferAmount = 100_000L,
            isRegistered = false
        )

        val splitFeed = ScanSmsViewModel.buildUnifiedFeed(
            items = listOf(w, d),
            transfers = listOf(tr),
            dismissedTransferIds = setOf("t_split")
        )

        assertEquals(listOf("sms_d1", "sms_w1"), splitFeed.map { it.stableKey })
        assertTrue(splitFeed.all { it is ScanFeedEntry.SingleSms })
    }

    @Test
    fun filterFeed_filtersByStatusTypeAndPersianDigitSearch() {
        val expense = ScannedSmsItem(
            id = "exp1",
            parsedSms = ParsedSms(bankName = "بانک ملت", transactionType = TransactionType.EXPENSE, amount = 250_000L, date = 5000L),
            rawText = "برداشت 250,000 ریال بانک ملت",
            smsHash = "exp1",
            date = 5000L,
            isRegistered = false
        )
        val income = ScannedSmsItem(
            id = "inc1",
            parsedSms = ParsedSms(bankName = "بانک ملی", transactionType = TransactionType.INCOME, amount = 900_000L, date = 4000L),
            rawText = "واریز 900,000 ریال بانک ملی",
            smsHash = "inc1",
            date = 4000L,
            isRegistered = true
        )
        val trW = item("tw", date = 3000L, isRegistered = false)
        val trD = item("td", date = 3100L, isRegistered = false)
        val transfer = DetectedTransfer(
            id = "tr1",
            withdrawalItem = trW,
            depositItem = trD,
            sourceAccount = null,
            destAccount = null,
            transferAmount = 750_000L,
            isRegistered = false
        )

        val feed = ScanSmsViewModel.buildUnifiedFeed(listOf(expense, income, trW, trD), listOf(transfer))

        assertEquals(
            listOf("sms_exp1", "transfer_tr1"),
            ScanSmsViewModel.filterFeed(feed, registrationFilter = ScanRegistrationFilter.UNREGISTERED).map { it.stableKey }
        )
        assertEquals(
            listOf("sms_inc1"),
            ScanSmsViewModel.filterFeed(feed, registrationFilter = ScanRegistrationFilter.REGISTERED).map { it.stableKey }
        )
        assertEquals(
            listOf("transfer_tr1"),
            ScanSmsViewModel.filterFeed(feed, typeFilter = ScanTransactionTypeFilter.TRANSFER).map { it.stableKey }
        )
        assertEquals(
            listOf("sms_exp1"),
            ScanSmsViewModel.filterFeed(feed, typeFilter = ScanTransactionTypeFilter.EXPENSE).map { it.stableKey }
        )
        assertEquals(
            listOf("sms_exp1"),
            ScanSmsViewModel.filterFeed(feed, searchQuery = "۲۵۰۰۰۰").map { it.stableKey }
        )
    }
}
