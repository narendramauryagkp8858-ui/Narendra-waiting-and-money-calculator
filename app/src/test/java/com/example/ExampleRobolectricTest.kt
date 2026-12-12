package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CalculationEntity
import com.example.data.local.ShopProfile
import com.example.domain.CalculationType
import com.example.localization.EnglishStrings
import com.example.receipt.ReceiptPdfHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name and full name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val fullName = context.getString(R.string.app_full_name)
        assertEquals("Narendra Weight & Money Calc", appName)
        assertEquals("Narendra Weight & Money Calculator", fullName)
        assertEquals("com.narendra.weightmoneycalculator", context.packageName)
    }

    @Test
    fun `generateJpgBytes creates valid non-empty JPEG receipt for combined bill with old balance`() {
        val shop = ShopProfile(
            shopName = "Narendra Kirana",
            ownerName = "Narendra",
            mobileNumber = "9876543210",
            address = "Main Market"
        )
        val bill = CalculationEntity(
            id = 42L,
            timestamp = 1700000000000L,
            calculationType = CalculationType.COMBINED_BILL.key,
            itemName = "Combined Bill (3 items)",
            ratePerKg = "2 Items + 1 Old Bal",
            weightDisplay = "2 KG",
            amountDisplay = "₹500",
            finalResult = "₹500",
            detailsSummary = "1. Sugar: 2 KG @ ₹50 / KG = ₹100\n2. Oil: 1 Piece @ ₹130 = ₹130\n3. Purana Hisab (Last week due) = ₹270"
        )
        val jpgBytes = ReceiptPdfHelper.generateJpgBytes(bill, shop, EnglishStrings)
        assertTrue(jpgBytes.size > 1000)
        assertEquals(0xFF.toByte(), jpgBytes[0])
        assertEquals(0xD8.toByte(), jpgBytes[1])
    }
}
