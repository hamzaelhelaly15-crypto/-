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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.MoneyMath
import com.example.data.model.AccountType
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.PaymentMethod
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.domain.FinancialEngine
import com.example.ui.components.ClearImeOnDispose
import com.example.ui.components.ConfirmSensitiveActionDialog
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyFinanceState
import com.example.ui.components.ExecutiveHeroBanner
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.neonOutwardPop
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel

@Composable
fun IdentityFinanceScreen(
    scope: FinancialScope,
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    val summary = if (scope == FinancialScope.PERSONAL) bundle.overview.personal else bundle.overview.company
    val accounts = bundle.accounts.filter { it.scope == scope.name && !it.archived }
    val liabilities = bundle.liabilities.filter { it.scope == scope.name }
    val txs = bundle.transactions.filter { it.scope == scope.name || it.scope == TxScope.INTER_ACCOUNT.name }

    var showTransferDialog by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var deletingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var statementAccount by remember { mutableStateOf<FinancialAccount?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            ExecutiveHeroBanner(
                title = scope.arabicLabel,
                subtitle = if (scope == FinancialScope.PERSONAL) {
                    "ذمة مالية مستقلة تماماً عن حسابات الشركة"
                } else {
                    "حسابات الشركة الوطنية اللوجستية للتوريد والتغذية والتصدير"
                },
                primaryMetricLabel = "صافي المركز المالي (${scope.arabicLabel})",
                primaryMetricValue = MoneyMath.formatMoney(summary.netWorthMinor),
                secondaryMetricLabel = "السيولة النقدية المتاحة",
                secondaryMetricValue = MoneyMath.formatMoney(summary.cashAvailableMinor)
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
            ) {
                Button(
                    onClick = { showTransferDialog = true },
                    enabled = bundle.accounts.size >= 2,
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .neonOutwardPop(ElectricBlue, cornerRadius = 10.dp, elevation = 6.dp)
                        .testTag("open_inter_transfer_btn"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = androidx.compose.ui.graphics.Color(0xFF060913))
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (scope == FinancialScope.PERSONAL) "تمويل الشركة / سحب" else "تحويل / تمويل مالك",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { showAccountDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .neonOutwardPop(RoyalPurple, cornerRadius = 10.dp, elevation = 4.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.72f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إضافة حساب", color = NeonTextPrimary, maxLines = 1)
                }
            }
        }

        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = ElectricBlue,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(
                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("ملخص الأداء والرصيد", style = MaterialTheme.typography.titleSmall, color = NeonTextPrimary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("إجمالي الأصول:")
                        Text(MoneyMath.formatMoney(summary.totalAssetsMinor), fontWeight = FontWeight.Bold, color = ElectricBlue)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("إجمالي الالتزامات:")
                        Text(MoneyMath.formatMoney(summary.totalLiabilitiesMinor), fontWeight = FontWeight.Bold, color = LossRed)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الإيرادات التشغيلية:")
                        Text(MoneyMath.formatMoney(summary.operationalIncomeMinor), fontWeight = FontWeight.Bold, color = ProfitGreen)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("المصروفات التشغيلية:")
                        Text(MoneyMath.formatMoney(summary.operationalExpenseMinor), fontWeight = FontWeight.Bold)
                    }
                    if (scope == FinancialScope.PERSONAL) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("سلف/تمويلات مقدمة للشركة:")
                            Text(MoneyMath.formatMoney(bundle.overview.ownerAdvancesToCompanyMinor), fontWeight = FontWeight.Bold, color = RoyalPurple)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("مسحوبات المالك من الشركة:")
                            Text(MoneyMath.formatMoney(bundle.overview.ownerWithdrawalsFromCompanyMinor), fontWeight = FontWeight.Bold, color = RoyalPurple)
                        }
                    }
                }
            }
        }

        item {
            Text(
                "الحسابات والخزائن (${accounts.size})",
                style = MaterialTheme.typography.titleSmall,
                color = NeonTextPrimary
            )
        }

        if (accounts.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "لا توجد حسابات مسجلة في ${scope.arabicLabel}",
                    description = "أضف خزينة أو حساب بنكي أو محفظة إلكترونية لبدء تتبع الأرصدة بدقة.",
                    actionLabel = "إضافة حساب الآن",
                    onAction = { showAccountDialog = true }
                )
            }
        } else {
            items(accounts, key = { it.id }) { acc ->
                AccountCard(
                    account = acc,
                    transactions = bundle.transactions,
                    onEdit = { editingAccount = acc },
                    onDelete = { deletingAccount = acc },
                    onOpenStatement = { statementAccount = acc }
                )
            }
        }

        item {
            Text(
                "أحدث الحركات (${txs.size}) • الالتزامات (${liabilities.size})",
                style = MaterialTheme.typography.titleSmall,
                color = NeonTextPrimary
            )
        }

        items(txs.take(15), key = { it.id }) { tx ->
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = RoyalPurple,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Row(
                    modifier = Modifier.padding(FinanceDimens.CardInnerPadding).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.description, style = MaterialTheme.typography.labelLarge)
                        Text(
                            "${TransactionType.safeValueOf(tx.txType).arabicLabel} • ${tx.accountName} • ${MoneyMath.formatDate(tx.txDateMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        MoneyMath.formatMoney(tx.amountMinor, tx.currency),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = NeonTextPrimary
                    )
                }
            }
        }
    }

    if (showAccountDialog || editingAccount != null) {
        AccountEditorDialog(
            defaultScope = scope,
            initial = editingAccount,
            onSave = {
                viewModel.saveAccount(it)
                showAccountDialog = false
                editingAccount = null
            },
            onDismiss = {
                showAccountDialog = false
                editingAccount = null
            }
        )
    }

    if (showTransferDialog) {
        InterAccountTransferDialog(
            accounts = bundle.accounts.filter { !it.archived },
            onConfirm = { tx ->
                viewModel.recordTransaction(tx, bundle.transactions)
                showTransferDialog = false
            },
            onDismiss = { showTransferDialog = false }
        )
    }

    deletingAccount?.let { target ->
        ConfirmSensitiveActionDialog(
            title = "تأكيد حذف الحساب",
            message = "هل أنت متأكد من حذف الحساب (${target.name})؟ يُنصح بعدم حذف حساب عليه معاملات مسجلة.",
            onConfirm = {
                viewModel.deleteAccount(target)
                deletingAccount = null
            },
            onDismiss = { deletingAccount = null }
        )
    }

    statementAccount?.let { acc ->
        AccountStatementDialog(
            account = acc,
            transactions = bundle.transactions.filter { it.accountId == acc.id || it.targetAccountId == acc.id },
            onDismiss = { statementAccount = null }
        )
    }
}

