package com.sallapro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sallapro.app.data.model.PantryItemEntity
import com.sallapro.app.data.model.StockStatus
import com.sallapro.app.ui.ShoppingListSummary
import com.sallapro.app.ui.components.BarcodeScannerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryScreen(
    pantryItems: List<PantryItemEntity>,
    availableLists: List<ShoppingListSummary>,
    onAddPantryItem: (name: String, category: String?, qty: Double, unit: String, status: StockStatus, notes: String) -> Unit,
    onUpdateStatus: (PantryItemEntity, StockStatus) -> Unit,
    onDeleteItem: (String) -> Unit,
    onMoveToList: (PantryItemEntity, String) -> Unit
) {
    var selectedFilter by remember { mutableStateOf<StockStatus?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var moveTargetItem by remember { mutableStateOf<PantryItemEntity?>(null) }

    val filtered = if (selectedFilter == null) {
        pantryItems
    } else {
        pantryItems.filter { it.stockStatus == selectedFilter?.name }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("مخزون المنزل (المتوفر)", fontWeight = FontWeight.Bold)
                        Text(
                            "اعرف ما لديك في البيت لتتجنب تكرار الشراء",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showBarcodeScanner = true }) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "مسح باركود للمخزون")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("إضافة للمخزون") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("الكل (${pantryItems.size})") }
                    )
                }
                items(StockStatus.entries) { status ->
                    val count = pantryItems.count { it.stockStatus == status.name }
                    FilterChip(
                        selected = selectedFilter == status,
                        onClick = { selectedFilter = status },
                        label = { Text("${status.labelAr} ($count)") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📦", fontSize = 52.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("لا توجد أصناف في هذا القسم", style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        PantryItemCard(
                            item = item,
                            onStatusChange = { onUpdateStatus(item, it) },
                            onMoveClick = { moveTargetItem = item },
                            onDelete = { onDeleteItem(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            onDismiss = { showBarcodeScanner = false },
            onProductScanned = { result ->
                showBarcodeScanner = false
                if (result.name.isNotBlank()) {
                    onAddPantryItem(
                        result.name,
                        result.category,
                        1.0,
                        result.unit,
                        StockStatus.IN_STOCK,
                        result.notes
                    )
                } else {
                    showAddDialog = true
                }
            }
        )
    }

    if (showAddDialog) {
        AddPantryDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, status, notes ->
                onAddPantryItem(name, null, 1.0, "حبة", status, notes)
                showAddDialog = false
            }
        )
    }

    moveTargetItem?.let { item ->
        AlertDialog(
            onDismissRequest = { moveTargetItem = null },
            title = { Text("نقل (${item.name}) إلى قائمة التسوق", fontWeight = FontWeight.Bold) },
            text = {
                if (availableLists.isEmpty()) {
                    Text("لا توجد قوائم تسوق حالياً. أنشئ قائمة أولاً.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("اختر القائمة التي تريد إضافة المنتج إليها:")
                        availableLists.forEach { summary ->
                            OutlinedButton(
                                onClick = {
                                    onMoveToList(item, summary.list.id)
                                    moveTargetItem = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${summary.list.storeEmoji} ${summary.list.name} (${summary.list.storeName})")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTargetItem = null }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun PantryItemCard(
    item: PantryItemEntity,
    onStatusChange: (StockStatus) -> Unit,
    onMoveClick: () -> Unit,
    onDelete: () -> Unit
) {
    val status = runCatching { StockStatus.valueOf(item.stockStatus) }.getOrDefault(StockStatus.IN_STOCK)
    val statusColor = when (status) {
        StockStatus.IN_STOCK -> Color(0xFF15803D)
        StockStatus.LOW -> Color(0xFFD97706)
        StockStatus.OUT_OF_STOCK -> Color(0xFFDC2626)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.emoji, fontSize = 22.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${item.category} • ${status.labelAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                        fontWeight = FontWeight.Medium
                    )
                    if (item.notes.isNotBlank()) {
                        Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onMoveClick) {
                    Icon(
                        Icons.Default.AddShoppingCart,
                        contentDescription = "نقل لقائمة التسوق",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StockStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { onStatusChange(st) },
                        label = { Text(st.labelAr, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddPantryDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, status: StockStatus, notes: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(StockStatus.IN_STOCK) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة صنف للمخزون المنزلي", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الصنف") },
                    placeholder = { Text("مثال: أرز، زيت زيتون، قهوة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StockStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.labelAr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظة (الكمية المتبقية أو تاريخ الانتهاء)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, status, notes) }, enabled = name.isNotBlank()) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
