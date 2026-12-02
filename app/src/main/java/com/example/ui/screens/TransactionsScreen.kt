package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ReportAnalyzerEngine
import com.example.core.MoneyMath
import com.example.data.model.ContactRecord
import com.example.data.model.FinancialAccount
import com.example.data.model.PaymentMethod
import com.example.data.model.ProjectRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.ui.components.ClearImeOnDispose
import com.example.ui.components.ConfirmSensitiveActionDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyFinanceState
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.neonOutwardPop
import com.example.ui.components.rememberSafeImeAction
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonOutline
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel
import kotlin.math.max

private enum class TxTypeFilter(val label: String) {
    ALL("كل الأنواع"),
    INCOME("إيرادات"),
    EXPENSE("مصروفات"),
    TRANSFER("تحويلات")
}

@Composable
fun TransactionsScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel,
    openEditorInitially: Boolean = false
) {
    val activeReportFilter by viewModel.activeAccountReportFilter.collectAsStateWithLifecycle()
    val activeReportAnalysis by viewModel.activeReportAnalysis.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var scopeFilter by remember { mutableStateOf<TxScope?>(null) }
    var typeFilter by remember { mutableStateOf(TxTypeFilter.ALL) }
    var showCreateDialog by remember { mutableStateOf(openEditorInitially) }
    var editingTx by remember { mutableStateOf<TransactionRecord?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionRecord?>(null) }

    val filtered = remember(bundle.transactions, searchQuery, scopeFilter, typeFilter, activeReportFilter) {
        bundle.transactions.filter { tx ->
            val matchScope = scopeFilter == null || tx.scope == scopeFilter?.name
            val parsedType = TransactionType.safeValueOf(tx.txType)
            val matchType = when (typeFilter) {
                TxTypeFilter.ALL -> true
                TxTypeFilter.INCOME -> parsedType.isOperationalIncome
                TxTypeFilter.EXPENSE -> parsedType.isOperationalExpense
                TxTypeFilter.TRANSFER -> !parsedType.isOperationalIncome && !parsedType.isOperationalExpense
            }
            val q = searchQuery.trim()
            val matchSearch = q.isEmpty() ||
                tx.description.contains(q, ignoreCase = true) ||
                tx.category.contains(q, ignoreCase = true) ||
                tx.txNumber.contains(q, ignoreCase = true) ||
                tx.accountName.contains(q, ignoreCase = true) ||
                (tx.projectName?.contains(q, ignoreCase = true) == true) ||
                (tx.contactName?.contains(q, ignoreCase = true) == true)
            val matchReport = activeReportFilter?.let { filter ->
                ReportAnalyzerEngine.matchesAccountTransaction(tx, filter)
            } ?: true
            matchScope && matchType && matchSearch && matchReport
        }
    }

    val activeFiltered = remember(filtered) {
        filtered.filter { it.status != TransactionStatus.VOIDED.name }
    }
    val totalIncomeMinor = remember(activeFiltered) {
        activeFiltered
            .filter { TransactionType.safeValueOf(it.txType).isOperationalIncome }
            .sumOf { it.egpEquivalentMinor }
    }
    val totalExpenseMinor = remember(activeFiltered) {
        activeFiltered
            .filter { TransactionType.safeValueOf(it.txType).isOperationalExpense }
            .sumOf { it.egpEquivalentMinor }
    }
    val netMinor = totalIncomeMinor - totalExpenseMinor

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "الإيرادات والمصروفات واليومية",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${activeFiltered.size} قيد مالي فعلي",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .neonOutwardPop(RoyalPurple, cornerRadius = 14.dp, elevation = 6.dp)
                        .testTag("add_transaction_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("معاملة جديدة", maxLines = 1)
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
                        .testTag("active_report_filter_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                        Text(
                            text = "فلتر التقرير المفعّل: ${reportFilter.summaryLabel} (${activeFiltered.size} مطابقة)",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewModel.clearAccountReportFilter() },
                            modifier = Modifier.testTag("clear_report_filter_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = BrightGold, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("إلغاء", color = BrightGold)
                        }
                    }
                }
            }
        } ?: activeReportAnalysis?.let { analysis ->
            item {
                FilterChip(
                    selected = false,
                    onClick = { viewModel.applyReportFilterToAccount() },
                    leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("تطبيق فلتر آخر تقرير (${analysis.sourceFileName})", maxLines = 1) }
                )
            }
        }

        // Compact KPI Summary + Real Canvas Indicator Chart (only computed from live entries)
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth().testTag("tx_summary_card"),
                accentColor = ElectricBlue,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(
                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.28f)),
                            modifier = Modifier.weight(0.85f)
                        ) {
                            Column(modifier = Modifier.padding(7.dp)) {
                                Text("القيود", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary)
                                Text(
                                    activeFiltered.size.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ElectricBlue,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.30f)),
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Column(modifier = Modifier.padding(7.dp)) {
                                Text("الإيرادات", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary)
                                Text(
                                    MoneyMath.formatMoney(totalIncomeMinor),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ProfitGreen,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, LossRed.copy(alpha = 0.30f)),
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Column(modifier = Modifier.padding(7.dp)) {
                                Text("المصروفات", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary)
                                Text(
                                    MoneyMath.formatMoney(totalExpenseMinor),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LossRed,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "صافي الحركة التشغيلية (دون التحويلات):",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonTextSecondary
                        )
                        Text(
                            MoneyMath.formatMoney(netMinor),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (netMinor >= 0L) ProfitGreen else LossRed
                        )
                    }

                    if (totalIncomeMinor > 0L || totalExpenseMinor > 0L) {
                        val maxVal = max(totalIncomeMinor, totalExpenseMinor).coerceAtLeast(1L).toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                Triple("الإيرادات التشغيلية", totalIncomeMinor, ProfitGreen),
                                Triple("المصروفات التشغيلية", totalExpenseMinor, LossRed)
                            ).forEach { (_, amount, barColor) ->
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                ) {
                                    drawRoundRect(
                                        color = Color(0x26FFFFFF),
                                        cornerRadius = CornerRadius(6f, 6f),
                                        size = size
                                    )
                                    val ratio = (amount.toFloat() / maxVal).coerceIn(0f, 1f)
                                    if (ratio > 0f) {
                                        drawRoundRect(
                                            color = barColor,
                                            cornerRadius = CornerRadius(6f, 6f),
                                            size = Size(width = max(size.width * ratio, 10f), height = size.height),
                                            topLeft = Offset.Zero
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("بحث بالوصف، رقم القيد، الحساب، المشروع، أو العميل", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize)) },
                modifier = Modifier.fillMaxWidth().testTag("tx_search_input"),
                singleLine = true,
                shape = RoundedCornerShape(FinanceDimens.CardCornerRadius)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = scopeFilter == null,
                            onClick = { scopeFilter = null },
                            label = { Text("كل النطاقات", maxLines = 1) }
                        )
                    }
                    items(TxScope.entries) { sc ->
                        FilterChip(
                            selected = scopeFilter == sc,
                            onClick = { scopeFilter = sc },
                            label = { Text(sc.arabicLabel, maxLines = 1) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TxTypeFilter.entries) { tf ->
                        FilterChip(
                            selected = typeFilter == tf,
                            onClick = { typeFilter = tf },
                            label = { Text(tf.label, maxLines = 1) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.ReceiptLong,
                    title = "لا توجد معاملات مطابقة",
                    description = if (bundle.accounts.isEmpty()) {
                        "أضف خزينة أو حساباً بنكياً أولاً لتسجيل الحركات اليومية عليه."
                    } else {
                        "اضغط على (معاملة جديدة) لتسجيل إيراد، مصروف، تحصيل، سداد مورد، أو تحويل داخلي."
                    },
                    actionLabel = if (bundle.accounts.isNotEmpty()) "تسجيل أول معاملة" else null,
                    onAction = if (bundle.accounts.isNotEmpty()) { { showCreateDialog = true } } else null
                )
            }
        } else {
            items(filtered, key = { it.id }) { tx ->
                val type = TransactionType.safeValueOf(tx.txType)
                val amountColor = when {
                    type.isOperationalIncome -> ProfitGreen
                    type.isOperationalExpense -> LossRed
                    else -> ElectricBlue
                }
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = amountColor,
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
                                    tx.description,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NeonTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${tx.txNumber} • ${MoneyMath.formatDate(tx.txDateMillis)} • ${TxScope.safeValueOf(tx.scope).arabicLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                MoneyMath.formatMoney(tx.amountMinor, tx.currency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = amountColor,
                                maxLines = 1
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, NeonOutline),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Text(
                                    "${type.arabicLabel} • ${tx.accountName}" +
                                        (tx.projectName?.let { " • $it" } ?: "") +
                                        (tx.contactName?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { editingTx = tx },
                                    modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "تعديل المعاملة",
                                        modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                                    )
                                }
                                IconButton(
                                    onClick = { deletingTx = tx },
                                    modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "حذف المعاملة",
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
    }

    if (showCreateDialog || editingTx != null) {
        TransactionEditorDialog(
            initial = editingTx,
            accounts = bundle.accounts.filter { !it.archived },
            projects = bundle.projects,
            contacts = bundle.contacts,
            onSave = { tx ->
                viewModel.recordTransaction(tx, bundle.transactions)
                showCreateDialog = false
                editingTx = null
            },
            onDismiss = {
                showCreateDialog = false
                editingTx = null
            }
        )
    }

    deletingTx?.let { target ->
        ConfirmSensitiveActionDialog(
            title = "تأكيد حذف المعاملة المالية",
            message = "سيتم حذف القيد (${target.txNumber}) وعكس أثره المالي تلقائياً على رصيد (${target.accountName}). هل تريد المتابعة؟",
            onConfirm = {
                viewModel.deleteTransaction(target)
                deletingTx = null
            },
            onDismiss = { deletingTx = null }
        )
    }
}

@Composable
fun TransactionEditorDialog(
    initial: TransactionRecord?,
    accounts: List<FinancialAccount>,
    projects: List<ProjectRecord>,
    contacts: List<ContactRecord>,
    onSave: (TransactionRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var txType by remember { mutableStateOf(TransactionType.safeValueOf(initial?.txType)) }
    var scope by remember { mutableStateOf(TxScope.safeValueOf(initial?.scope)) }
    var selectedAccount by remember {
        mutableStateOf(accounts.firstOrNull { it.id == initial?.accountId } ?: accounts.firstOrNull())
    }
    var targetAccount by remember {
        mutableStateOf(accounts.firstOrNull { it.id == initial?.targetAccountId } ?: accounts.getOrNull(1))
    }
    var selectedProject by remember { mutableStateOf(projects.firstOrNull { it.id == initial?.projectId }) }
    var selectedContact by remember { mutableStateOf(contacts.firstOrNull { it.id == initial?.contactId }) }
    var category by remember { mutableStateOf(initial?.category ?: "تشغيل ومشتريات") }
    var amountText by remember {
        mutableStateOf(if (initial != null) MoneyMath.formatMoneyPlain(initial.amountMinor).replace(",", "") else "")
    }
    var currency by remember { mutableStateOf(initial?.currency ?: selectedAccount?.currency ?: "EGP") }
    var rateText by remember { mutableStateOf("1") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.safeValueOf(initial?.paymentMethod)) }
    var dateMillis by remember { mutableLongStateOf(initial?.txDateMillis ?: System.currentTimeMillis()) }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val isTransfer = txType == TransactionType.INTERNAL_TRANSFER ||
        txType == TransactionType.OWNER_CONTRIBUTION ||
        txType == TransactionType.OWNER_WITHDRAWAL

    ClearImeOnDispose()
    val safeDismiss = rememberSafeImeAction(onDismiss)

    AlertDialog(
        onDismissRequest = safeDismiss,
        title = { Text(if (initial == null) "تسجيل معاملة مالية" else "تعديل بيانات المعاملة") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (accounts.isEmpty()) {
                    Text("يجب إنشاء خزينة أو حساب بنكي أولاً قبل تسجيل المعاملات.", color = LossRed)
                } else {
                    if (initial != null) {
                        Text(
                            "تعديل بيانات القيد (التاريخ/التصنيف/المشروع/الوصف). لتعديل المبلغ أو الحساب أو الجهة، احذف القيد ليُعكس أثره المحاسبي ثم أنشئ قيداً جديداً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricBlue
                        )
                    }
                    val isCreate = initial == null
                    DropdownSelectorField(
                        label = "نوع المعاملة",
                        selectedText = txType.arabicLabel,
                        options = TransactionType.entries.map { it to it.arabicLabel },
                        enabled = isCreate,
                        onSelected = {
                            txType = it
                            if (it == TransactionType.INTERNAL_TRANSFER ||
                                it == TransactionType.OWNER_CONTRIBUTION ||
                                it == TransactionType.OWNER_WITHDRAWAL
                            ) {
                                scope = TxScope.INTER_ACCOUNT
                            }
                        }
                    )
                    DropdownSelectorField(
                        label = "الذمة المالية",
                        selectedText = scope.arabicLabel,
                        options = TxScope.entries.map { it to it.arabicLabel },
                        enabled = isCreate,
                        onSelected = { scope = it }
                    )
                    DropdownSelectorField(
                        label = if (isTransfer) "من حساب *" else "الحساب / الخزينة *",
                        selectedText = selectedAccount?.name ?: "اختر الحساب",
                        options = accounts.map { it to "${it.name} (${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)})" },
                        enabled = isCreate,
                        onSelected = {
                            selectedAccount = it
                            currency = it.currency
                        }
                    )
                    if (isTransfer) {
                        DropdownSelectorField(
                            label = "إلى حساب *",
                            selectedText = targetAccount?.name ?: "اختر الحساب المستلم",
                            options = accounts.map { it to "${it.name} (${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)})" },
                            enabled = isCreate,
                            onSelected = { targetAccount = it }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text("المبلغ *") },
                            enabled = isCreate,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = currency,
                            onValueChange = { currency = it.uppercase() },
                            label = { Text("العملة") },
                            enabled = isCreate,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (currency != "EGP") {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text("سعر الصرف إلى الجنيه (يدوي)") },
                            enabled = isCreate,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("التصنيف *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("الوصف / البيان *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownSelectorField(
                        label = "وسيلة الدفع",
                        selectedText = paymentMethod.arabicLabel,
                        options = PaymentMethod.entries.map { it to it.arabicLabel },
                        onSelected = { paymentMethod = it }
                    )
                    if (projects.isNotEmpty()) {
                        DropdownSelectorField(
                            label = "المشروع (اختياري)",
                            selectedText = selectedProject?.name ?: "بدون مشروع",
                            options = listOf(null to "بدون مشروع") + projects.map { it to it.name },
                            onSelected = { selectedProject = it }
                        )
                    }
                    if (contacts.isNotEmpty()) {
                        DropdownSelectorField(
                            label = "العميل / المورد (اختياري)",
                            selectedText = selectedContact?.name ?: "بدون جهة",
                            options = listOf(null to "بدون جهة") + contacts.map { it to it.name },
                            enabled = isCreate,
                            onSelected = { selectedContact = it }
                        )
                    }
                    DatePickerField(label = "التاريخ", dateMillis = dateMillis, onDateSelected = { dateMillis = it })
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات / رقم فاتورة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (error != null) Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            val safeSave = rememberSafeImeAction {
                val acc = selectedAccount
                val amt = MoneyMath.parseToMinor(amountText)
                val rate = if (currency == "EGP") MoneyMath.QTY_SCALE else (MoneyMath.parseToScaled(rateText) ?: MoneyMath.QTY_SCALE)
                if (acc == null || amt == null || amt <= 0L || description.isBlank()) {
                    error = "يرجى استكمال الحساب والمبلغ والوصف"
                } else if (isTransfer && (targetAccount == null || targetAccount?.id == acc.id)) {
                    error = "اختر حساباً مستلماً مختلفاً"
                } else {
                    onSave(
                        TransactionRecord(
                            id = initial?.id ?: "",
                            txNumber = initial?.txNumber ?: "",
                            txDateMillis = dateMillis,
                            scope = scope.name,
                            txType = txType.name,
                            category = category.ifBlank { txType.arabicLabel },
                            accountId = acc.id,
                            accountName = acc.name,
                            targetAccountId = if (isTransfer) targetAccount?.id else null,
                            targetAccountName = if (isTransfer) targetAccount?.name else null,
                            projectId = selectedProject?.id,
                            projectName = selectedProject?.name,
                            contactId = selectedContact?.id,
                            contactName = selectedContact?.name,
                            amountMinor = amt,
                            currency = currency.ifBlank { "EGP" },
                            exchangeRateScaled = rate,
                            egpEquivalentMinor = MoneyMath.convertToEgpMinor(amt, rate),
                            paymentMethod = paymentMethod.name,
                            description = description.trim(),
                            status = initial?.status ?: TransactionStatus.POSTED.name,
                            notes = notes.ifBlank { null }
                        )
                    )
                }
            }
            Button(
                enabled = accounts.isNotEmpty(),
                onClick = safeSave,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) { Text("حفظ القيد") }
        },
        dismissButton = { TextButton(onClick = safeDismiss) { Text("إلغاء") } }
    )
}
