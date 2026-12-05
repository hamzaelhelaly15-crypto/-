package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ReportAnalyzerEngine
import com.example.core.MoneyMath
import com.example.data.model.ContactRecord
import com.example.data.model.ContactType
import com.example.data.model.FinancialScope
import com.example.data.model.ProjectCategory
import com.example.data.model.ProjectRecord
import com.example.data.model.ProjectStatus
import com.example.data.model.SettlementLineItem
import com.example.data.model.SettlementStatementRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.domain.BackupExportService
import com.example.ui.components.ClearImeOnDispose
import com.example.ui.components.ConfirmSensitiveActionDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyFinanceState
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.SettlementEditorAndPrintDialog
import com.example.ui.components.neonOutwardPop
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel

@Composable
fun ContactsScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    val context = LocalContext.current
    val activeReportFilter by viewModel.activeAccountReportFilter.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var statementContact by remember { mutableStateOf<ContactRecord?>(null) }
    var deletingContact by remember { mutableStateOf<ContactRecord?>(null) }
    var settlementTargetDraft by remember { mutableStateOf<SettlementStatementRecord?>(null) }
    var showSettlementDialog by remember { mutableStateOf(false) }

    val visibleContacts = remember(bundle.contacts, activeReportFilter) {
        val filter = activeReportFilter
        if (filter == null) bundle.contacts
        else bundle.contacts.filter { ReportAnalyzerEngine.matchesAccountContact(it, filter) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("العملاء والموردون والجهات", style = MaterialTheme.typography.titleMedium, color = NeonTextPrimary)
                        Text("${visibleContacts.size} جهة مطابقة", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .height(FinanceDimens.PrimaryActionButtonSize)
                            .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                            .testTag("add_contact_btn"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("جهة جديدة")
                    }
                }
                OutlinedButton(
                    onClick = {
                        settlementTargetDraft = null
                        showSettlementDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag("contacts_new_settlement_btn"),
                    border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = BrightGold, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تسجيل وطباعة كشف تسوية مفصل (لنا وعلينا)", color = BrightGold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        activeReportFilter?.let { reportFilter ->
            item {
                Surface(
                    color = ElectricBlue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(FinanceDimens.CardCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contacts_report_filter_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                        Text(
                            text = "فلتر التقرير: ${reportFilter.summaryLabel} (${visibleContacts.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearAccountReportFilter() }) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = BrightGold, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("إلغاء", color = BrightGold)
                        }
                    }
                }
            }
        }

        if (visibleContacts.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.Groups,
                    title = if (activeReportFilter != null) "لا توجد جهات مطابقة للتقرير" else "لا يوجد عملاء أو موردون مسجلون",
                    description = "سجّل العملاء، الموردين، جهات التعاقد، الأفراد، والبنوك مع الرصيد الافتتاحي وكشف الحساب.",
                    actionLabel = "إضافة أول جهة تعامل",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(visibleContacts, key = { it.id }) { c ->
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = if (c.remainingBalanceMinor >= 0L) ProfitGreen else LossRed,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(
                        modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${ContactType.safeValueOf(c.contactType).arabicLabel} • ${FinancialScope.safeValueOf(c.scope).arabicLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                MoneyMath.formatMoney(c.remainingBalanceMinor, c.currency),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (c.remainingBalanceMinor >= 0L) ProfitGreen else LossRed
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("افتتاحي: ${MoneyMath.formatMoney(c.openingBalanceMinor)}", style = MaterialTheme.typography.bodySmall)
                            Text("فواتير: ${MoneyMath.formatMoney(c.totalInvoicedMinor)}", style = MaterialTheme.typography.bodySmall)
                            Text("مدفوع: ${MoneyMath.formatMoney(c.totalPaidMinor)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { statementContact = c }) { Text("كشف الحساب التفصيلي") }
                                TextButton(onClick = {
                                    settlementTargetDraft = bundle.settlements.firstOrNull {
                                        it.linkedContactId == c.id || it.partyName.equals(c.name, ignoreCase = true)
                                    } ?: SettlementStatementRecord(
                                        partyName = c.name,
                                        title = "كشف حساب وتسوية — ${c.name}",
                                        scope = c.scope,
                                        currency = c.currency,
                                        linkedContactId = c.id
                                    )
                                    showSettlementDialog = true
                                }) {
                                    Text("تسوية وطباعة", color = BrightGold)
                                }
                            }
                            IconButton(
                                onClick = { deletingContact = c },
                                modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف الجهة",
                                    tint = LossRed,
                                    modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ContactEditorDialog(
            onSave = {
                viewModel.saveContact(it)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    if (showSettlementDialog) {
        SettlementEditorAndPrintDialog(
            initialStatement = settlementTargetDraft,
            existingContacts = bundle.contacts,
            viewModel = viewModel,
            onDismiss = {
                showSettlementDialog = false
                settlementTargetDraft = null
            }
        )
    }

    statementContact?.let { c ->
        val linkedSettlement = bundle.settlements.firstOrNull {
            it.linkedContactId == c.id || it.partyName.equals(c.name, ignoreCase = true)
        }
        val contactTxs = bundle.transactions.filter { it.contactId == c.id }
        ContactStatementDialog(
            contact = c,
            transactions = contactTxs,
            linkedSettlement = linkedSettlement,
            onPrintStatement = {
                val printable = linkedSettlement ?: SettlementStatementRecord(
                    title = "كشف حساب تفصيلي — ${c.name}",
                    partyName = c.name,
                    scope = c.scope,
                    currency = c.currency,
                    credits = buildList {
                        if (c.totalInvoicedMinor > 0L) {
                            add(SettlementLineItem(id = "inv", categoryOrPeriod = "فواتير ومستحقات", description = "إجمالي الفواتير والمستحقات لنا", amountMinor = c.totalInvoicedMinor))
                        }
                        contactTxs.filter {
                            TransactionType.safeValueOf(it.txType).let { t -> t.isOperationalIncome || t == TransactionType.COLLECTION || t == TransactionType.CUSTOMER_PAYMENT }
                        }.forEachIndexed { i, tx ->
                            add(SettlementLineItem(id = tx.id, categoryOrPeriod = MoneyMath.formatDate(tx.txDateMillis), description = tx.description, amountMinor = tx.amountMinor))
                        }
                    },
                    debits = buildList {
                        if (c.totalPaidMinor > 0L && contactTxs.isEmpty()) {
                            add(SettlementLineItem(id = "paid", categoryOrPeriod = "مسحوبات ودفعات", description = "إجمالي المدفوعات / المسحوبات", amountMinor = c.totalPaidMinor))
                        }
                        contactTxs.filter {
                            TransactionType.safeValueOf(it.txType).let { t -> t.isOperationalExpense || t == TransactionType.SUPPLIER_PAYMENT }
                        }.forEach { tx ->
                            add(SettlementLineItem(id = tx.id, categoryOrPeriod = MoneyMath.formatDate(tx.txDateMillis), description = tx.description, amountMinor = tx.amountMinor))
                        }
                    },
                    totalCreditsMinor = c.totalInvoicedMinor,
                    totalDebitsMinor = c.totalPaidMinor,
                    netBalanceMinor = c.remainingBalanceMinor
                )
                val bytes = BackupExportService.buildSettlementPdfBytes(printable)
                BackupExportService.printPdfBytes(context, printable.title, bytes)
                    .onFailure { viewModel.postMessage(it.localizedMessage ?: "تعذر الطباعة") }
            },
            onDismiss = { statementContact = null }
        )
    }

    deletingContact?.let { target ->
        ConfirmSensitiveActionDialog(
            title = "تأكيد حذف جهة التعامل",
            message = "هل تريد حذف (${target.name})؟",
            onConfirm = {
                viewModel.deleteContact(target)
                deletingContact = null
            },
            onDismiss = { deletingContact = null }
        )
    }
}

@Composable
fun ProjectsScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    var showAddProject by remember { mutableStateOf(false) }
    var deletingProject by remember { mutableStateOf<ProjectRecord?>(null) }

    val summaries = bundle.projectSummaries

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("المشروعات والعقود", style = MaterialTheme.typography.titleMedium, color = NeonTextPrimary)
                    Text("${summaries.size} مشروع / عقد مسجل", style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { showAddProject = true },
                    modifier = Modifier
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 6.dp)
                        .testTag("add_project_btn"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("مشروع جديد")
                }
            }
        }

        if (summaries.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.Work,
                    title = "لا توجد مشروعات أو عقود نشطة",
                    description = "سجّل عقود التغذية المدرسية والمؤسسية وتوريد الأغذية وتصدير الحاصلات لمتابعة الإيراد والتكلفة والربحية والتدفق النقدي لكل عقد.",
                    actionLabel = "إضافة أول مشروع",
                    onAction = { showAddProject = true }
                )
            }
        } else {
            items(summaries, key = { it.project.id }) { ps ->
                val p = ps.project
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = if (ps.netProfitMinor >= 0L) ElectricBlue else LossRed,
                    cornerRadius = FinanceDimens.CardCornerRadius
                ) {
                    Column(
                        modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${ProjectCategory.safeValueOf(p.category).arabicLabel} • العميل: ${p.clientName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(7.dp)
                            ) {
                                Text(
                                    ProjectStatus.safeValueOf(p.status).arabicLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("قيمة العقد:", style = MaterialTheme.typography.bodySmall)
                            Text(MoneyMath.formatMoney(p.contractValueMinor, p.currency), fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("المتحصلات / الإيرادات:", style = MaterialTheme.typography.bodySmall)
                            Text(MoneyMath.formatMoney(ps.inflowsMinor, p.currency), color = ProfitGreen, fontWeight = FontWeight.SemiBold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("المصروفات والتكاليف:", style = MaterialTheme.typography.bodySmall)
                            Text(MoneyMath.formatMoney(ps.outflowsMinor, p.currency), color = LossRed, fontWeight = FontWeight.SemiBold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("صافي الربح / التدفق:", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${MoneyMath.formatMoney(ps.netProfitMinor, p.currency)} (${MoneyMath.formatPercentFromBps(ps.profitMarginBps)})",
                                color = if (ps.netProfitMinor >= 0L) ProfitGreen else LossRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("المتبقي للتحصيل:", style = MaterialTheme.typography.bodySmall)
                            Text(MoneyMath.formatMoney(ps.remainingReceivableMinor, p.currency), color = ElectricBlue)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${MoneyMath.formatDate(p.startDateMillis)} - ${MoneyMath.formatDate(p.endDateMillis)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            IconButton(
                                onClick = { deletingProject = p },
                                modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف المشروع",
                                    tint = LossRed,
                                    modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddProject) {
        ProjectEditorDialog(
            contacts = bundle.contacts,
            onSave = {
                viewModel.saveProject(it)
                showAddProject = false
            },
            onDismiss = { showAddProject = false }
        )
    }

    deletingProject?.let { target ->
        ConfirmSensitiveActionDialog(
            title = "تأكيد حذف المشروع",
            message = "هل تريد حذف المشروع (${target.name})؟",
            onConfirm = {
                viewModel.deleteProject(target)
                deletingProject = null
            },
            onDismiss = { deletingProject = null }
        )
    }
}

@Composable
private fun ContactEditorDialog(
    onSave: (ContactRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var contactType by remember { mutableStateOf(ContactType.CUSTOMER) }
    var scope by remember { mutableStateOf(FinancialScope.COMPANY) }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var openingText by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة عميل / مورد / جهة") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم *") }, modifier = Modifier.fillMaxWidth())
                DropdownSelectorField(
                    label = "النوع",
                    selectedText = contactType.arabicLabel,
                    options = ContactType.entries.map { it to it.arabicLabel },
                    onSelected = { contactType = it }
                )
                DropdownSelectorField(
                    label = "النطاق",
                    selectedText = scope.arabicLabel,
                    options = FinancialScope.entries.map { it to it.arabicLabel },
                    onSelected = { scope = it }
                )
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("الهاتف") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("العنوان") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text("الرصيد الافتتاحي (موجب=لنا / سالب=علينا)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val op = MoneyMath.parseToMinor(openingText.ifBlank { "0" })
                    if (name.isBlank() || op == null) {
                        error = "أدخل الاسم والرصيد الافتتاحي بشكل صحيح"
                    } else {
                        onSave(
                            ContactRecord(
                                name = name.trim(),
                                contactType = contactType.name,
                                scope = scope.name,
                                phone = phone.ifBlank { null },
                                address = address.ifBlank { null },
                                openingBalanceMinor = op,
                                remainingBalanceMinor = op,
                                notes = notes.ifBlank { null }
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun ContactStatementDialog(
    contact: ContactRecord,
    transactions: List<TransactionRecord>,
    linkedSettlement: SettlementStatementRecord?,
    onPrintStatement: () -> Unit,
    onDismiss: () -> Unit
) {
    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("كشف حساب: ${contact.name}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("النوع: ${ContactType.safeValueOf(contact.contactType).arabicLabel}")
                Text("الرصيد الافتتاحي: ${MoneyMath.formatMoney(contact.openingBalanceMinor, contact.currency)}")
                Text("إجمالي الفواتير والمستحقات: ${MoneyMath.formatMoney(contact.totalInvoicedMinor, contact.currency)}")
                Text("إجمالي المدفوع/المسحوبات: ${MoneyMath.formatMoney(contact.totalPaidMinor, contact.currency)}")
                Text(
                    "الرصيد المتبقي: ${MoneyMath.formatMoney(contact.remainingBalanceMinor, contact.currency)}",
                    fontWeight = FontWeight.Bold,
                    color = ElectricBlue
                )
                if (linkedSettlement != null) {
                    HorizontalDivider()
                    Text(
                        text = "كشف التسوية المفصل (${linkedSettlement.credits.size} مستحق • ${linkedSettlement.debits.size} مسحوبات)",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrightGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "لنا: ${MoneyMath.formatMoney(linkedSettlement.totalCreditsMinor)} • علينا: ${MoneyMath.formatMoney(linkedSettlement.totalDebitsMinor)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider()
                if (transactions.isEmpty() && linkedSettlement == null) {
                    Text("لا توجد حركات مسجلة لهذه الجهة.", style = MaterialTheme.typography.bodySmall)
                } else {
                    transactions.forEach { tx ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(tx.description, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${MoneyMath.formatDate(tx.txDateMillis)} • ${TransactionType.safeValueOf(tx.txType).arabicLabel} • ${MoneyMath.formatMoney(tx.amountMinor, tx.currency)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onPrintStatement,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                modifier = Modifier.testTag("contact_statement_print_btn")
            ) {
                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("طباعة الكشف")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
private fun ProjectEditorDialog(
    contacts: List<ContactRecord>,
    onSave: (ProjectRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ProjectCategory.SCHOOL_FEEDING) }
    var selectedClient by remember { mutableStateOf(contacts.firstOrNull()) }
    var clientName by remember { mutableStateOf("") }
    var contractRef by remember { mutableStateOf("") }
    var valueText by remember { mutableStateOf("") }
    var directBudgetText by remember { mutableStateOf("0") }
    var indirectBudgetText by remember { mutableStateOf("0") }
    var startMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var endMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 90L * 86_400_000L) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مشروع / عقد جديد") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المشروع / العقد *") }, modifier = Modifier.fillMaxWidth())
                DropdownSelectorField(
                    label = "فئة المشروع",
                    selectedText = category.arabicLabel,
                    options = ProjectCategory.entries.map { it to it.arabicLabel },
                    onSelected = { category = it }
                )
                if (contacts.isNotEmpty()) {
                    DropdownSelectorField(
                        label = "العميل من السجل (اختياري)",
                        selectedText = selectedClient?.name ?: "إدخال يدوي",
                        options = listOf(null to "إدخال يدوي") + contacts.map { it to it.name },
                        onSelected = {
                            selectedClient = it
                            if (it != null) clientName = it.name
                        }
                    )
                }
                OutlinedTextField(value = clientName, onValueChange = { clientName = it }, label = { Text("اسم العميل / الجهة المتعاقدة *") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = contractRef, onValueChange = { contractRef = it }, label = { Text("رقم / مرجع العقد") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text("قيمة العقد *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = directBudgetText,
                        onValueChange = { directBudgetText = it },
                        label = { Text("موازنة مباشرة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = indirectBudgetText,
                        onValueChange = { indirectBudgetText = it },
                        label = { Text("موازنة غير مباشرة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                DatePickerField(label = "تاريخ البداية", dateMillis = startMillis, onDateSelected = { startMillis = it })
                DatePickerField(label = "تاريخ الانتهاء", dateMillis = endMillis, onDateSelected = { endMillis = it })
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات العقد") }, modifier = Modifier.fillMaxWidth())
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val valMinor = MoneyMath.parseToMinor(valueText)
                    val dirMinor = MoneyMath.parseToMinor(directBudgetText.ifBlank { "0" }) ?: 0L
                    val indMinor = MoneyMath.parseToMinor(indirectBudgetText.ifBlank { "0" }) ?: 0L
                    if (name.isBlank() || clientName.isBlank() || valMinor == null || valMinor < 0L) {
                        error = "أدخل اسم المشروع والعميل وقيمة العقد"
                    } else {
                        onSave(
                            ProjectRecord(
                                name = name.trim(),
                                category = category.name,
                                clientContactId = selectedClient?.id,
                                clientName = clientName.trim(),
                                contractReference = contractRef.ifBlank { null },
                                startDateMillis = startMillis,
                                endDateMillis = endMillis,
                                contractValueMinor = valMinor,
                                directCostBudgetMinor = dirMinor,
                                indirectCostBudgetMinor = indMinor,
                                notes = notes.ifBlank { null }
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("حفظ المشروع") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