@Composable
fun TreasuryAccountsScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    var editingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var statementAccount by remember { mutableStateOf<FinancialAccount?>(null) }

    val totalCash = bundle.accounts.filter { !it.archived }.sumOf { it.currentBalanceMinor }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            ExecutiveHeroBanner(
                title = "الخزينة والبنوك والمحافظ",
                subtitle = "إدارة الخزائن النقدية والحسابات البنكية والمحافظ والمطابقة",
                primaryMetricLabel = "إجمالي الأرصدة النقدية المتاحة",
                primaryMetricValue = MoneyMath.formatMoney(totalCash),
                secondaryMetricLabel = "عدد الحسابات النشطة",
                secondaryMetricValue = "${bundle.accounts.count { !it.archived }} حساب"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
            ) {
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag("add_treasury_account_btn"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إضافة حساب / خزينة")
                }
                OutlinedButton(
                    onClick = { showTransferDialog = true },
                    enabled = bundle.accounts.size >= 2,
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تحويل بين حسابين")
                }
            }
        }

        if (bundle.accounts.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.AccountBalance,
                    title = "لا توجد خزائن أو حسابات بنكية بعد",
                    description = "أضف الخزينة النقدية أو الحساب البنكي أو المحفظة الإلكترونية برصيدها الافتتاحي الفعلي.",
                    actionLabel = "إضافة أول حساب",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(bundle.accounts, key = { it.id }) { acc ->
                AccountCard(
                    account = acc,
                    transactions = bundle.transactions,
                    onEdit = { editingAccount = acc },
                    onDelete = { deletingAccount = acc },
                    onOpenStatement = { statementAccount = acc }
                )
            }
        }
    }

    if (showCreateDialog || editingAccount != null) {
        AccountEditorDialog(
            defaultScope = FinancialScope.COMPANY,
            initial = editingAccount,
            onSave = {
                viewModel.saveAccount(it)
                showCreateDialog = false
                editingAccount = null
            },
            onDismiss = {
                showCreateDialog = false
                editingAccount = null
            }
        )
    }

    if (showTransferDialog) {
        InterAccountTransferDialog(
            accounts = bundle.accounts.filter { !it.archived },
            onConfirm = { tx ->
                viewModel.recordTransaction(tx, bundle.transactions)
                showTransferDialog = false
            },
            onDismiss = { showTransferDialog = false }
        )
    }

    deletingAccount?.let { target ->
        ConfirmSensitiveActionDialog(
            title = "تأكيد حذف الحساب",
            message = "هل أنت متأكد من حذف الحساب (${target.name})؟ يُنصح بعدم حذف حساب عليه معاملات مسجلة.",
            onConfirm = {
                viewModel.deleteAccount(target)
                deletingAccount = null
            },
            onDismiss = { deletingAccount = null }
        )
    }

    statementAccount?.let { acc ->
        AccountStatementDialog(
            account = acc,
            transactions = bundle.transactions.filter { it.accountId == acc.id || it.targetAccountId == acc.id },
            onDismiss = { statementAccount = null }
        )
    }
}

