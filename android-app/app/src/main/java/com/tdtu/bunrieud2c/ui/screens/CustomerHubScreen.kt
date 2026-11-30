package com.tdtu.bunrieud2c.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.bunrieud2c.data.remote.RecipientOverride
import com.tdtu.bunrieud2c.data.remote.SavedContactDto
import com.tdtu.bunrieud2c.data.remote.StoreDto
import com.tdtu.bunrieud2c.data.remote.UserAddressDto
import com.tdtu.bunrieud2c.data.remote.UserDto
import com.tdtu.bunrieud2c.domain.GeoDeliveryEstimator
import com.tdtu.bunrieud2c.domain.HcmcAreaPresets
import com.tdtu.bunrieud2c.domain.formatVnd
import com.tdtu.bunrieud2c.ui.theme.*

/**
 * Trang Chủ Khách Hàng (Vị trí & SĐT / Đặt hộ):
 * - Quản lý Sổ vị trí giao bánh: Thêm, Sửa, Xóa, Chọn giao ngay, Đặt làm mặc định
 * - Bật/tắt chế độ Đặt hộ người khác (nhập Tên, SĐT khác & ghi chú giao hàng)
 * - Danh bạ SĐT người thân / đồng nghiệp đã lưu để chọn 1 chạm khi đặt hộ
 */
