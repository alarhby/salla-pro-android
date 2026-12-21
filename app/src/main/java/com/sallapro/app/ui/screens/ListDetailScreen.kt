package com.sallapro.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sallapro.app.data.barcode.ScannedProductResult
import com.sallapro.app.data.catalog.GroceryCatalog
import com.sallapro.app.data.model.ActivityLogEntity
import com.sallapro.app.data.model.ListInvitationEntity
import com.sallapro.app.data.model.ListMemberEntity
import com.sallapro.app.data.model.MemberRole
import com.sallapro.app.data.model.ShoppingItemEntity
import com.sallapro.app.data.model.ShoppingListEntity
import com.sallapro.app.ui.components.BarcodeScannerDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailScreen(
    list: ShoppingListEntity?,
    currentUserEmail: String,
    items: List<ShoppingItemEntity>,
    members: List<ListMemberEntity>,
    invitations: List<ListInvitationEntity>,
    activities: List<ActivityLogEntity>,
    onBack: () -> Unit,
    onAddItem: (name: String, category: String?, qty: Double, unit: String, price: Double, photoUri: String?, emoji: String?, notes: String) -> Unit,
    onToggleItem: (ShoppingItemEntity) -> Unit,
    onDeleteItem: (ShoppingItemEntity) -> Unit,
    onClearPurchased: () -> Unit,
    onDeleteList: () -> Unit,
    onInviteByEmail: (email: String, role: MemberRole) -> Unit,
    onUpdateMemberRole: (email: String, role: MemberRole) -> Unit,
    onRemoveMember: (email: String) -> Unit
) {
    if (list == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("جاري تحميل القائمة...")
        }
        return
    }

    var quickAddText by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var scannedProduct by remember { mutableStateOf<ScannedProductResult?>(null) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showActivityDialog by remember { mutableStateOf(false) }

    val currentMember = members.firstOrNull { it.userEmail.equals(currentUserEmail, ignoreCase = true) }
    val isOwner = currentMember?.role == MemberRole.OWNER.name
    val canEdit = currentMember?.role != MemberRole.SHOPPER.name

    val unpurchased = items.filter { !it.isPurchased }
    val purchased = items.filter { it.isPurchased }
    val groupedUnpurchased = unpurchased.groupBy { it.category }
    val totalEstimated = items.sumOf { it.estimatedPrice }
    val remainingCost = unpurchased.sumOf { it.estimatedPrice }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "${list.storeEmoji} ${list.name}",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${list.storeName} • ${members.size} أعضاء",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (canEdit) {
                        IconButton(onClick = { showBarcodeScanner = true }) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "مسح باركود")
                        }
                    }
                    IconButton(onClick = { showShareDialog = true }) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "مشاركة ودعوة")
                    }
                    IconButton(onClick = { showActivityDialog = true }) {
                        Icon(Icons.Default.History, contentDescription = "سجل النشاط")
                    }
                    if (purchased.isNotEmpty() && canEdit) {
                        IconButton(onClick = onClearPurchased) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "تفريغ المكتمل")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة منتج بصورة")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Summary Banner (Cost & Budget + Invite Code)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(list.colorHex).copy(alpha = 0.12f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "المتبقي: ${unpurchased.size} • تم شراؤها: ${purchased.size}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "الإجمالي: %.1f %s (المتبقي %.1f)",
                                totalEstimated,
                                list.currency,
                                remainingCost
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showShareDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("كود: ${list.inviteCode}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Quick Add Bar (auto-detects category & emoji!)
            if (canEdit) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickAddText,
                        onValueChange = { quickAddText = it },
                        placeholder = { Text("إضافة سريعة (مثال: حليب، طماطم)...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = {
                            if (quickAddText.isNotBlank()) {
                                onAddItem(quickAddText.trim(), null, 1.0, "حبة", 0.0, null, null, "")
                                quickAddText = ""
                            }
                        },
                        enabled = quickAddText.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(54.dp)
                    ) {
                        Text("إضافة")
                    }
                }
            }

            // Grouped Shopping List
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groupedUnpurchased.forEach { (category, catItems) ->
                    item(key = "cat_$category") {
                        Text(
                            text = "$category (${catItems.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(catItems, key = { it.id }) { item ->
                        ShoppingItemCard(
                            item = item,
                            currency = list.currency,
                            canDelete = canEdit,
                            onToggle = { onToggleItem(item) },
                            onDelete = { onDeleteItem(item) }
                        )
                    }
                }

                if (purchased.isNotEmpty()) {
                    item(key = "purchased_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تم شراؤها (${purchased.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (canEdit) {
                                TextButton(onClick = onClearPurchased) {
                                    Text("مسح المكتمل")
                                }
                            }
                        }
                    }
                    items(purchased, key = { it.id }) { item ->
                        ShoppingItemCard(
                            item = item,
                            currency = list.currency,
                            canDelete = canEdit,
                            onToggle = { onToggleItem(item) },
                            onDelete = { onDeleteItem(item) }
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
                scannedProduct = result
                showAddDialog = true
            }
        )
    }

    if (showAddDialog) {
        AddItemDetailDialog(
            prefill = scannedProduct,
            onDismiss = {
                showAddDialog = false
                scannedProduct = null
            },
            onConfirm = { name, cat, qty, unit, price, photo, emoji, notes ->
                onAddItem(name, cat, qty, unit, price, photo, emoji, notes)
                showAddDialog = false
                scannedProduct = null
            }
        )
    }

    if (showShareDialog) {
        ShareAndMembersDialog(
            list = list,
            members = members,
            invitations = invitations,
            isOwner = isOwner,
            currentUserEmail = currentUserEmail,
            onDismiss = { showShareDialog = false },
            onInviteByEmail = onInviteByEmail,
            onUpdateRole = onUpdateMemberRole,
            onRemoveMember = onRemoveMember,
            onDeleteList = {
                showShareDialog = false
                onDeleteList()
            }
        )
    }

    if (showActivityDialog) {
        ActivityLogDialog(
            activities = activities,
            onDismiss = { showActivityDialog = false }
        )
    }
}

