package com.tdtu.bunrieud2c

import com.tdtu.bunrieud2c.data.remote.VoucherDto
import com.tdtu.bunrieud2c.domain.AppThemeMode
import com.tdtu.bunrieud2c.domain.AuthValidator
import com.tdtu.bunrieud2c.domain.CartConfigSignature
import com.tdtu.bunrieud2c.domain.GeoDeliveryEstimator
import com.tdtu.bunrieud2c.domain.OrderStatusUi
import com.tdtu.bunrieud2c.domain.TasteNoteFormatter
import com.tdtu.bunrieud2c.domain.calculateLocalVoucherDiscount
import com.tdtu.bunrieud2c.domain.formatVnd
import com.tdtu.bunrieud2c.domain.shortTicketCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** JUnit 4 unit tests cho các quy tắc nghiệp vụ cốt lõi phía Android Client (Mộc Bánh Mì D2C). */
class FnbDomainUtilsTest {

    @Test
    fun cartConfigSignature_splitsSameLoafWithDifferentNotes() {
        val noHerbs = CartConfigSignature.build("banh-mi-thit", listOf("size-L", "top-cha"), "không hành ngò")
        val extraSpicy = CartConfigSignature.build("banh-mi-thit", listOf("size-L", "top-cha"), "nhiều ớt")
        assertNotEquals(noHerbs, extraSpicy)
    }

    @Test
    fun cartConfigSignature_mergesSameConfigRegardlessOfOptionOrder() {
        val hashA = CartConfigSignature.build("banh-mi-ga", listOf("top-trung", "size-L"), "  Không   Hành  Ngò ")
        val hashB = CartConfigSignature.build("banh-mi-ga", listOf("size-L", "top-trung"), "không hành ngò")
        assertEquals(hashA, hashB)
    }

    @Test
    fun tasteNoteFormatter_togglesTagsWithoutDuplicates() {
        var tags = emptySet<String>()
        tags = TasteNoteFormatter.toggleTag(tags, "Không hành ngò")
        tags = TasteNoteFormatter.toggleTag(tags, "Không ớt")
        assertEquals(2, tags.size)

        // Nhấn lại tag đã chọn -> bỏ chọn thay vì nối chuỗi trùng lặp
        tags = TasteNoteFormatter.toggleTag(tags, "Không hành ngò")
        assertEquals(setOf("Không ớt"), tags)
        assertEquals("Không ớt, nướng giòn", TasteNoteFormatter.composeNote(tags, "nướng giòn"))
    }

    @Test
    fun voucherDiscountAndShortTicket_workAccurately() {
        val voucher = VoucherDto(
            id = "v1",
            code = "GIAM10",
            title = "Giảm 10%",
            discountType = "PERCENT",
            discountValue = 10,
            maxDiscountAmount = 30000,
            minOrderValue = 70000,
            maxTotalUsage = 100,
            validFrom = "2026-01-01T00:00:00Z",
            validTo = "2027-01-01T00:00:00Z"
        )
        val (belowDisc, belowErr) = calculateLocalVoucherDiscount(50000, voucher)
        assertEquals(0, belowDisc)
        assertNotNull(belowErr)

        val (okDisc, okErr) = calculateLocalVoucherDiscount(80000, voucher)
        assertEquals(8000, okDisc)
        assertNull(okErr)

        assertEquals("#4821", "BM-20261130-4821".shortTicketCode())
    }

    @Test
    fun authValidator_andOrderStatusUi_behaveAccurately() {
        assertNotNull(AuthValidator.validateLogin("", "123456"))
        assertNotNull(AuthValidator.validateLogin("0909000002", "123"))
        assertNull(AuthValidator.validateLogin("0909000002", "123456"))

        assertEquals("Hoàn thành", OrderStatusUi.fromCode("DELIVERED").label)
        assertEquals(4, OrderStatusUi.fromCode("DELIVERED").stepIndex)
        assertEquals("35.000đ", 35000.formatVnd().replace(",", "."))
    }

    @Test
    fun appThemeModeParsesAndFallsBackToAuto() {
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromCode("LIGHT"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromCode("dark"))
        assertEquals(AppThemeMode.AUTO, AppThemeMode.fromCode("AUTO"))
        assertEquals(AppThemeMode.AUTO, AppThemeMode.fromCode(null))
        assertEquals(AppThemeMode.AUTO, AppThemeMode.fromCode("INVALID"))
    }

    @Test
    fun geoDeliveryEstimatorCalculatesDistanceAndFeeAccurately() {
        val tdtuKm = GeoDeliveryEstimator.distanceKm(dropLat = 10.732668, dropLng = 106.699769)
        val (tdtuFee, tdtuEta) = GeoDeliveryEstimator.estimateFeeAndEta(tdtuKm)
        assertEquals(true, tdtuKm in 1.5..3.0)
        assertEquals(true, tdtuFee >= 15000)
        assertEquals(true, tdtuEta >= 12)

        val d1Km = GeoDeliveryEstimator.distanceKm(dropLat = 10.7725, dropLng = 106.6980)
        val (d1Fee, _) = GeoDeliveryEstimator.estimateFeeAndEta(d1Km)
        assertEquals(true, d1Km > tdtuKm)
        assertEquals(true, d1Fee > tdtuFee)
    }
}
