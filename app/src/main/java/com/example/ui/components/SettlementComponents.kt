package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ReportAnalyzerEngine
import com.example.core.MoneyMath
import com.example.data.model.ContactRecord
import com.example.data.model.FinancialScope
import com.example.data.model.SettlementLineItem
import com.example.data.model.SettlementStatementRecord
import com.example.domain.BackupExportService
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonSurfaceVariant
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceViewModel
import java.util.UUID
import kotlin.math.abs

@Composable
fun SettlementStatementSummaryCard(
    statement: SettlementStatementRecord,
    onEdit: () -> Unit,
    onPrint: () -> Unit,
    onExportPdf: () -> Unit,
    onDelete: () -> Unit
) {
    val netPositive = statement.netBalanceMinor >= 0L
    val accent = if (netPositive) ProfitGreen else LossRed

    NeonGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settlement_card_${statement.id}"),
        accentColor = accent,
        cornerRadius = FinanceDimens.CardCornerRadius
    ) {
        Column(
            modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = statement.partyName.ifBlank { "جهة تسوية" },
                        style = MaterialTheme.typography.titleSmall,
                        color = NeonTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${statement.title} • ${FinancialScope.safeValueOf(statement.scope).arabicLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف كشف التسوية",
                        tint = LossRed,
                        modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = ProfitGreen.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        Text("لنا (${statement.credits.size})", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary)
                        Text(
                            MoneyMath.formatMoney(statement.totalCreditsMinor, statement.currency),
                            style = MaterialTheme.typography.labelMedium,
                            color = ProfitGreen,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = LossRed.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        Text("علينا (${statement.debits.size})", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary)
                        Text(
                            MoneyMath.formatMoney(statement.totalDebitsMinor, statement.currency),
                            style = MaterialTheme.typography.labelMedium,
                            color = LossRed,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = BrightGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        Text(
                            text = if (netPositive) "صافي لنا" else "صافي علينا",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonTextSecondary
                        )
                        Text(
                            MoneyMath.formatMoney(abs(statement.netBalanceMinor), statement.currency),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (netPositive) ProfitGreen else LossRed,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(9.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("تفصيل وتعديل", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onPrint,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(9.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("طباعة", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportPdf,
                    modifier = Modifier.height(38.dp),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", tint = ElectricBlue, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
fun SettlementEditorAndPrintDialog(
    initialStatement: SettlementStatementRecord? = null,
    existingContacts: List<ContactRecord> = emptyList(),
    viewModel: FinanceViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var partyName by remember(initialStatement?.id) {
        mutableStateOf(initialStatement?.partyName.orEmpty())
    }
    var title by remember(initialStatement?.id) {
        mutableStateOf(initialStatement?.title ?: "كشف حساب وتسوية (لنا وعلينا)")
    }
    var scope by remember(initialStatement?.id) {
        mutableStateOf(
            initialStatement?.scope?.let { FinancialScope.safeValueOf(it) } ?: FinancialScope.COMPANY
        )
    }
    var pastedText by remember { mutableStateOf("") }
    var showPasteArea by remember(initialStatement?.id) {
        mutableStateOf(initialStatement == null)
    }
    var syncNetDebt by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val credits = remember(initialStatement?.id) {
        mutableStateListOf<SettlementLineItem>().apply {
            addAll(initialStatement?.credits.orEmpty())
        }
    }
    val debits = remember(initialStatement?.id) {
        mutableStateListOf<SettlementLineItem>().apply {
            addAll(initialStatement?.debits.orEmpty())
        }
    }

    // Mini line-item editor state: Pair(isCredit, existingIndexOrNull)
    var editingLineTarget by remember { mutableStateOf<Pair<Boolean, Int?>?>(null) }

    fun buildCurrentStatement(): SettlementStatementRecord {
        val totalC = credits.sumOf { it.amountMinor }
        val totalD = debits.sumOf { it.amountMinor }
        val cleanParty = partyName.trim().ifBlank { "عميل / جهة تسوية" }
        val cleanTitle = title.trim().ifBlank { "كشف حساب وتسوية — $cleanParty" }
        return (initialStatement ?: SettlementStatementRecord()).copy(
            title = cleanTitle,
            partyName = cleanParty,
            scope = scope.name,
            currency = initialStatement?.currency ?: "EGP",
            credits = credits.toList(),
            debits = debits.toList(),
            totalCreditsMinor = totalC,
            totalDebitsMinor = totalD,
            netBalanceMinor = totalC - totalD
        )
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val draft = buildCurrentStatement()
            viewModel.exportSettlementPdfToUri(context, uri, draft)
        }
    }

    val totalCreditsMinor = credits.sumOf { it.amountMinor }
    val totalDebitsMinor = debits.sumOf { it.amountMinor }
    val netBalanceMinor = totalCreditsMinor - totalDebitsMinor

    ClearImeOnDispose()
    val safeDismiss = rememberSafeImeAction(onDismiss)

    AlertDialog(
        onDismissRequest = safeDismiss,
        title = {
            Text(
                text = if (initialStatement?.id.isNullOrBlank()) "تسجيل تسوية مفصلة (لنا وعلينا)" else "تعديل وطباعة كشف التسوية",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (existingContacts.isNotEmpty()) {
                    DropdownSelectorField(
                        label = "اختيار جهة مسجلة (اختياري)",
                        selectedText = existingContacts.firstOrNull { it.name == partyName }?.name ?: "إدخال اسم جهة جديدة",
                        options = listOf("" to "إدخال اسم جهة جديدة") + existingContacts.map { it.name to it.name },
                        onSelected = { chosen ->
                            if (chosen.isNotBlank()) partyName = chosen
                        }
                    )
                }

                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it },
                    label = { Text("اسم الجهة / العميل / المورد *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settlement_party_input")
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الكشف المطبوع") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settlement_title_input")
                )

                DropdownSelectorField(
                    label = "النطاق المحاسبي",
                    selectedText = scope.arabicLabel,
                    options = FinancialScope.entries.map { it to it.arabicLabel },
                    onSelected = { scope = it }
                )

                // Smart Paste Auto-Fill Section
                Surface(
                    color = ElectricBlue.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "لصق كشف أو تقرير وتفريغه تلقائياً",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricBlue,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { showPasteArea = !showPasteArea }) {
                                Text(if (showPasteArea) "إخفاء" else "فتح اللصق")
                            }
                        }

                        if (showPasteArea) {
                            OutlinedTextField(
                                value = pastedText,
                                onValueChange = { pastedText = it },
                                placeholder = { Text("الصق هنا كشف العمولات والمسحوبات أو أي تقرير نصي...", style = MaterialTheme.typography.bodySmall) },
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth().testTag("settlement_paste_input")
                            )
                            Button(
                                onClick = {
                                    if (pastedText.isBlank()) {
                                        errorMsg = "الصق نص التقرير أولاً ثم اضغط تحليل."
                                    } else {
                                        val parsed = ReportAnalyzerEngine.parseSettlementFromText(
                                            rawText = pastedText,
                                            partyName = partyName.ifBlank { "كشف العمولات والتسوية" },
                                            title = title,
                                            scope = scope
                                        )
                                        if (parsed.credits.isEmpty() && parsed.debits.isEmpty()) {
                                            errorMsg = "لم يتم استخراج بنود بمبالغ واضحة من النص الملصق."
                                        } else {
                                            credits.clear()
                                            credits.addAll(parsed.credits)
                                            debits.clear()
                                            debits.addAll(parsed.debits)
                                            if (partyName.isBlank()) partyName = parsed.partyName
                                            errorMsg = null
                                            showPasteArea = false
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color(0xFF041422)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().height(38.dp).testTag("settlement_auto_parse_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تحليل وتعبئة الجداول تلقائياً", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Section 1: Credits (اللي لينا)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "أولاً: اللي لينا (${credits.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = ProfitGreen,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = { editingLineTarget = true to null },
                        modifier = Modifier.testTag("settlement_add_credit_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ProfitGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("إضافة بند لينا", color = ProfitGreen)
                    }
                }

                credits.forEachIndexed { idx, item ->
                    SettlementItemRow(
                        index = idx + 1,
                        item = item,
                        accent = ProfitGreen,
                        onEdit = { editingLineTarget = true to idx },
                        onDelete = { credits.removeAt(idx) }
                    )
                }

                HorizontalDivider()

                // Section 2: Debits (اللي علينا / المخصوم)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ثانياً: اللي علينا / المخصوم (${debits.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = LossRed,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = { editingLineTarget = false to null },
                        modifier = Modifier.testTag("settlement_add_debit_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = LossRed, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("إضافة بند علينا", color = LossRed)
                    }
                }

                debits.forEachIndexed { idx, item ->
                    SettlementItemRow(
                        index = idx + 1,
                        item = item,
                        accent = LossRed,
                        onEdit = { editingLineTarget = false to idx },
                        onDelete = { debits.removeAt(idx) }
                    )
                }

                HorizontalDivider()

                // Section 3: Final Summary
                Surface(
                    color = NeonSurfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("ثالثاً: الخلاصة والفرق", style = MaterialTheme.typography.labelLarge, color = BrightGold, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("إجمالي اللي لينا:", style = MaterialTheme.typography.bodySmall)
                            Text(MoneyMath.formatMoney(totalCreditsMinor), color = ProfitGreen, fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("إجمالي المسحوبات والخصومات:", style = MaterialTheme.typography.bodySmall)
                            Text(MoneyMath.formatMoney(totalDebitsMinor), color = LossRed, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = when {
                                    netBalanceMinor > 0L -> "الفرق (صافي مستحق لنا):"
                                    netBalanceMinor < 0L -> "الفرق (صافي مستحق علينا):"
                                    else -> "الفرق (متوازن):"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = MoneyMath.formatMoney(abs(netBalanceMinor)),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (netBalanceMinor >= 0L) ProfitGreen else LossRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = syncNetDebt,
                        onCheckedChange = { syncNetDebt = it }
                    )
                    Text(
                        text = "ربط الصافي مع سجل العملاء/الموردين والديون تلقائياً (دون المساس برصيد الخزينة)",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary
                    )
                }

                // Direct Print & PDF Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val draft = buildCurrentStatement()
                            val bytes = BackupExportService.buildSettlementPdfBytes(draft)
                            BackupExportService.printPdfBytes(
                                context = context,
                                jobName = draft.title,
                                pdfBytes = bytes
                            ).onFailure {
                                viewModel.postMessage(it.localizedMessage ?: "تعذر بدء الطباعة")
                            }
                        },
                        enabled = credits.isNotEmpty() || debits.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(40.dp).testTag("settlement_print_btn"),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, tint = BrightGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("طباعة مفصلة", color = BrightGold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val safeParty = partyName.trim().ifBlank { "Settlement" }.replace(" ", "_")
                            pdfExportLauncher.launch("Settlement_${safeParty}_${System.currentTimeMillis()}.pdf")
                        },
                        enabled = credits.isNotEmpty() || debits.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(40.dp).testTag("settlement_export_pdf_btn"),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("حفظ PDF", color = ElectricBlue, maxLines = 1)
                    }
                }

                errorMsg?.let { err ->
                    Text(err, color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (partyName.isBlank()) {
                        errorMsg = "يرجى إدخال اسم الجهة أو العميل."
                    } else if (credits.isEmpty() && debits.isEmpty()) {
                        errorMsg = "أضف بنداً واحداً على الأقل أو الصق التقرير للتحليل."
                    } else {
                        val draft = buildCurrentStatement()
                        viewModel.saveSettlementStatement(
                            statement = draft,
                            syncNetDebtToLiabilities = syncNetDebt
                        ) {
                            onDismiss()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                modifier = Modifier.testTag("settlement_save_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("حفظ في الحسابات")
            }
        },
        dismissButton = {
            TextButton(onClick = safeDismiss) { Text("إغلاق") }
        }
    )

    editingLineTarget?.let { (isCredit, editIdx) ->
        val existingItem = editIdx?.let { idx ->
            if (isCredit) credits.getOrNull(idx) else debits.getOrNull(idx)
        }
        SettlementLineEditorSubDialog(
            isCredit = isCredit,
            initialItem = existingItem,
            onSave = { savedItem ->
                val targetList = if (isCredit) credits else debits
                if (editIdx != null && editIdx in targetList.indices) {
                    targetList[editIdx] = savedItem
                } else {
                    targetList.add(savedItem)
                }
                editingLineTarget = null
            },
            onDismiss = { editingLineTarget = null }
        )
    }
}

@Composable
private fun SettlementItemRow(
    index: Int,
    item: SettlementLineItem,
    accent: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = Color.White.copy(alpha = 0.04f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("$index", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.categoryOrPeriod.ifBlank { "بند" },
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = MoneyMath.formatMoney(item.amountMinor),
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "تعديل البند", tint = ElectricBlue, modifier = Modifier.size(15.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "حذف البند", tint = LossRed, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun SettlementLineEditorSubDialog(
    isCredit: Boolean,
    initialItem: SettlementLineItem?,
    onSave: (SettlementLineItem) -> Unit,
    onDismiss: () -> Unit
) {
    var cat by remember(initialItem) {
        mutableStateOf(
            initialItem?.categoryOrPeriod ?: if (isCredit) "عمولات مستحقة" else "مسحوبات سابقة"
        )
    }
    var desc by remember(initialItem) { mutableStateOf(initialItem?.description.orEmpty()) }
    var amountText by remember(initialItem) {
        mutableStateOf(
            initialItem?.amountMinor?.takeIf { it > 0L }?.let { MoneyMath.minorToBigDecimal(it).toPlainString() }.orEmpty()
        )
    }
    var err by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isCredit) "بند مستحق لنا" else "بند مسحوبات / مصروفات علينا") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cat,
                    onValueChange = { cat = it },
                    label = { Text(if (isCredit) "الفترة الزمنية / التصنيف" else "التصنيف") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("البيان والتفاصيل *") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("القيمة (ج.م) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                err?.let { Text(it, color = LossRed, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = MoneyMath.parseToMinor(amountText)
                    if (desc.isBlank() || amt == null || amt <= 0L) {
                        err = "أدخل البيان ومبلغاً صحيحاً أكبر من صفر."
                    } else {
                        onSave(
                            SettlementLineItem(
                                id = initialItem?.id?.ifBlank { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString(),
                                categoryOrPeriod = cat.trim().ifBlank { if (isCredit) "مستحق" else "خصم" },
                                description = desc.trim(),
                                amountMinor = amt
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = if (isCredit) ProfitGreen else RoyalPurple)
            ) {
                Text("حفظ البند")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