@Composable
private fun ShoppingItemCard(
    item: ShoppingItemEntity,
    currency: String,
    canDelete: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isPurchased) 0.65f else 1f)
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (item.isPurchased) 0.dp else 1.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (item.isPurchased) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (item.isPurchased) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp)
            )

            Spacer(Modifier.width(10.dp))

            // Visual Product Photo or Emoji Thumbnail
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!item.photoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = item.photoUri,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(item.emoji, fontSize = 26.sp)
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.isPurchased) TextDecoration.LineThrough else TextDecoration.None
                )
                val qtyStr = if (item.quantity % 1.0 == 0.0) item.quantity.toInt().toString() else item.quantity.toString()
                val priceStr = if (item.estimatedPrice > 0) " • ${String.format(Locale.US, "%.1f", item.estimatedPrice)} $currency" else ""
                Text(
                    text = "$qtyStr ${item.unit}$priceStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.notes.isNotBlank()) {
                    Text(
                        text = "📝 ${item.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                val attribution = if (item.isPurchased && !item.purchasedByName.isNullOrBlank()) {
                    "اشتراه: ${item.purchasedByName}"
                } else {
                    "أضافه: ${item.addedByName}"
                }
                Text(
                    text = attribution,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "حذف",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddItemDetailDialog(
    prefill: ScannedProductResult? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, category: String?, qty: Double, unit: String, price: Double, photoUri: String?, emoji: String?, notes: String) -> Unit
) {
    var name by remember(prefill) { mutableStateOf(prefill?.name ?: "") }
    var selectedCategory by remember(prefill) {
        mutableStateOf(prefill?.category ?: GroceryCatalog.categories.first())
    }
    var autoDetectCategory by remember(prefill) { mutableStateOf(prefill == null) }
    var qtyText by remember { mutableStateOf("1") }
    var unit by remember(prefill) { mutableStateOf(prefill?.unit ?: "حبة") }
    var priceText by remember { mutableStateOf("") }
    var notes by remember(prefill) { mutableStateOf(prefill?.notes ?: "") }
    var photoUri by remember(prefill) { mutableStateOf(prefill?.photoUrl) }
    var selectedEmoji by remember(prefill) { mutableStateOf(prefill?.emoji) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة منتج بصورة وتفاصيل", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("اختيار سريع من الكتالوج:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GroceryCatalog.products.take(15)) { p ->
                        FilterChip(
                            selected = name == p.nameAr,
                            onClick = {
                                name = p.nameAr
                                selectedCategory = p.category
                                autoDetectCategory = false
                                unit = p.defaultUnit
                                priceText = p.suggestedPrice.toString()
                                selectedEmoji = p.emoji
                            },
                            label = { Text("${p.emoji} ${p.nameAr}") }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (autoDetectCategory) {
                            val (cat, em) = GroceryCatalog.detectCategoryAndEmoji(it)
                            selectedCategory = cat
                            selectedEmoji = em
                        }
                    },
                    label = { Text("اسم المنتج") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("القسم (يُحدد تلقائياً أو يدوياً):", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GroceryCatalog.categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                autoDetectCategory = false
                            },
                            label = { Text(cat) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("الكمية") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("السعر") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GroceryCatalog.units) { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { unit = u },
                            label = { Text(u) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظة (مثال: قليل الدسم، ماركة المراعي)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (photoUri == null) "اختيار صورة المنتج من الاستوديو" else "تم إرفاق صورة المنتج ✓")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        name,
                        selectedCategory,
                        qtyText.toDoubleOrNull() ?: 1.0,
                        unit,
                        priceText.toDoubleOrNull() ?: 0.0,
                        photoUri,
                        selectedEmoji,
                        notes
                    )
                },
                enabled = name.isNotBlank()
            ) {
                Text("حفظ المنتج")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun ShareAndMembersDialog(
    list: ShoppingListEntity,
    members: List<ListMemberEntity>,
    invitations: List<ListInvitationEntity>,
    isOwner: Boolean,
    currentUserEmail: String,
    onDismiss: () -> Unit,
    onInviteByEmail: (email: String, role: MemberRole) -> Unit,
    onUpdateRole: (email: String, role: MemberRole) -> Unit,
    onRemoveMember: (email: String) -> Unit,
    onDeleteList: () -> Unit
) {
    val context = LocalContext.current
    var inviteEmail by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(MemberRole.EDITOR) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مشاركة وإدارة أعضاء القائمة", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Share Invite Code Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("كود الدعوة المباشر", style = MaterialTheme.typography.labelSmall)
                            Text(
                                list.inviteCode,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "أدعوك لمشاركة قائمة المشتريات (${list.name} - ${list.storeName}) على تطبيق سلة العائلة!\nكود الدعوة: ${list.inviteCode}"
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "مشاركة دعوة القائمة"))
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("مشاركة")
                        }
                    }
                }

                // Invite by Email
                Text("دعوة شخص عبر البريد الإلكتروني:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = inviteEmail,
                    onValueChange = { inviteEmail = it },
                    label = { Text("البريد الإلكتروني للمدعو") },
                    placeholder = { Text("family@example.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedRole == MemberRole.EDITOR,
                        onClick = { selectedRole = MemberRole.EDITOR },
                        label = { Text("محرر (إضافة وتعديل)") }
                    )
                    FilterChip(
                        selected = selectedRole == MemberRole.SHOPPER,
                        onClick = { selectedRole = MemberRole.SHOPPER },
                        label = { Text("متسوق (شطب فقط)") }
                    )
                }
                Button(
                    onClick = {
                        onInviteByEmail(inviteEmail, selectedRole)
                        inviteEmail = ""
                    },
                    enabled = inviteEmail.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("إرسال دعوة عبر الإيميل")
                }

                HorizontalDivider()

                // Members List
                Text("الأعضاء الحاليون (${members.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                members.forEach { member ->
                    val roleEnum = runCatching { MemberRole.valueOf(member.role) }.getOrDefault(MemberRole.EDITOR)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.userName, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${member.userEmail} • ${roleEnum.labelAr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isOwner && !member.userEmail.equals(currentUserEmail, ignoreCase = true)) {
                            Row {
                                TextButton(
                                    onClick = {
                                        val nextRole = if (roleEnum == MemberRole.EDITOR) MemberRole.SHOPPER else MemberRole.EDITOR
                                        onUpdateRole(member.userEmail, nextRole)
                                    }
                                ) {
                                    Text("تبديل الدور")
                                }
                                IconButton(onClick = { onRemoveMember(member.userEmail) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "إزالة", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                val pending = invitations.filter { it.status == "PENDING" }
                if (pending.isNotEmpty()) {
                    HorizontalDivider()
                    Text("دعوات معلّقة (${pending.size}):", style = MaterialTheme.typography.labelMedium)
                    pending.forEach { inv ->
                        Text(
                            "• ${inv.inviteeEmail} (${runCatching { MemberRole.valueOf(inv.role).labelAr }.getOrDefault(inv.role)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isOwner) {
                    HorizontalDivider()
                    TextButton(
                        onClick = onDeleteList,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("حذف القائمة نهائياً", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@Composable
private fun ActivityLogDialog(
    activities: List<ActivityLogEntity>,
    onDismiss: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("HH:mm - dd/MM", Locale.US) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سجل نشاط القائمة", fontWeight = FontWeight.Bold) },
        text = {
            if (activities.isEmpty()) {
                Text("لا يوجد نشاط مسجل بعد.")
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activities.forEach { act ->
                        Column {
                            Text(
                                text = "${act.actorName} ${act.action} ${act.itemName}".trim(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = fmt.format(Date(act.createdAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}
