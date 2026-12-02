package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.MoneyMath
import com.example.data.model.CostCenter
import com.example.data.model.PoEventRecord
import com.example.data.model.PoEventStatus
import com.example.data.model.PoEventType
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonIconBadge
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonOutline
import com.example.ui.theme.NeonSurface
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoAndEventsHubScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    var selectedTab by remember { mutableStateOf<PoEventType?>(null) } // null = All
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<PoEventRecord?>(null) }

    // Authorization gate dialog state
    var recordToAuthorize by remember { mutableStateOf<PoEventRecord?>(null) }
    var showAuthGateDialog by remember { mutableStateOf(false) }

    val records = bundle.poEvents
    val filteredRecords = remember(records, selectedTab) {
        if (selectedTab == null) records else records.filter { it.type == selectedTab }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FinanceDimens.ScreenHorizontalPadding, vertical = FinanceDimens.ScreenVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Card
        NeonGlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentColor = RoyalPurple,
            cornerRadius = FinanceDimens.CardCornerRadius
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeonIconBadge(
                            icon = Icons.Default.Assignment,
                            tint = RoyalPurple,
                            size = 36.dp,
                            iconSize = 18.dp,
                            cornerRadius = 10.dp
                        )
                        Column {
                            Text(
                                text = "أوامر الشراء والفعاليات والإعاشة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = NeonTextPrimary
                            )
                            Text(
                                text = "PO & Events Hub — الشركة الوطنية اللوجستية",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonTextSecondary
                            )
                        }
                    }
                    Button(
                        onClick = {
                            editingRecord = null
                            showEditorDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_new_po_event")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إضافة جديد", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Filter Chips Row
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                FilterTabChip(
                    title = "الكل (${records.size})",
                    selected = selectedTab == null,
                    onClick = { selectedTab = null }
                )
            }
            items(PoEventType.entries) { type ->
                val count = records.count { it.type == type }
                FilterTabChip(
                    title = "${type.arabicLabel} ($count)",
                    selected = selectedTab == type,
                    onClick = { selectedTab = type }
                )
            }
        }

        // Records List
        if (filteredRecords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Assignment,
                        contentDescription = null,
                        tint = NeonTextSecondary.copy(alpha = 0.4f),
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "لا توجد سجلات في هذا القسم حالياً",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeonTextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredRecords, key = { it.id }) { item ->
                    PoEventItemCard(
                        item = item,
                        onEdit = {
                            editingRecord = item
                            showEditorDialog = true
                        },
                        onDelete = { viewModel.deletePoEvent(item) },
                        onAuthorizeRequest = {
                            recordToAuthorize = item
                            showAuthGateDialog = true
                        }
                    )
                }
            }
        }
    }

    // Editor Dialog
    if (showEditorDialog) {
        PoEventEditorDialog(
            initialRecord = editingRecord,
            onDismiss = { showEditorDialog = false },
            onSave = { newRecord ->
                viewModel.savePoEvent(newRecord)
                showEditorDialog = false
                // Prompt for authorization gate immediately if it's a new draft
                if (!newRecord.authorizedByOwner) {
                    recordToAuthorize = newRecord
                    showAuthGateDialog = true
                }
            }
        )
    }

    // Mandatory Authorization Gate Dialog
    if (showAuthGateDialog && recordToAuthorize != null) {
        val target = recordToAuthorize!!
        AlertDialog(
            onDismissRequest = { showAuthGateDialog = false },
            title = {
                Text(
                    text = "إذن المدير المالي الإجباري",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = RoyalPurple
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "هل تأذن بإرسال هذا البند الآن إلى المدير المالي؟",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeonTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "البند: ${target.title}\nالقيمة: ${MoneyMath.formatMoney(target.totalAmount, target.currency)}\nمركز التكلفة: ${target.costCenter.arabicLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary
                    )
                    Text(
                        text = "ملاحظة: إذا اخترت (أوكي)، سيقوم المساعد الذكي فوراً بفلترة ومراجعة البيانات قبل اعتمادها. إذا اخترت (لا)، سيُحفظ كمسودة ولا يُرسل.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrightGold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAuthGateDialog = false
                        viewModel.authorizeAndFilterPoEvent(target)
                        recordToAuthorize = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen),
                    modifier = Modifier.testTag("btn_auth_ok")
                ) {
                    Text("أوكي — إرسال وفلترة الآن", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showAuthGateDialog = false
                        // Saved as draft
                        viewModel.savePoEvent(target.copy(authorizedByOwner = false, status = PoEventStatus.DRAFT))
                        recordToAuthorize = null
                    },
                    modifier = Modifier.testTag("btn_auth_no")
                ) {
                    Text("لا — حفظ كمسودة فقط", color = NeonTextPrimary)
                }
            },
            containerColor = NeonSurface,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun FilterTabChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) RoyalPurple.copy(alpha = 0.25f) else NeonSurface,
        border = BorderStroke(1.dp, if (selected) ElectricBlue else NeonOutline.copy(alpha = 0.5f)),
        modifier = Modifier.height(34.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) ElectricBlue else NeonTextSecondary
            )
        }
    }
}