@Composable
fun CustomerHubScreen(
    isLoggedIn: Boolean,
    user: UserDto?,
    store: StoreDto?,
    addresses: List<UserAddressDto>,
    activeAddress: UserAddressDto,
    savedContacts: List<SavedContactDto>,
    recipientOverride: RecipientOverride,
    effectiveRecipientName: String,
    effectiveRecipientPhone: String,
    onOpenLogin: () -> Unit,
    onSelectAddress: (String) -> Unit,
    onSaveAddress: (
        editingId: String?,
        label: String,
        recipientName: String,
        recipientPhone: String,
        addressText: String,
        lat: Double,
        lng: Double,
        deliveryNote: String,
        isDefault: Boolean
    ) -> Unit,
    onSetDefaultAddress: (String) -> Unit,
    onDeleteAddress: (String) -> Unit,
    onUpdateRecipientOverride: (RecipientOverride) -> Unit,
    onSaveContact: (
        editingId: String?,
        label: String,
        recipientName: String,
        phone: String,
        isOrderForOther: Boolean,
        isDefault: Boolean,
        applyToCurrentOrder: Boolean
    ) -> Unit,
    onSetDefaultContact: (String) -> Unit,
    onDeleteContact: (String) -> Unit
) {
    var editingAddress by remember { mutableStateOf<UserAddressDto?>(null) }
    var showAddAddress by remember { mutableStateOf(false) }

    var editingContact by remember { mutableStateOf<SavedContactDto?>(null) }
    var showAddContact by remember { mutableStateOf(false) }

    var overrideEnabled by remember(recipientOverride.enabled) { mutableStateOf(recipientOverride.enabled) }
    var overrideName by remember(recipientOverride.recipientName) { mutableStateOf(recipientOverride.recipientName) }
    var overridePhone by remember(recipientOverride.recipientPhone) { mutableStateOf(recipientOverride.recipientPhone) }
    var overrideNote by remember(recipientOverride.note) { mutableStateOf(recipientOverride.note) }

    val storeLat = store?.lat ?: 10.7392
    val storeLng = store?.lng ?: 106.7148
    val activeKm = GeoDeliveryEstimator.distanceKm(storeLat, storeLng, activeAddress.lat, activeAddress.lng)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Thẻ Hồ sơ Khách hàng & Ví Mộc
        item(key = "hub_profile") {
            Surface(
                color = BrandCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BrandBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Surface(color = BrandPrimarySoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(44.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = BrandPrimary)
                                }
                            }
                            Column {
                                Text(
                                    text = if (isLoggedIn) user?.fullName ?: "Khách hàng Mộc" else "Khách vãng lai (Chưa đăng nhập)",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = BrandInk
                                )
                                Text(
                                    text = if (isLoggedIn) "SĐT tài khoản: ${user?.phone.orEmpty()}"
                                    else "Vị trí & SĐT đặt hộ vẫn được lưu sẵn trên máy",
                                    fontSize = 12.sp,
                                    color = BrandMuted
                                )
                            }
                        }
                        if (isLoggedIn && user != null) {
                            Surface(color = BrandHerbSoft, shape = RoundedCornerShape(999.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = BrandHerb, modifier = Modifier.size(14.dp))
                                    Text(user.walletBalance.formatVnd(), color = BrandHerb, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        } else {
                            FilledTonalButton(onClick = onOpenLogin) {
                                Text("Đăng nhập", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    HorizontalDivider(color = BrandBorder)

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Giao mặc định tới: ${activeAddress.label} (~${activeKm} km)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = BrandInk
                            )
                            Text(
                                text = "Người nhận: $effectiveRecipientName • $effectiveRecipientPhone",
                                fontSize = 12.sp,
                                color = if (recipientOverride.enabled) BrandPrimaryDark else BrandInkSecondary,
                                fontWeight = if (recipientOverride.enabled) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // 2. Thẻ Đặt hộ người khác / Đổi SĐT nhận đơn
        item(key = "hub_order_for_other") {
            Surface(
                color = BrandCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (overrideEnabled) BrandPrimary else BrandBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Đặt hộ người khác / SĐT nhận khác", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = BrandInk)
                            Text("Tài xế sẽ liên hệ trực tiếp đúng tên & SĐT bạn chọn bên dưới", fontSize = 12.sp, color = BrandMuted)
                        }
                        Switch(
                            checked = overrideEnabled,
                            onCheckedChange = { checked ->
                                overrideEnabled = checked
                                if (!checked) {
                                    onUpdateRecipientOverride(RecipientOverride(enabled = false))
                                } else if (overrideName.isNotBlank() && overridePhone.trim().length >= 9) {
                                    onUpdateRecipientOverride(
                                        RecipientOverride(
                                            enabled = true,
                                            recipientName = overrideName.trim(),
                                            recipientPhone = overridePhone.trim(),
                                            note = overrideNote.trim()
                                        )
                                    )
                                }
                            }
                        )
                    }

                    if (savedContacts.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            savedContacts.take(3).forEach { c ->
                                val selectedChip = overrideEnabled && overridePhone == c.phone
                                FilterChip(
                                    selected = selectedChip,
                                    onClick = {
                                        overrideEnabled = true
                                        overrideName = c.recipientName
                                        overridePhone = c.phone
                                        overrideNote = if (c.isOrderForOther) "Đặt hộ cho ${c.recipientName}" else ""
                                        onUpdateRecipientOverride(
                                            RecipientOverride(
                                                enabled = true,
                                                label = c.label,
                                                recipientName = c.recipientName,
                                                recipientPhone = c.phone,
                                                note = overrideNote
                                            )
                                        )
                                    },
                                    label = { Text(c.recipientName, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }

                    if (overrideEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = overrideName,
                                onValueChange = { overrideName = it },
                                label = { Text("Tên người nhận hộ") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = overridePhone,
                                onValueChange = { overridePhone = it },
                                label = { Text("SĐT người nhận") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = overrideNote,
                            onValueChange = { overrideNote = it },
                            label = { Text("Ghi chú khi đặt hộ (tùy chọn)") },
                            placeholder = { Text("VD: Gọi người nhận xuống sảnh, đã thanh toán...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onUpdateRecipientOverride(
                                        RecipientOverride(
                                            enabled = true,
                                            recipientName = overrideName,
                                            recipientPhone = overridePhone,
                                            note = overrideNote
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Text("Áp dụng cho đơn", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    onSaveContact(null, "Đặt hộ ${overrideName.trim()}", overrideName, overridePhone, true, false, true)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(46.dp)
                            ) {
                                Text("Lưu vào danh bạ", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // 3. Sổ Vị Trí Giao Hàng
        item(key = "hub_addresses_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Vị trí giao hàng (${addresses.size})", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = BrandInk)
                    Text("Chạm Sửa để chỉnh vị trí hoặc chọn vị trí mặc định", fontSize = 12.sp, color = BrandMuted)
                }
                FilledTonalButton(onClick = { editingAddress = null; showAddAddress = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm vị trí", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        items(addresses, key = { "addr_${it.id}" }) { addr ->
            val isSelected = addr.id == activeAddress.id
            val km = GeoDeliveryEstimator.distanceKm(storeLat, storeLng, addr.lat, addr.lng)
            val (fee, _) = GeoDeliveryEstimator.estimateFeeAndEta(km)
            Surface(
                color = BrandCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) BrandPrimary else BrandBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Text(addr.label, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = BrandInk)
                            if (addr.isDefault) {
                                Surface(color = BrandHerbSoft, shape = RoundedCornerShape(6.dp)) {
                                    Text("Mặc định", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrandHerb, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                            if (isSelected) {
                                Surface(color = BrandPrimarySoft, shape = RoundedCornerShape(6.dp)) {
                                    Text("Đang chọn", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrandPrimaryDark, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                        Text("~${km} km • ${fee.formatVnd()}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BrandPrimary)
                    }

                    Text(addr.addressText, fontSize = 13.sp, color = BrandInkSecondary)
                    Text("${addr.recipientName} • ${addr.recipientPhone}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BrandInk)
                    if (addr.deliveryNote.isNotBlank()) {
                        Text("Ghi chú: ${addr.deliveryNote}", fontSize = 11.sp, color = BrandMuted)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSelectAddress(addr.id) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isSelected) "Đang giao" else "Giao tới đây", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (!addr.isDefault) {
                            OutlinedButton(
                                onClick = { onSetDefaultAddress(addr.id) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Mặc định", fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { editingAddress = addr; showAddAddress = true }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Chỉnh sửa vị trí", tint = BrandPrimary, modifier = Modifier.size(18.dp))
                        }
                        if (addresses.size > 1) {
                            IconButton(onClick = { onDeleteAddress(addr.id) }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Xóa vị trí", tint = StatusAlertRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // 4. Danh bạ SĐT & Người nhận đã lưu
        item(key = "hub_contacts_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Danh bạ SĐT đã lưu (${savedContacts.size})", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = BrandInk)
                    Text("Lưu thêm SĐT dự phòng hoặc người nhận khi đặt hộ", fontSize = 12.sp, color = BrandMuted)
                }
                FilledTonalButton(onClick = { editingContact = null; showAddContact = true }) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Lưu SĐT", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        items(savedContacts, key = { "contact_${it.id}" }) { contact ->
            val isApplied = recipientOverride.enabled && recipientOverride.recipientPhone == contact.phone
            Surface(
                color = BrandCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(if (isApplied) 1.5.dp else 1.dp, if (isApplied) BrandPrimary else BrandBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.ContactPhone, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(18.dp))
                            Text(contact.label, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = BrandInk)
                            if (contact.isOrderForOther) {
                                Surface(color = BrandPrimarySoft, shape = RoundedCornerShape(6.dp)) {
                                    Text("Đặt hộ", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrandPrimaryDark, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                            if (contact.isDefault) {
                                Surface(color = BrandHerbSoft, shape = RoundedCornerShape(6.dp)) {
                                    Text("Mặc định", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrandHerb, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }

                    Text("${contact.recipientName} • ${contact.phone}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BrandInkSecondary)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onUpdateRecipientOverride(
                                    RecipientOverride(
                                        enabled = true,
                                        label = contact.label,
                                        recipientName = contact.recipientName,
                                        recipientPhone = contact.phone,
                                        note = if (contact.isOrderForOther) "Đặt hộ cho ${contact.recipientName}" else ""
                                    )
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isApplied) "Đang dùng SĐT này" else "Dùng nhận đơn", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (!contact.isDefault) {
                            OutlinedButton(
                                onClick = { onSetDefaultContact(contact.id) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text("Mặc định", fontSize = 12.sp)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { editingContact = contact; showAddContact = true }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Sửa SĐT", tint = BrandPrimary, modifier = Modifier.size(18.dp))
                        }
                        if (savedContacts.size > 1) {
                            IconButton(onClick = { onDeleteContact(contact.id) }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Xóa SĐT", tint = StatusAlertRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddAddress) {
        AddressEditorSheet(
            initial = editingAddress,
            storeLat = storeLat,
            storeLng = storeLng,
            savedContacts = savedContacts,
            defaultRecipientName = user?.fullName ?: activeAddress.recipientName,
            defaultRecipientPhone = user?.phone ?: activeAddress.recipientPhone,
            onDismiss = { showAddAddress = false; editingAddress = null },
            onSave = { label, name, phone, addrText, lat, lng, note, isDef ->
                onSaveAddress(editingAddress?.id, label, name, phone, addrText, lat, lng, note, isDef)
                showAddAddress = false
                editingAddress = null
            }
        )
    }

    if (showAddContact) {
        SavedContactEditorSheet(
            initial = editingContact,
            onDismiss = { showAddContact = false; editingContact = null },
            onSave = { label, name, phone, isOther, isDef, applyNow ->
                onSaveContact(editingContact?.id, label, name, phone, isOther, isDef, applyNow)
                showAddContact = false
                editingContact = null
            }
        )
    }
}

/**
 * Sheet Chọn / Sửa nhanh Vị trí giao & Đặt hộ người khác (mở trực tiếp từ Trang Thực đơn hoặc Thanh toán).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLocationAndRecipientSheet(
    storeLat: Double,
    storeLng: Double,
    addresses: List<UserAddressDto>,
    activeAddressId: String,
    savedContacts: List<SavedContactDto>,
    recipientOverride: RecipientOverride,
    defaultRecipientName: String,
    defaultRecipientPhone: String,
    onDismiss: () -> Unit,
    onSelectAddress: (String) -> Unit,
    onSetDefaultAddress: (String) -> Unit,
    onSaveAddress: (
        editingId: String?,
        label: String,
        recipientName: String,
        recipientPhone: String,
        addressText: String,
        lat: Double,
        lng: Double,
        deliveryNote: String,
        isDefault: Boolean
    ) -> Unit,
    onUpdateRecipientOverride: (RecipientOverride) -> Unit,
    onSaveContact: (
        editingId: String?,
        label: String,
        recipientName: String,
        phone: String,
        isOrderForOther: Boolean,
        isDefault: Boolean,
        applyToCurrentOrder: Boolean
    ) -> Unit
) {
    var editingAddress by remember { mutableStateOf<UserAddressDto?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    var orderForOther by remember(recipientOverride.enabled) { mutableStateOf(recipientOverride.enabled) }
    var otherName by remember(recipientOverride.recipientName) { mutableStateOf(recipientOverride.recipientName) }
    var otherPhone by remember(recipientOverride.recipientPhone) { mutableStateOf(recipientOverride.recipientPhone) }
    var otherNote by remember(recipientOverride.note) { mutableStateOf(recipientOverride.note) }
    var alsoSaveContact by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrandCard,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vị trí giao & Đặt hộ", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = BrandInk)
                    TextButton(onClick = { editingAddress = null; showEditor = true }) {
                        Text("+ Thêm vị trí", fontWeight = FontWeight.Bold, color = BrandPrimary)
                    }
                }
            }

            items(addresses, key = { "qaddr_${it.id}" }) { addr ->
                val selected = addr.id == activeAddressId
                val km = GeoDeliveryEstimator.distanceKm(storeLat, storeLng, addr.lat, addr.lng)
                Surface(
                    color = if (selected) BrandPrimarySoft else BrandCanvas,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (selected) BrandPrimary else BrandBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectAddress(addr.id)
                            onDismiss()
                        }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                Text(addr.label, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = BrandInk)
                                if (addr.isDefault) {
                                    Surface(color = BrandHerbSoft, shape = RoundedCornerShape(5.dp)) {
                                        Text("Mặc định", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BrandHerb, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                }
                            }
                            Text("~${km} km", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BrandPrimary)
                        }
                        Text(addr.addressText, fontSize = 12.sp, color = BrandInkSecondary)
                        Text("${addr.recipientName} • ${addr.recipientPhone}", fontSize = 11.sp, color = BrandMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { editingAddress = addr; showEditor = true },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) { Text("Chỉnh sửa", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            if (!addr.isDefault) {
                                TextButton(
                                    onClick = { onSetDefaultAddress(addr.id) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp)
                                ) { Text("Đặt mặc định", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }

            item { HorizontalDivider(color = BrandBorder, modifier = Modifier.padding(vertical = 4.dp)) }

            item {
                Surface(
                    color = BrandCanvas,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (orderForOther) BrandPrimary else BrandBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Đặt hộ người khác / Đổi SĐT nhận", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = BrandInk)
                                Text("Nhập tên & SĐT khác cho người nhận thực tế", fontSize = 11.sp, color = BrandMuted)
                            }
                            Switch(
                                checked = orderForOther,
                                onCheckedChange = { checked ->
                                    orderForOther = checked
                                    if (!checked) onUpdateRecipientOverride(RecipientOverride(enabled = false))
                                }
                            )
                        }

                        if (savedContacts.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                savedContacts.take(3).forEach { c ->
                                    FilterChip(
                                        selected = orderForOther && otherPhone == c.phone,
                                        onClick = {
                                            orderForOther = true
                                            otherName = c.recipientName
                                            otherPhone = c.phone
                                            otherNote = if (c.isOrderForOther) "Đặt hộ cho ${c.recipientName}" else ""
                                        },
                                        label = { Text("${c.recipientName} • ${c.phone.takeLast(4)}", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }

                        if (orderForOther) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = otherName,
                                    onValueChange = { otherName = it },
                                    label = { Text("Tên người nhận") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = otherPhone,
                                    onValueChange = { otherPhone = it },
                                    label = { Text("SĐT khác") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = otherNote,
                                onValueChange = { otherNote = it },
                                label = { Text("Ghi chú đặt hộ") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { alsoSaveContact = !alsoSaveContact },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = alsoSaveContact, onCheckedChange = { alsoSaveContact = it })
                                Text("Lưu số điện thoại này vào danh bạ cho lần sau", fontSize = 12.sp, color = BrandInk)
                            }
                            Button(
                                onClick = {
                                    if (alsoSaveContact) {
                                        onSaveContact(null, "Đặt hộ ${otherName.trim()}", otherName, otherPhone, true, false, true)
                                    } else {
                                        onUpdateRecipientOverride(
                                            RecipientOverride(
                                                enabled = true,
                                                recipientName = otherName,
                                                recipientPhone = otherPhone,
                                                note = otherNote
                                            )
                                        )
                                    }
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Xác nhận người nhận & Đóng", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AddressEditorSheet(
            initial = editingAddress,
            storeLat = storeLat,
            storeLng = storeLng,
            savedContacts = savedContacts,
            defaultRecipientName = defaultRecipientName,
            defaultRecipientPhone = defaultRecipientPhone,
            onDismiss = { showEditor = false; editingAddress = null },
            onSave = { label, name, phone, addrText, lat, lng, note, isDef ->
                onSaveAddress(editingAddress?.id, label, name, phone, addrText, lat, lng, note, isDef)
                showEditor = false
                editingAddress = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddressEditorSheet(
    initial: UserAddressDto?,
    storeLat: Double,
    storeLng: Double,
    savedContacts: List<SavedContactDto>,
    defaultRecipientName: String,
    defaultRecipientPhone: String,
    onDismiss: () -> Unit,
    onSave: (
        label: String,
        recipientName: String,
        recipientPhone: String,
        addressText: String,
        lat: Double,
        lng: Double,
        deliveryNote: String,
        isDefault: Boolean
    ) -> Unit
) {
    var label by remember(initial?.id) { mutableStateOf(initial?.label ?: "Vị trí mới") }
    var addrText by remember(initial?.id) { mutableStateOf(initial?.addressText ?: "") }
    var name by remember(initial?.id) { mutableStateOf(initial?.recipientName ?: defaultRecipientName) }
    var phone by remember(initial?.id) { mutableStateOf(initial?.recipientPhone ?: defaultRecipientPhone) }
    var note by remember(initial?.id) { mutableStateOf(initial?.deliveryNote ?: "") }
    var lat by remember(initial?.id) { mutableDoubleStateOf(initial?.lat ?: 10.7365) }
    var lng by remember(initial?.id) { mutableDoubleStateOf(initial?.lng ?: 106.7042) }
    var isDefault by remember(initial?.id) { mutableStateOf(initial?.isDefault ?: true) }

    val estKm = GeoDeliveryEstimator.distanceKm(storeLat, storeLng, lat, lng)
    val (estFee, _) = GeoDeliveryEstimator.estimateFeeAndEta(estKm)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrandCard,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (initial == null) "Thêm vị trí giao bánh" else "Chỉnh sửa vị trí \"${initial.label}\"",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = BrandInk
            )

            Text("Chọn nhanh khu vực (tự cập nhật km & phí ship):", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BrandMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HcmcAreaPresets.forEach { preset ->
                    FilterChip(
                        selected = kotlin.math.abs(lat - preset.lat) < 0.001 && kotlin.math.abs(lng - preset.lng) < 0.001,
                        onClick = {
                            lat = preset.lat
                            lng = preset.lng
                            if (addrText.isBlank() || HcmcAreaPresets.any { it.sampleAddress == addrText }) {
                                addrText = preset.sampleAddress
                            }
                            if (label == "Vị trí mới") label = preset.label.substringAfter("•").trim()
                        },
                        label = { Text(preset.label, fontSize = 11.sp) }
                    )
                }
            }

            Surface(color = BrandPrimarySoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Khoảng cách dự kiến ~${estKm} km • Phí giao ${estFee.formatVnd()}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandPrimaryDark,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Tên vị trí (VD: Nhà riêng, Công ty, Nhà bạn)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = addrText, onValueChange = { addrText = it }, label = { Text("Địa chỉ giao bánh chi tiết") }, modifier = Modifier.fillMaxWidth())

            if (savedContacts.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    savedContacts.take(3).forEach { c ->
                        AssistChip(
                            onClick = { name = c.recipientName; phone = c.phone },
                            label = { Text("${c.recipientName} (${c.phone.takeLast(4)})", fontSize = 11.sp) }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Người nhận") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("SĐT nhận") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Ghi chú cho tài xế") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Row(
                modifier = Modifier.fillMaxWidth().clickable { isDefault = !isDefault },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = isDefault, onCheckedChange = { isDefault = it })
                Text("Đặt làm vị trí giao hàng mặc định", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BrandInk)
            }

            Button(
                onClick = { onSave(label, name, phone, addrText, lat, lng, note, isDefault) },
                enabled = addrText.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (initial == null) "Lưu vị trí mới" else "Cập nhật vị trí", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedContactEditorSheet(
    initial: SavedContactDto?,
    onDismiss: () -> Unit,
    onSave: (
        label: String,
        recipientName: String,
        phone: String,
        isOrderForOther: Boolean,
        isDefault: Boolean,
        applyNow: Boolean
    ) -> Unit
) {
    var label by remember(initial?.id) { mutableStateOf(initial?.label ?: "Đặt hộ người thân") }
    var name by remember(initial?.id) { mutableStateOf(initial?.recipientName ?: "") }
    var phone by remember(initial?.id) { mutableStateOf(initial?.phone ?: "") }
    var isOrderForOther by remember(initial?.id) { mutableStateOf(initial?.isOrderForOther ?: true) }
    var isDefault by remember(initial?.id) { mutableStateOf(initial?.isDefault ?: false) }
    var applyNow by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BrandCard,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (initial == null) "Lưu số điện thoại mới" else "Sửa liên hệ \"${initial.label}\"",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = BrandInk
            )
            OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Nhãn gợi nhớ (VD: Bạn cùng phòng, Mẹ, SĐT phụ)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Họ và tên người nhận") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Số điện thoại") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth().clickable { isOrderForOther = !isOrderForOther }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = isOrderForOther, onCheckedChange = { isOrderForOther = it })
                Text("Đánh dấu là người nhận khi Đặt hộ", fontSize = 13.sp, color = BrandInk)
            }
            Row(modifier = Modifier.fillMaxWidth().clickable { isDefault = !isDefault }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = isDefault, onCheckedChange = { isDefault = it })
                Text("Đặt làm SĐT mặc định", fontSize = 13.sp, color = BrandInk)
            }
            Row(modifier = Modifier.fillMaxWidth().clickable { applyNow = !applyNow }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = applyNow, onCheckedChange = { applyNow = it })
                Text("Áp dụng nhận đơn hàng hiện tại ngay", fontSize = 13.sp, color = BrandInk)
            }
            Button(
                onClick = { onSave(label, name, phone, isOrderForOther, isDefault, applyNow) },
                enabled = name.isNotBlank() && phone.trim().length >= 9,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Lưu số điện thoại", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
