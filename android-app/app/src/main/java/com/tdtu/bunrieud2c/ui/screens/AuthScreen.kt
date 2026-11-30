package com.tdtu.bunrieud2c.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.bunrieud2c.R
import com.tdtu.bunrieud2c.data.remote.UserDto
import com.tdtu.bunrieud2c.domain.AppThemeMode
import com.tdtu.bunrieud2c.domain.AuthValidator
import com.tdtu.bunrieud2c.domain.formatVnd
import com.tdtu.bunrieud2c.ui.theme.*

/**
 * Bottom Sheet Đăng nhập chỉ bật lên khi Khách cần đặt đơn / xem đơn cũ,
 * hoặc khi đổi vai trò Demo sang Khách hàng / Bếp KDS.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthBottomSheet(
    isLoading: Boolean,
    promptReason: String?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onLogin: (phone: String, password: String) -> Unit
) {
    var phone by rememberSaveable { mutableStateOf("0909000002") }
    var password by rememberSaveable { mutableStateOf("123456") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_moc_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(3.dp)
                    )
                }
                Column {
                    Text(stringResource(R.string.login_title), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = BrandInk)
                    Text(
                        text = promptReason ?: stringResource(R.string.login_subtitle),
                        fontSize = 12.sp,
                        color = BrandMuted
                    )
                }
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it; localError = null },
                label = { Text(stringResource(R.string.phone_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; localError = null },
                label = { Text(stringResource(R.string.password_label)) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val displayError = localError ?: errorMessage
            if (!displayError.isNullOrBlank()) {
                Surface(color = StatusAlertBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = displayError,
                        color = StatusAlertRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val err = AuthValidator.validateLogin(phone, password)
                    if (err != null) localError = err else onLogin(phone, password)
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.btn_login), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            HorizontalDivider(color = BrandBorder)

            Text(
                text = "Dùng thử nhanh (Chế độ Demo Đồ án):",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = BrandMuted
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { phone = "0909000002"; password = "123456"; onLogin("0909000002", "123456") },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Khách đặt bánh", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { phone = "0909000001"; password = "123456"; onLogin("0909000001", "123456") },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Quản lý & Bếp", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Sheet Tùy chọn nhanh ẩn gọn trong icon bánh răng trên thanh tiêu đề:
 * - Xem tài khoản / Số dư Ví Mộc
 * - Đổi nhanh vai trò Demo (Khách hàng / Bếp KDS)
 * - Mở cấu hình API Gateway URL (ẩn mặc định khỏi khách phổ thông)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAccessSettingsSheet(
    isLoggedIn: Boolean,
    user: UserDto?,
    apiBaseUrl: String,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onDismiss: () -> Unit,
    onLoginDemoCustomer: () -> Unit,
    onLoginDemoMerchant: () -> Unit,
    onOpenLoginForm: () -> Unit,
    onLogout: () -> Unit,
    onSaveServerUrl: (String) -> Unit
) {
    var serverInput by rememberSaveable(apiBaseUrl) { mutableStateOf(apiBaseUrl) }
    var showDevConfig by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Tài khoản & Thiết lập", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = BrandInk)

            Surface(
                color = BrandCanvas,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BrandBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (isLoggedIn) user?.fullName ?: "Thành viên Mộc" else "Chế độ Khách xem thực đơn",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = BrandInk
                        )
                        Text(
                            text = if (isLoggedIn) {
                                if (user?.role == "MERCHANT") "Vai trò: Quản lý Quán & Bếp KDS"
                                else "SĐT: ${user?.phone.orEmpty()}"
                            } else "Bạn có thể thêm món ngay, chỉ đăng nhập khi đặt bánh.",
                            fontSize = 12.sp,
                            color = BrandMuted
                        )
                    }
                    if (isLoggedIn && user?.role == "CUSTOMER") {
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
                    }
                }
            }

            if (!isLoggedIn) {
                Button(
                    onClick = { onDismiss(); onOpenLoginForm() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Đăng nhập / Đổi số điện thoại", fontWeight = FontWeight.Bold)
                }
            }

            // Chuyển đổi giao diện Sáng / Tối / Tự động trực tiếp trong Cài đặt
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Giao diện hiển thị", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandMuted)
                Surface(
                    color = BrandCanvas,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            Triple(AppThemeMode.LIGHT, Icons.Default.LightMode, "Sáng"),
                            Triple(AppThemeMode.DARK, Icons.Default.DarkMode, "Tối"),
                            Triple(AppThemeMode.AUTO, Icons.Default.BrightnessAuto, "Tự động")
                        ).forEach { (mode, icon, label) ->
                            val selected = themeMode == mode
                            Surface(
                                color = if (selected) BrandPrimary else Color.Transparent,
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectThemeMode(mode) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 9.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = null,
                                        tint = if (selected) Color.White else BrandMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) Color.White else BrandInk
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text("Chuyển nhanh vai trò Demo:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandMuted)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onLoginDemoCustomer(); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp), tint = BrandInk)
                    Spacer(Modifier.width(6.dp))
                    Text("Khách hàng", color = BrandInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { onLoginDemoMerchant(); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp), tint = BrandInk)
                    Spacer(Modifier.width(6.dp))
                    Text("Bếp & Chủ quán", color = BrandInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (isLoggedIn) {
                OutlinedButton(
                    onClick = { onLogout(); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusAlertRed.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = StatusAlertRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Đăng xuất (về Khách xem thực đơn)", color = StatusAlertRed, fontWeight = FontWeight.Bold)
                }
            }

            HorizontalDivider(color = BrandBorder)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDevConfig = !showDevConfig }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Dns, contentDescription = null, tint = BrandMuted, modifier = Modifier.size(18.dp))
                    Text("Cấu hình nâng cao (API Gateway URL)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BrandMuted)
                }
                Icon(
                    if (showDevConfig) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = BrandMuted
                )
            }

            AnimatedVisibility(visible = showDevConfig) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "USB (127.0.0.1)" to "http://127.0.0.1:3000/",
                            "Wi-Fi LAN" to "http://192.168.1.100:3000/",
                            "Emulator" to "http://10.0.2.2:3000/"
                        ).forEach { (label, presetUrl) ->
                            FilterChip(
                                selected = serverInput.trimEnd('/') == presetUrl.trimEnd('/'),
                                onClick = { serverInput = presetUrl },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = serverInput,
                            onValueChange = { serverInput = it },
                            label = { Text("API Gateway URL") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onSaveServerUrl(serverInput); onDismiss() },
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("Lưu")
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AuthHeaderPreview() {
    BunRieuD2CTheme {
        Surface(color = BrandCard, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_moc_logo),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(3.dp)
                    )
                }
                Column {
                    Text("Đăng nhập Mộc Bánh Mì", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = BrandInk)
                    Text("Lưu địa chỉ giao nhanh & hoàn tiền Ví tự động", fontSize = 12.sp, color = BrandMuted)
                }
            }
        }
    }
}