@Composable
private fun PoEventItemCard(
    item: PoEventRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAuthorizeRequest: () -> Unit
) {
    val statusColor = when (item.status) {
        PoEventStatus.APPROVED -> ProfitGreen
        PoEventStatus.NEEDS_MODIFICATION -> BrightGold
        PoEventStatus.PENDING_AI_FILTER -> ElectricBlue
        PoEventStatus.REJECTED -> LossRed
        PoEventStatus.DRAFT -> NeonTextSecondary
    }

    val typeIcon = when (item.type) {
        PoEventType.PURCHASE_ORDER -> Icons.Default.LocalShipping
        PoEventType.QUOTATION -> Icons.Default.Assignment
        PoEventType.SUPPLY_CATERING_ORDER -> Icons.Default.LocalShipping
        PoEventType.OPERATIONAL_EVENT -> Icons.Default.Event
    }

    NeonGlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = statusColor,
        cornerRadius = FinanceDimens.CardCornerRadius
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NeonIconBadge(
                        icon = typeIcon,
                        tint = statusColor,
                        size = 28.dp,
                        iconSize = 14.dp,
                        cornerRadius = 8.dp
                    )
                    Column {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = NeonTextPrimary
                        )
                        Text(
                            text = "${item.type.arabicLabel} • ${item.entityName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonTextSecondary
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = MoneyMath.formatMoney(item.totalAmount, item.currency),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ElectricBlue
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = item.status.arabicLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Details
            Text(
                text = "مركز التكلفة: ${item.costCenter.arabicLabel} | التنفيذ: ${SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(item.executionDate))}",
                style = MaterialTheme.typography.bodySmall,
                color = NeonTextSecondary
            )
            if (item.itemsDescription.isNotBlank()) {
                Text(
                    text = "الأصناف: ${item.itemsDescription}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonTextPrimary,
                    maxLines = 2
                )
            }

            // AI Filter Summary & Alerts if present
            if (!item.aiFilterSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = RoyalPurple.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, RoyalPurple.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(12.dp))
                            Text(text = "نتائج فلترة المساعد الذكي:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ElectricBlue)
                        }
                        Text(text = item.aiFilterSummary!!, style = MaterialTheme.typography.bodySmall, color = NeonTextPrimary)
                        if (!item.aiAlerts.isNullOrBlank()) {
                            Text(text = "تنبيهات: ${item.aiAlerts}", style = MaterialTheme.typography.bodySmall, color = BrightGold)
                        }
                    }
                }
            }

            // Actions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!item.authorizedByOwner || item.status == PoEventStatus.DRAFT) {
                    Button(
                        onClick = onAuthorizeRequest,
                        colors = ButtonDefaults.buttonColors(containerColor = BrightGold),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("إذن وإرسال للمدير المالي", style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(
                        text = if (item.authorizationTimestamp != null) "مؤذن في: ${SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(item.authorizationTimestamp!!))}" else "تم الإذن",
                        style = MaterialTheme.typography.bodySmall,
                        color = ProfitGreen
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = ElectricBlue, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = LossRed, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PoEventEditorDialog(
    initialRecord: PoEventRecord?,
    onDismiss: () -> Unit,
    onSave: (PoEventRecord) -> Unit
) {
    var title by remember { mutableStateOf(initialRecord?.title ?: "") }
    var type by remember { mutableStateOf(initialRecord?.type ?: PoEventType.PURCHASE_ORDER) }
    var entityName by remember { mutableStateOf(initialRecord?.entityName ?: "") }
    var costCenter by remember { mutableStateOf(initialRecord?.costCenter ?: CostCenter.CATERING_AND_MEALS) }
    var currency by remember { mutableStateOf(initialRecord?.currency ?: "EGP") }
    var totalAmountStr by remember { mutableStateOf(initialRecord?.totalAmount?.toString() ?: "") }
    var itemsDescription by remember { mutableStateOf(initialRecord?.itemsDescription ?: "") }

    var typeExpanded by remember { mutableStateOf(false) }
    var costCenterExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialRecord == null) "إضافة بند جديد (PO & Events)" else "تعديل البند",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NeonTextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الطلب / الفعالية") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Type Dropdown
                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = !typeExpanded }
                ) {
                    OutlinedTextField(
                        value = type.arabicLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("نوع المستند") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = typeExpanded,
                        onDismissRequest = { typeExpanded = false }
                    ) {
                        PoEventType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.arabicLabel) },
                                onClick = {
                                    type = t
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = entityName,
                    onValueChange = { entityName = it },
                    label = { Text("اسم العميل / المورد / الجهة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Cost Center Dropdown
                ExposedDropdownMenuBox(
                    expanded = costCenterExpanded,
                    onExpandedChange = { costCenterExpanded = !costCenterExpanded }
                ) {
                    OutlinedTextField(
                        value = costCenter.arabicLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("مركز التكلفة المحاسبي") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = costCenterExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = costCenterExpanded,
                        onDismissRequest = { costCenterExpanded = false }
                    ) {
                        CostCenter.entries.forEach { cc ->
                            DropdownMenuItem(
                                text = { Text(cc.arabicLabel) },
                                onClick = {
                                    costCenter = cc
                                    costCenterExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = totalAmountStr,
                        onValueChange = { totalAmountStr = it },
                        label = { Text("المبلغ الإجمالي") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it },
                        label = { Text("العملة") },
                        singleLine = true,
                        modifier = Modifier.width(90.dp)
                    )
                }

                OutlinedTextField(
                    value = itemsDescription,
                    onValueChange = { itemsDescription = it },
                    label = { Text("الأصناف والكميات والوحدات بالتفصيل") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = totalAmountStr.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && amount > 0.0) {
                        val record = PoEventRecord(
                            id = initialRecord?.id ?: "",
                            type = type,
                            title = title,
                            entityName = entityName.ifBlank { "جهة عامة" },
                            costCenter = costCenter,
                            currency = currency.ifBlank { "EGP" },
                            totalAmount = amount,
                            itemsDescription = itemsDescription,
                            executionDate = initialRecord?.executionDate ?: System.currentTimeMillis(),
                            status = initialRecord?.status ?: PoEventStatus.DRAFT,
                            authorizedByOwner = initialRecord?.authorizedByOwner ?: false,
                            authorizationTimestamp = initialRecord?.authorizationTimestamp,
                            createdAt = initialRecord?.createdAt ?: System.currentTimeMillis()
                        )
                        onSave(record)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Text("حفظ المستند", color = Color.White)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("إلغاء", color = NeonTextPrimary)
            }
        },
        containerColor = NeonSurface,
        shape = RoundedCornerShape(16.dp)
    )
}