@Composable
private fun AccountCard(
    account: FinancialAccount,
    transactions: List<TransactionRecord>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenStatement: (() -> Unit)? = null
) {
    val netTxDelta = FinancialEngine.computeAccountNetChangeFromTx(account.id, transactions)
    val reconciledExpected = account.openingBalanceMinor + netTxDelta
    val isReconciled = reconciledExpected == account.currentBalanceMinor

    NeonGlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = if (account.currentBalanceMinor >= 0L) ElectricBlue else LossRed,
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
                    Text(account.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${AccountType.safeValueOf(account.accountType).arabicLabel} • ${FinancialScope.safeValueOf(account.scope).arabicLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    MoneyMath.formatMoney(account.currentBalanceMinor, account.currency),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (account.currentBalanceMinor >= 0L) ElectricBlue else LossRed
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isReconciled) ProfitGreen.copy(alpha = 0.12f) else LossRed.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Text(
                        text = if (isReconciled) "مطابق للقيود" else "فرق تسوية: ${MoneyMath.formatMoney(account.currentBalanceMinor - reconciledExpected)}",
                        color = if (isReconciled) ProfitGreen else LossRed,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onOpenStatement != null) {
                        TextButton(onClick = onOpenStatement) { Text("كشف الحساب") }
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "تعديل الحساب",
                            modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "حذف الحساب",
                            tint = LossRed,
                            modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AccountEditorDialog(
    defaultScope: FinancialScope,
    initial: FinancialAccount?,
    onSave: (FinancialAccount) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var accountType by remember { mutableStateOf(AccountType.safeValueOf(initial?.accountType)) }
    var scope by remember { mutableStateOf(if (initial != null) FinancialScope.safeValueOf(initial.scope) else defaultScope) }
    var currency by remember { mutableStateOf(initial?.currency ?: "EGP") }
    var balanceText by remember {
        mutableStateOf(
            if (initial != null) MoneyMath.formatMoneyPlain(initial.openingBalanceMinor).replace(",", "") else ""
        )
    }
    var bankName by remember { mutableStateOf(initial?.bankName ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة حساب / خزينة" else "تعديل بيانات الحساب") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الحساب / الخزينة *") },
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownSelectorField(
                    label = "نوع الحساب",
                    selectedText = accountType.arabicLabel,
                    options = AccountType.entries.map { it to it.arabicLabel },
                    onSelected = { accountType = it }
                )
                DropdownSelectorField(
                    label = "الذمة المالية",
                    selectedText = scope.arabicLabel,
                    options = FinancialScope.entries.map { it to it.arabicLabel },
                    onSelected = { scope = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { balanceText = it },
                        label = { Text("الرصيد الافتتاحي *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.uppercase() },
                        label = { Text("العملة") },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (accountType == AccountType.BANK) {
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("اسم البنك") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minor = MoneyMath.parseToMinor(balanceText.ifBlank { "0" })
                    if (name.isBlank() || minor == null) {
                        error = "يرجى إدخال اسم الحساب ومبلغ صحيح"
                    } else {
                        val deltaOpening = minor - (initial?.openingBalanceMinor ?: minor)
                        val adjustedCurrent = if (initial == null) minor else (initial.currentBalanceMinor + deltaOpening)
                        onSave(
                            FinancialAccount(
                                id = initial?.id ?: "",
                                name = name.trim(),
                                accountType = accountType.name,
                                scope = scope.name,
                                currency = currency.ifBlank { "EGP" },
                                openingBalanceMinor = minor,
                                currentBalanceMinor = adjustedCurrent,
                                bankName = bankName.ifBlank { null },
                                notes = notes.ifBlank { null }
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun InterAccountTransferDialog(
    accounts: List<FinancialAccount>,
    onConfirm: (TransactionRecord) -> Unit,
    onDismiss: () -> Unit
) {
    var fromAcc by remember { mutableStateOf(accounts.firstOrNull()) }
    var toAcc by remember { mutableStateOf(accounts.getOrNull(1) ?: accounts.firstOrNull()) }
    var txType by remember { mutableStateOf(TransactionType.INTERNAL_TRANSFER) }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val transferTypes = listOf(
        TransactionType.INTERNAL_TRANSFER,
        TransactionType.OWNER_CONTRIBUTION,
        TransactionType.OWNER_WITHDRAWAL
    )

    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحويل بين الحسابات / تمويل وسحب المالك") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "ملاحظة محاسبية: التحويلات وتمويلات المالك وسحوباته لا تُحسب كإيرادات أو مصروفات تشغيلية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricBlue
                )
                DropdownSelectorField(
                    label = "نوع الحركة",
                    selectedText = txType.arabicLabel,
                    options = transferTypes.map { it to it.arabicLabel },
                    onSelected = { txType = it }
                )
                DropdownSelectorField(
                    label = "من حساب",
                    selectedText = fromAcc?.name ?: "اختر الحساب",
                    options = accounts.map { it to "${it.name} (${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)})" },
                    onSelected = { fromAcc = it }
                )
                DropdownSelectorField(
                    label = "إلى حساب",
                    selectedText = toAcc?.name ?: "اختر الحساب",
                    options = accounts.map { it to "${it.name} (${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)})" },
                    onSelected = { toAcc = it }
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("البيان / السبب") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error.orEmpty(), color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val src = fromAcc
                    val dst = toAcc
                    val amt = MoneyMath.parseToMinor(amountText)
                    if (src == null || dst == null || src.id == dst.id) {
                        error = "اختر حسابين مختلفين للتحويل"
                    } else if (amt == null || amt <= 0L) {
                        error = "أدخل مبلغاً صحيحاً أكبر من الصفر"
                    } else {
                        onConfirm(
                            TransactionRecord(
                                txDateMillis = System.currentTimeMillis(),
                                scope = TxScope.INTER_ACCOUNT.name,
                                txType = txType.name,
                                category = txType.arabicLabel,
                                accountId = src.id,
                                accountName = src.name,
                                targetAccountId = dst.id,
                                targetAccountName = dst.name,
                                amountMinor = amt,
                                currency = src.currency,
                                exchangeRateScaled = MoneyMath.QTY_SCALE,
                                egpEquivalentMinor = amt,
                                paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                                description = description.ifBlank { "${txType.arabicLabel} من ${src.name} إلى ${dst.name}" },
                                status = TransactionStatus.POSTED.name
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Text("تنفيذ التحويل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun AccountStatementDialog(
    account: FinancialAccount,
    transactions: List<TransactionRecord>,
    onDismiss: () -> Unit
) {
    ClearImeOnDispose()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("كشف حساب: ${account.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("الرصيد الافتتاحي: ${MoneyMath.formatMoney(account.openingBalanceMinor, account.currency)}")
                Text(
                    "الرصيد الحالي: ${MoneyMath.formatMoney(account.currentBalanceMinor, account.currency)}",
                    fontWeight = FontWeight.Bold,
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (transactions.isEmpty()) {
                    Text("لا توجد حركات مسجلة على هذا الحساب بعد.", style = MaterialTheme.typography.bodySmall)
                } else {
                    transactions.take(30).forEach { tx ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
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
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}
