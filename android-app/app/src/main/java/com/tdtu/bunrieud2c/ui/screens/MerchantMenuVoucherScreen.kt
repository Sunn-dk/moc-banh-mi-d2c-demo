package com.tdtu.bunrieud2c.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdtu.bunrieud2c.data.remote.*
import com.tdtu.bunrieud2c.domain.formatVnd
import com.tdtu.bunrieud2c.ui.theme.*

/**
 * Màn hình Thực đơn & Kho (Dark Slate KDS):
 * - Tách 2 chế độ: Món bánh & Nước | Nhân thêm & Tùy chọn
 * - Ô tìm kiếm + Filter nhanh "Đang tạm hết" để mở bán lại tức thì
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MerchantMenuVoucherScreen(
    categories: List<MenuCategoryDto>,
    modifierGroups: List<ModifierGroupDto>,
    onToggleItemStock: (itemId: String, available: Boolean) -> Unit,
    onToggleOptionStock: (optionId: String, available: Boolean) -> Unit,
    onCreateMenuItem: (categoryId: String, name: String, price: Int, groupIds: List<String>) -> Unit
) {
    var segment by remember { mutableIntStateOf(0) } // 0 = Món, 1 = Nhân thêm
    var search by remember { mutableStateOf("") }
    var outOfStockOnly by remember { mutableStateOf(false) }
    var showAddItemSheet by remember { mutableStateOf(false) }

    val q = search.trim().lowercase()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KdsBackground)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Kho Món & Nguyên Liệu", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KdsInk)
                FilledTonalButton(onClick = { showAddItemSheet = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm món", fontWeight = FontWeight.Bold)
                }
            }

            // Segmented Toggle: Món vs Nhân thêm
            Surface(color = KdsCard, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Món bánh & Nước", "Nhân thêm / Đá").forEachIndexed { idx, label ->
                        val sel = segment == idx
                        Surface(
                            color = if (sel) BrandPrimary else Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { segment = idx }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (sel) Color.White else KdsMuted)
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Tìm nhanh tên món / nhân...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = KdsMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = outOfStockOnly,
                    onClick = { outOfStockOnly = !outOfStockOnly },
                    label = { Text("Tạm hết", fontSize = 12.sp) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (segment == 0) {
                categories.forEach { cat ->
                    val itemsFiltered = cat.items.filter {
                        (q.isEmpty() || it.name.lowercase().contains(q)) && (!outOfStockOnly || !it.isAvailable)
                    }
                    if (itemsFiltered.isNotEmpty()) {
                        item(key = "cat_${cat.id}") {
                            Text(cat.name, fontWeight = FontWeight.Bold, color = BrandPrimaryDark, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        items(itemsFiltered, key = { it.id }) { item ->
                            Surface(
                                color = KdsCard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, if (item.isAvailable) KdsBorder else KdsCrimson.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(item.name, fontWeight = FontWeight.Bold, color = KdsInk, fontSize = 14.sp)
                                        Text(item.basePrice.formatVnd(), fontSize = 12.sp, color = KdsMuted)
                                    }
                                    Text(
                                        text = if (item.isAvailable) "Còn bán" else "Tạm hết",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.isAvailable) KdsEmerald else KdsCrimson
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = item.isAvailable,
                                        onCheckedChange = { onToggleItemStock(item.id, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                modifierGroups.forEach { group ->
                    val optsFiltered = group.options.filter {
                        (q.isEmpty() || it.name.lowercase().contains(q)) && (!outOfStockOnly || !it.isAvailable)
                    }
                    if (optsFiltered.isNotEmpty()) {
                        item(key = "grp_${group.id}") {
                            Text(group.name, fontWeight = FontWeight.Bold, color = BrandPrimaryDark, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        items(optsFiltered, key = { it.id }) { opt ->
                            Surface(
                                color = KdsCard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, KdsBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(opt.name, fontWeight = FontWeight.SemiBold, color = KdsInk, fontSize = 14.sp)
                                        Text("Phụ thu: ${opt.priceDelta.formatVnd()}", fontSize = 12.sp, color = KdsMuted)
                                    }
                                    Switch(
                                        checked = opt.isAvailable,
                                        onCheckedChange = { onToggleOptionStock(opt.id, it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddItemSheet && categories.isNotEmpty()) {
        var name by remember { mutableStateOf("") }
        var priceText by remember { mutableStateOf("35000") }
        var selectedCatId by remember { mutableStateOf(categories.first().id) }

        ModalBottomSheet(onDismissRequest = { showAddItemSheet = false }, containerColor = KdsCard) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Thêm món mới vào Thực đơn", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = KdsInk)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên món (VD: Bánh mì heo quay)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Giá gốc (VNĐ)") }, modifier = Modifier.fillMaxWidth())
                Text("Danh mục:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = KdsMuted)
                categories.forEach { c ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { selectedCatId = c.id },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedCatId == c.id, onClick = { selectedCatId = c.id })
                        Text(c.name, color = KdsInk, fontSize = 13.sp)
                    }
                }
                Button(
                    onClick = {
                        val price = priceText.toIntOrNull() ?: 35000
                        if (name.isNotBlank()) {
                            onCreateMenuItem(selectedCatId, name, price, modifierGroups.take(2).map { it.id })
                            showAddItemSheet = false
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Lưu món vào thực đơn", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
