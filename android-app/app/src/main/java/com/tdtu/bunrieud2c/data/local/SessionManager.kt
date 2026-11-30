package com.tdtu.bunrieud2c.data.local

import android.content.Context
import android.os.Build
import com.squareup.moshi.Types
import com.tdtu.bunrieud2c.BuildConfig
import com.tdtu.bunrieud2c.data.remote.ApiClient
import com.tdtu.bunrieud2c.data.remote.SavedContactDto
import com.tdtu.bunrieud2c.data.remote.UserAddressDto
import com.tdtu.bunrieud2c.domain.AppThemeMode

/** Lưu phiên đăng nhập JWT, Role, Theme, Danh bạ SĐT/Đặt hộ & địa chỉ API Gateway. */
class SessionManager(context: Context) {
    private val prefs = context.getSharedPreferences("bunrieu_session", Context.MODE_PRIVATE)

    private val contactListAdapter by lazy {
        ApiClient.moshi.adapter<List<SavedContactDto>>(
            Types.newParameterizedType(List::class.java, SavedContactDto::class.java)
        )
    }

    private val addressListAdapter by lazy {
        ApiClient.moshi.adapter<List<UserAddressDto>>(
            Types.newParameterizedType(List::class.java, UserAddressDto::class.java)
        )
    }

    private fun defaultGuestAddresses(): List<UserAddressDto> = listOf(
        UserAddressDto(
            id = "guest-tdtu",
            label = "Đại học Tôn Đức Thắng",
            recipientName = "Nguyễn Minh Khang",
            recipientPhone = "0909000002",
            addressText = "19 Nguyễn Hữu Thọ, Phường Tân Phong, Quận 7, TP.HCM",
            lat = 10.732668,
            lng = 106.699769,
            deliveryNote = "Giao cổng chính TDTU",
            isDefault = true
        ),
        UserAddressDto(
            id = "guest-pmh",
            label = "Phú Mỹ Hưng Q.7",
            recipientName = "Nguyễn Minh Khang",
            recipientPhone = "0909000002",
            addressText = "105 Tôn Dật Tiên, Phường Tân Phú, Quận 7, TP.HCM",
            lat = 10.7295,
            lng = 106.7218,
            deliveryNote = "Sảnh tòa nhà CR4",
            isDefault = false
        )
    )

    private fun defaultSavedContacts(): List<SavedContactDto> = listOf(
        SavedContactDto(
            id = "contact-self",
            label = "SĐT chính của tôi",
            recipientName = "Nguyễn Minh Khang",
            phone = "0909000002",
            isOrderForOther = false,
            isDefault = true
        ),
        SavedContactDto(
            id = "contact-friend",
            label = "Đặt hộ Bạn thân",
            recipientName = "Trần Thảo Vy",
            phone = "0918668899",
            isOrderForOther = true,
            isDefault = false
        )
    )

    private fun isRunningOnEmulator(): Boolean {
        val fp = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val mfg = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        val device = Build.DEVICE.lowercase()
        val product = Build.PRODUCT.lowercase()
        return fp.startsWith("generic") ||
            fp.contains("vbox") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            model.contains("sdk_gphone") ||
            mfg.contains("genymotion") ||
            (brand.startsWith("generic") && device.startsWith("generic")) ||
            product.contains("sdk_gphone") ||
            product.contains("ranchu") ||
            product.contains("vbox")
    }

    val defaultGatewayUrl: String =
        if (isRunningOnEmulator()) BuildConfig.API_BASE_URL else "http://127.0.0.1:3000/"

    var accessToken: String?
        get() = prefs.getString("access_token", null)
        set(value) = prefs.edit().putString("access_token", value).apply()

    var userId: String?
        get() = prefs.getString("user_id", null)
        set(value) = prefs.edit().putString("user_id", value).apply()

    var userRole: String?
        get() = prefs.getString("user_role", null)
        set(value) = prefs.edit().putString("user_role", value).apply()

    var fullName: String?
        get() = prefs.getString("full_name", null)
        set(value) = prefs.edit().putString("full_name", value).apply()

    var storeId: String?
        get() = prefs.getString("store_id", null)
        set(value) = prefs.edit().putString("store_id", value).apply()

    var baseUrl: String
        get() {
            val saved = prefs.getString("base_url", null)
            return if (saved.isNullOrBlank() || (saved == "http://10.0.2.2:3000/" && !isRunningOnEmulator())) {
                defaultGatewayUrl
            } else {
                saved
            }
        }
        set(value) {
            val normalized = if (value.endsWith("/")) value else "$value/"
            prefs.edit().putString("base_url", normalized).apply()
        }

    var themeMode: AppThemeMode
        get() = AppThemeMode.fromCode(prefs.getString("theme_mode", AppThemeMode.AUTO.code))
        set(value) = prefs.edit().putString("theme_mode", value.code).apply()

    var guestAddresses: List<UserAddressDto>
        get() {
            val raw = prefs.getString("guest_addresses_json", null)
            val parsed = if (!raw.isNullOrBlank()) runCatching { addressListAdapter.fromJson(raw) }.getOrNull() else null
            return parsed ?: defaultGuestAddresses()
        }
        set(value) {
            prefs.edit().putString("guest_addresses_json", addressListAdapter.toJson(value)).apply()
        }

    var savedContacts: List<SavedContactDto>
        get() {
            val raw = prefs.getString("saved_contacts_json", null)
            val parsed = if (!raw.isNullOrBlank()) runCatching { contactListAdapter.fromJson(raw) }.getOrNull() else null
            return parsed ?: defaultSavedContacts()
        }
        set(value) {
            prefs.edit().putString("saved_contacts_json", contactListAdapter.toJson(value)).apply()
        }

    fun isLoggedIn(): Boolean = !accessToken.isNullOrBlank()

    fun saveSession(token: String, id: String, role: String, name: String, storeId: String?) {
        prefs.edit()
            .putString("access_token", token)
            .putString("user_id", id)
            .putString("user_role", role)
            .putString("full_name", name)
            .putString("store_id", storeId)
            .apply()
    }

    fun clear() {
        val savedCustomUrl = prefs.getString("base_url", null)
        val savedTheme = themeMode.code
        val savedGuestAddrs = prefs.getString("guest_addresses_json", null)
        val savedPhones = prefs.getString("saved_contacts_json", null)
        val editor = prefs.edit().clear().putString("theme_mode", savedTheme)
        if (!savedCustomUrl.isNullOrBlank()) {
            editor.putString("base_url", savedCustomUrl)
        }
        if (!savedGuestAddrs.isNullOrBlank()) {
            editor.putString("guest_addresses_json", savedGuestAddrs)
        }
        if (!savedPhones.isNullOrBlank()) {
            editor.putString("saved_contacts_json", savedPhones)
        }
        editor.apply()
    }
}
