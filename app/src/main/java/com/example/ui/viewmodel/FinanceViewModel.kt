package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiFinancialAssistantService
import com.example.ai.AssistantCommandEngine
import com.example.ai.AssistantExecutionOutcome
import com.example.ai.ParsedVoiceTransaction
import com.example.ai.PendingAssistantAction
import com.example.core.MoneyMath
import com.example.data.model.AssetRecord
import com.example.data.model.AuditAction
import com.example.data.model.AuditLog
import com.example.data.model.CateringCosting
import com.example.data.model.ContactRecord
import com.example.data.model.ExportCosting
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.InventoryItem
import com.example.data.model.LiabilityCategory
import com.example.data.model.LiabilityRecord
import com.example.data.model.ProductionRun
import com.example.data.model.ProjectRecord
import com.example.data.model.RecipeRecord
import com.example.data.model.StockMovement
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.UserSettings
import com.example.data.repository.FinancialRepository
import com.example.data.sync.SyncStatusSummary
import com.example.domain.BackupExportService
import com.example.domain.BackupSnapshot
import com.example.domain.CombinedFinancialOverview
import com.example.domain.DebtPriorityItem
import com.example.domain.DebtRestructuringPlan
import com.example.domain.FinanceAlert
import com.example.domain.FinancialEngine
import com.example.domain.ProductionVarianceSummary
import com.example.domain.ProjectFinancialSummary
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DataLoadState<out T> {
    data object Loading : DataLoadState<Nothing>
    data class Ready<T>(val data: T) : DataLoadState<T>
    data class Error(val message: String) : DataLoadState<Nothing>
}

data class AiChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Immutable
data class FinanceDashboardBundle(
    val accounts: List<FinancialAccount> = emptyList(),
    val assets: List<AssetRecord> = emptyList(),
    val liabilities: List<LiabilityRecord> = emptyList(),
    val contacts: List<ContactRecord> = emptyList(),
    val projects: List<ProjectRecord> = emptyList(),
    val transactions: List<TransactionRecord> = emptyList(),
    val inventoryItems: List<InventoryItem> = emptyList(),
    val stockMovements: List<StockMovement> = emptyList(),
    val recipes: List<RecipeRecord> = emptyList(),
    val productionRuns: List<ProductionRun> = emptyList(),
    val cateringCostings: List<CateringCosting> = emptyList(),
    val exportCostings: List<ExportCosting> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val isCompletelyEmpty: Boolean = true,
    val overview: CombinedFinancialOverview = FinancialEngine.computeCombinedOverview(
        emptyList(), emptyList(), emptyList(), emptyList()
    ),
    val projectSummaries: List<ProjectFinancialSummary> = emptyList(),
    val prioritizedDebts: List<DebtPriorityItem> = emptyList(),
    val restructuringPlans: List<DebtRestructuringPlan> = emptyList(),
    val productionVariances: List<ProductionVarianceSummary> = emptyList(),
    val alerts: List<FinanceAlert> = emptyList()
)

private fun buildPrecomputedBundle(
    accounts: List<FinancialAccount>,
    assets: List<AssetRecord>,
    liabilities: List<LiabilityRecord>,
    contacts: List<ContactRecord>,
    projects: List<ProjectRecord>,
    transactions: List<TransactionRecord>,
    inventoryItems: List<InventoryItem>,
    stockMovements: List<StockMovement>,
    recipes: List<RecipeRecord>,
    productionRuns: List<ProductionRun>,
    cateringCostings: List<CateringCosting>,
    exportCostings: List<ExportCosting>,
    auditLogs: List<AuditLog>,
    settings: UserSettings
): FinanceDashboardBundle {
    val overview = FinancialEngine.computeCombinedOverview(accounts, assets, liabilities, transactions)
    val projectSummaries = FinancialEngine.computeProjectSummaries(projects, transactions)
    val prioritizedDebts = FinancialEngine.prioritizeDebts(liabilities)
    val expectedReceivables = projectSummaries.sumOf { it.remainingReceivableMinor } +
        contacts.filter { it.remainingBalanceMinor > 0L }.sumOf { it.remainingBalanceMinor }
    val restructuringPlans = FinancialEngine.generateRestructuringPlans(
        prioritizedDebts = prioritizedDebts,
        availableCashMinor = overview.totalCashAvailableMinor,
        expectedIncomingCollectionsMinor = expectedReceivables
    )
    val productionVariances = FinancialEngine.calculateProductionVariances(
        productionRuns, settings.wasteAlertPercentBps
    )
    val alerts = FinancialEngine.generateAlerts(
        accounts = accounts,
        liabilities = liabilities,
        projects = projects,
        transactions = transactions,
        inventoryItems = inventoryItems,
        productionRuns = productionRuns,
        contacts = contacts,
        settings = settings
    )
    val isCompletelyEmpty = accounts.isEmpty() && assets.isEmpty() && liabilities.isEmpty() &&
        transactions.isEmpty() && contacts.isEmpty() && projects.isEmpty()

    return FinanceDashboardBundle(
        accounts = accounts,
        assets = assets,
        liabilities = liabilities,
        contacts = contacts,
        projects = projects,
        transactions = transactions,
        inventoryItems = inventoryItems,
        stockMovements = stockMovements,
        recipes = recipes,
        productionRuns = productionRuns,
        cateringCostings = cateringCostings,
        exportCostings = exportCostings,
        auditLogs = auditLogs,
        settings = settings,
        isCompletelyEmpty = isCompletelyEmpty,
        overview = overview,
        projectSummaries = projectSummaries,
        prioritizedDebts = prioritizedDebts,
        restructuringPlans = restructuringPlans,
        productionVariances = productionVariances,
        alerts = alerts
    )
}

class FinanceViewModel(
    private val repository: FinancialRepository,
    private val currentUserId: String,
    private val aiService: AiFinancialAssistantService = AiFinancialAssistantService()
) : ViewModel() {

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiStreamingText = MutableStateFlow<String?>(null)
    val aiStreamingText: StateFlow<String?> = _aiStreamingText.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _isAiBusy = MutableStateFlow(false)
    val isAiBusy: StateFlow<Boolean> = _isAiBusy.asStateFlow()

    private val commandEngine = AssistantCommandEngine(repository, aiService)

    private val _pendingVoiceTx = MutableStateFlow<ParsedVoiceTransaction?>(null)
    val pendingVoiceTx: StateFlow<ParsedVoiceTransaction?> = _pendingVoiceTx.asStateFlow()

    private val _pendingAssistantAction = MutableStateFlow<PendingAssistantAction?>(null)
    val pendingAssistantAction: StateFlow<PendingAssistantAction?> = _pendingAssistantAction.asStateFlow()

    private val _lastSpokenReply = MutableStateFlow<String?>(null)
    val lastSpokenReply: StateFlow<String?> = _lastSpokenReply.asStateFlow()

    val syncStatus: StateFlow<SyncStatusSummary> = repository.observeSyncStatus(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = SyncStatusSummary()
        )

    init {
        viewModelScope.launch {
            syncStatus
                .map { it.isOnline }
                .distinctUntilChanged()
                .collect { online ->
                    if (online) {
                        repository.syncNow(currentUserId)
                    }
                }
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            repository.syncNow(currentUserId)
                .onSuccess { count ->
                    _feedbackMessage.value = if (count > 0) {
                        "تمت المزامنة السحابية لـ $count عملية بنجاح"
                    } else {
                        "جميع البيانات محدثة ومزامنة مع السحابة"
                    }
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "تعذر المزامنة حالياً؛ البيانات محفوظة محلياً"
                }
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreError(): Flow<T> = this.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        throw (firestoreError ?: error)
    }

    private val coreFlow = combine(
        repository.observeAccounts(currentUserId).unwrapFirestoreError(),
        repository.observeAssets(currentUserId).unwrapFirestoreError(),
        repository.observeLiabilities(currentUserId).unwrapFirestoreError(),
        repository.observeContacts(currentUserId).unwrapFirestoreError(),
        repository.observeProjects(currentUserId).unwrapFirestoreError()
    ) { acc, assets, liab, contacts, proj ->
        Tuple5(acc, assets, liab, contacts, proj)
    }

    private val opsFlow = combine(
        repository.observeTransactions(currentUserId).unwrapFirestoreError(),
        repository.observeInventoryItems(currentUserId).unwrapFirestoreError(),
        repository.observeStockMovements(currentUserId).unwrapFirestoreError(),
        repository.observeRecipes(currentUserId).unwrapFirestoreError(),
        repository.observeProductionRuns(currentUserId).unwrapFirestoreError()
    ) { tx, inv, mov, rec, prod ->
        Tuple5(tx, inv, mov, rec, prod)
    }

    private val metaFlow = combine(
        repository.observeCateringCostings(currentUserId).unwrapFirestoreError(),
        repository.observeExportCostings(currentUserId).unwrapFirestoreError(),
        repository.observeAuditLogs(currentUserId).unwrapFirestoreError(),
        repository.observeSettings(currentUserId).unwrapFirestoreError()
    ) { cat, exp, logs, settings ->
        Tuple4(cat, exp, logs, settings)
    }

    val state: StateFlow<DataLoadState<FinanceDashboardBundle>> = combine(
        coreFlow,
        opsFlow,
        metaFlow
    ) { core, ops, meta ->
        val bundle = buildPrecomputedBundle(
            accounts = core.a.sortedBy { it.name },
            assets = core.b.sortedByDescending { it.valuationDateMillis },
            liabilities = core.c.sortedBy { it.dueDateMillis },
            contacts = core.d.sortedBy { it.name },
            projects = core.e.sortedByDescending { it.startDateMillis },
            transactions = ops.a.sortedByDescending { it.txDateMillis },
            inventoryItems = ops.b.sortedBy { it.name },
            stockMovements = ops.c.sortedByDescending { it.movementDateMillis },
            recipes = ops.d.sortedBy { it.name },
            productionRuns = ops.e.sortedByDescending { it.runDateMillis },
            cateringCostings = meta.a.sortedBy { it.contractTitle },
            exportCostings = meta.b.sortedBy { it.shipmentName },
            auditLogs = meta.c.sortedByDescending { it.createdAt?.seconds ?: 0L },
            settings = meta.d
        )
        DataLoadState.Ready(bundle) as DataLoadState<FinanceDashboardBundle>
    }.flowOn(Dispatchers.Default).catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.e("FinanceVM", "Stream observation failed", root)
        emit(DataLoadState.Error(root.localizedMessage ?: "تعذر تحميل البيانات المالية من السحابة"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DataLoadState.Loading
    )

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun postMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    private fun launchMutation(successMsg: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            val res = block()
            res.onSuccess {
                _feedbackMessage.value = successMsg
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر إتمام العملية"
            }
        }
    }

    fun saveAccount(account: FinancialAccount) =
        launchMutation("تم حفظ الحساب المالي بنجاح") { repository.saveAccount(account) }

    fun deleteAccount(account: FinancialAccount) =
        launchMutation("تم حذف الحساب") {
            repository.deleteDocument("accounts", account.id, "Account", "حذف حساب: ${account.name}")
        }

    fun saveAsset(asset: AssetRecord) =
        launchMutation("تم حفظ الأصل في سجل الجرد") { repository.saveAsset(asset) }

    fun deleteAsset(asset: AssetRecord) =
        launchMutation("تم حذف الأصل") {
            repository.deleteDocument("assets", asset.id, "Asset", "حذف أصل: ${asset.name}")
        }

    fun saveLiability(liability: LiabilityRecord) =
        launchMutation("تم حفظ الالتزام المالي") { repository.saveLiability(liability) }

    fun deleteLiability(liability: LiabilityRecord) =
        launchMutation("تم حذف الالتزام") {
            repository.deleteDocument("liabilities", liability.id, "Liability", "حذف التزام: ${liability.title}")
        }

    fun recordLiabilityPayment(
        liability: LiabilityRecord,
        account: FinancialAccount,
        paymentMinor: Long,
        paymentMethod: String,
        notes: String?
    ) = launchMutation("تم تسجيل السداد وتحديث رصيد الحساب والالتزام") {
        repository.recordLiabilityPayment(liability, account, paymentMinor, paymentMethod, notes)
    }

    fun saveContact(contact: ContactRecord) =
        launchMutation("تم حفظ بيانات الجهة بنجاح") { repository.saveContact(contact) }

    fun deleteContact(contact: ContactRecord) =
        launchMutation("تم حذف الجهة") {
            repository.deleteDocument("contacts", contact.id, "Contact", "حذف جهة: ${contact.name}")
        }

    fun saveProject(project: ProjectRecord) =
        launchMutation("تم حفظ بيانات المشروع والعقد") { repository.saveProject(project) }

    fun deleteProject(project: ProjectRecord) =
        launchMutation("تم حذف المشروع") {
            repository.deleteDocument("projects", project.id, "Project", "حذف مشروع: ${project.name}")
        }

    fun recordTransaction(tx: TransactionRecord, existing: List<TransactionRecord>) =
        launchMutation("تم تسجيل المعاملة المالية وتحديث الأرصدة") {
            repository.recordTransaction(tx, existing)
        }

    fun deleteTransaction(tx: TransactionRecord) =
        launchMutation("تم حذف المعاملة وعكس أثرها على الأرصدة") {
            repository.deleteTransactionAndReverseBalance(tx)
        }

    fun saveInventoryItem(item: InventoryItem) =
        launchMutation("تم حفظ صنف المخزون") { repository.saveInventoryItem(item) }

    fun deleteInventoryItem(item: InventoryItem) =
        launchMutation("تم حذف الصنف") {
            repository.deleteDocument("inventoryItems", item.id, "InventoryItem", "حذف صنف: ${item.name}")
        }

    fun recordStockMovement(item: InventoryItem, movement: StockMovement) =
        launchMutation("تم تسجيل حركة المخزون وتحديث المتوسط المرجح") {
            repository.recordStockMovement(item, movement)
        }

    fun saveRecipe(recipe: RecipeRecord) =
        launchMutation("تم حفظ الوصفة وحساب التكلفة") { repository.saveRecipe(recipe) }

    fun duplicateRecipe(recipe: RecipeRecord) =
        launchMutation("تم نسخ الوصفة لإصدار جديد") {
            repository.saveRecipe(
                recipe.copy(
                    id = "",
                    name = "${recipe.name} (نسخة)",
                    revisionNumber = 1L
                )
            )
        }

    fun deleteRecipe(recipe: RecipeRecord) =
        launchMutation("تم حذف الوصفة") {
            repository.deleteDocument("recipes", recipe.id, "Recipe", "حذف وصفة: ${recipe.name}")
        }

    fun saveProductionRun(run: ProductionRun) =
        launchMutation("تم تسجيل تشغيل الإنتاج") { repository.saveProductionRun(run) }

    fun saveCateringCosting(costing: CateringCosting) =
        launchMutation("تم حفظ دراسة تكلفة عقد الإعاشة") { repository.saveCateringCosting(costing) }

    fun deleteCateringCosting(costing: CateringCosting) =
        launchMutation("تم حذف دراسة الإعاشة") {
            repository.deleteDocument("cateringCostings", costing.id, "CateringCosting", "حذف دراسة إعاشة: ${costing.contractTitle}")
        }

    fun saveExportCosting(exportCosting: ExportCosting) =
        launchMutation("تم حفظ دراسة تكلفة التصدير الزراعي") { repository.saveExportCosting(exportCosting) }

    fun deleteExportCosting(exportCosting: ExportCosting) =
        launchMutation("تم حذف دراسة التصدير") {
            repository.deleteDocument("exportCostings", exportCosting.id, "ExportCosting", "حذف دراسة تصدير: ${exportCosting.shipmentName}")
        }

    fun saveSettings(settings: UserSettings) =
        launchMutation("تم حفظ الإعدادات") { repository.saveSettings(settings) }

    fun exportBackupToUri(context: Context, uri: Uri, bundle: FinanceDashboardBundle) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val json = BackupExportService.buildBackupJson(
                    BackupSnapshot(
                        accounts = bundle.accounts,
                        assets = bundle.assets,
                        liabilities = bundle.liabilities,
                        contacts = bundle.contacts,
                        projects = bundle.projects,
                        transactions = bundle.transactions,
                        inventoryItems = bundle.inventoryItems,
                        recipes = bundle.recipes,
                        cateringCostings = bundle.cateringCostings,
                        exportCostings = bundle.exportCostings
                    )
                )
                BackupExportService.writeTextToUri(context, uri, json)
            }
            result.onSuccess {
                repository.logAudit(AuditAction.EXPORT, "SystemBackup", "json", "تصدير نسخة احتياطية كاملة JSON")
                _feedbackMessage.value = "تم حفظ النسخة الاحتياطية بنجاح"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "فشل حفظ النسخة الاحتياطية"
            }
        }
    }

    fun restoreBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val readRes = withContext(Dispatchers.IO) { BackupExportService.readTextFromUri(context, uri) }
            readRes.onSuccess { text ->
                try {
                    val snap = withContext(Dispatchers.Default) { BackupExportService.parseBackupJson(text) }
                    repository.restoreFromBackupPayload(
                        accounts = snap.accounts,
                        assets = snap.assets,
                        liabilities = snap.liabilities,
                        contacts = snap.contacts,
                        projects = snap.projects,
                        transactions = snap.transactions,
                        inventoryItems = snap.inventoryItems,
                        recipes = snap.recipes,
                        cateringCostings = snap.cateringCostings,
                        exportCostings = snap.exportCostings
                    ).onSuccess { count ->
                        _feedbackMessage.value = "تمت استعادة $count سجل بنجاح"
                    }.onFailure { err ->
                        _feedbackMessage.value = err.localizedMessage ?: "تعذر استعادة النسخة"
                    }
                } catch (e: Exception) {
                    _feedbackMessage.value = "ملف النسخة الاحتياطية غير صالح: ${e.localizedMessage}"
                }
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "تعذر قراءة الملف"
            }
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri, transactions: List<TransactionRecord>) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val csv = BackupExportService.buildTransactionsCsv(transactions)
                BackupExportService.writeTextToUri(context, uri, csv)
            }
            res.onSuccess {
                repository.logAudit(AuditAction.EXPORT, "CSV", "transactions", "تصدير ${transactions.size} معاملة إلى Excel CSV")
                _feedbackMessage.value = "تم تصدير ملف Excel (CSV) بنجاح"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "تعذر تصدير ملف CSV"
            }
        }
    }

    fun exportPdfReportToUri(context: Context, uri: Uri, title: String, lines: List<String>) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                BackupExportService.generateFinancialReportPdf(context, uri, title, lines)
            }
            res.onSuccess {
                repository.logAudit(AuditAction.EXPORT, "PDF", title, "تصدير تقرير PDF: $title")
                _feedbackMessage.value = "تم حفظ تقرير PDF بنجاح"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "تعذر إنشاء تقرير PDF"
            }
        }
    }

    // --- Smart Financial Assistant Command Execution Layer ---
    fun executeAssistantPrompt(prompt: String, speakReply: Boolean = false) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || _isAiBusy.value) return

        val userMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            fromUser = true,
            text = trimmed
        )
        _aiMessages.update { it + userMsg }
        _aiError.value = null
        _isAiBusy.value = true
        _aiStreamingText.value = null

        viewModelScope.launch {
            try {
                when (
                    val outcome = commandEngine.processPrompt(
                        prompt = trimmed,
                        pendingAction = _pendingAssistantAction.value,
                        isOnline = syncStatus.value.isOnline
                    )
                ) {
                    is AssistantExecutionOutcome.Reply -> {
                        if (outcome.pendingAction != null) {
                            _pendingAssistantAction.value = outcome.pendingAction
                        } else if (outcome.actionSucceeded || trimmed in setOf("إلغاء", "الغاء", "تراجع", "لا", "ارفض")) {
                            _pendingAssistantAction.value = null
                        }
                        appendAssistantReply(outcome.text, speakReply)
                    }

                    is AssistantExecutionOutcome.NeedsGeminiStream -> {
                        var finalText = ""
                        aiService.streamFinancialAnswer(outcome.question, outcome.context).collect { partial ->
                            finalText = partial
                            _aiStreamingText.value = partial
                        }
                        appendAssistantReply(finalText, speakReply)
                    }

                    is AssistantExecutionOutcome.Unauthorized -> {
                        _aiError.value = outcome.message
                    }

                    is AssistantExecutionOutcome.Error -> {
                        _aiError.value = outcome.message
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("FinanceVM", "AI request timed out", e)
                _aiError.value = "انتهت مهلة الاتصال بالمساعد الذكي (60 ثانية). يمكنك تنفيذ الأوامر المباشرة دون إنترنت."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FinanceVM", "Assistant execution failed", e)
                _aiError.value = e.localizedMessage ?: "تعذر تنفيذ الأمر المالي حالياً."
            } finally {
                _aiStreamingText.value = null
                _isAiBusy.value = false
            }
        }
    }

    fun updatePendingLiabilityDetails(
        title: String,
        creditorName: String,
        scope: FinancialScope
    ) {
        val current = _pendingAssistantAction.value as? PendingAssistantAction.CreateLiability ?: return
        val cleanTitle = title.trim()
        val cleanCreditor = creditorName.trim()
        val updatedCategory = if (scope == FinancialScope.PERSONAL && current.category == LiabilityCategory.COMPANY_DEBT) {
            LiabilityCategory.PERSONAL_DEBT
        } else if (scope == FinancialScope.COMPANY && current.category == LiabilityCategory.PERSONAL_DEBT) {
            LiabilityCategory.COMPANY_DEBT
        } else {
            current.category
        }
        _pendingAssistantAction.value = current.copy(
            title = cleanTitle,
            creditorName = cleanCreditor,
            scope = scope,
            category = updatedCategory,
            scopeExplicit = true,
            needsMissingDetails = cleanTitle.isBlank() || cleanCreditor.isBlank()
        )
    }

    fun confirmPendingAssistantAction(
        speakReply: Boolean = false,
        overridePending: PendingAssistantAction? = null
    ) {
        val pending = overridePending ?: _pendingAssistantAction.value ?: return
        if (_isAiBusy.value) return
        _pendingAssistantAction.value = pending
        _isAiBusy.value = true
        _aiError.value = null

        viewModelScope.launch {
            try {
                when (val outcome = commandEngine.confirmPendingAction(pending)) {
                    is AssistantExecutionOutcome.Reply -> {
                        if (outcome.actionSucceeded) {
                            _pendingAssistantAction.value = null
                            _feedbackMessage.value = "تم تنفيذ العملية وحفظها في قاعدة البيانات"
                        } else {
                            _pendingAssistantAction.value = outcome.pendingAction
                        }
                        appendAssistantReply(outcome.text, speakReply)
                    }
                    is AssistantExecutionOutcome.Unauthorized -> {
                        _aiError.value = outcome.message
                    }
                    is AssistantExecutionOutcome.Error -> {
                        _aiError.value = outcome.message
                    }
                    is AssistantExecutionOutcome.NeedsGeminiStream -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiError.value = e.localizedMessage ?: "فشل تنفيذ العملية المعلّقة في قاعدة البيانات."
            } finally {
                _isAiBusy.value = false
            }
        }
    }

    fun cancelPendingAssistantAction() {
        val pending = _pendingAssistantAction.value ?: return
        _pendingAssistantAction.value = null
        appendAssistantReply("تم إلغاء (${pending.summaryTitle}) دون أي تغيير في قاعدة البيانات.", speakReply = false)
    }

    fun clearAssistantChat() {
        _aiMessages.value = emptyList()
        _aiError.value = null
        _pendingAssistantAction.value = null
        _aiStreamingText.value = null
    }

    private fun appendAssistantReply(text: String, speakReply: Boolean) {
        _aiMessages.update {
            it + AiChatMessage(
                id = "a_${System.currentTimeMillis()}_${it.size}",
                fromUser = false,
                text = text
            )
        }
        if (speakReply) {
            _lastSpokenReply.value = text
        }
    }

    fun askAiAssistant(question: String, @Suppress("UNUSED_PARAMETER") bundle: FinanceDashboardBundle, speakReply: Boolean = false) {
        executeAssistantPrompt(question, speakReply)
    }

    fun dismissPendingVoiceTx() {
        _pendingVoiceTx.value = null
    }

    fun confirmPendingVoiceTx(
        parsed: ParsedVoiceTransaction,
        selectedAccount: FinancialAccount,
        selectedProject: ProjectRecord?,
        existingTransactions: List<TransactionRecord>
    ) {
        val tx = TransactionRecord(
            txDateMillis = System.currentTimeMillis(),
            scope = parsed.scope,
            txType = parsed.txType,
            category = parsed.category,
            accountId = selectedAccount.id,
            accountName = selectedAccount.name,
            projectId = selectedProject?.id,
            projectName = selectedProject?.name,
            amountMinor = parsed.amountMinor,
            currency = selectedAccount.currency,
            exchangeRateScaled = MoneyMath.QTY_SCALE,
            egpEquivalentMinor = parsed.amountMinor,
            paymentMethod = parsed.paymentMethod,
            description = parsed.description,
            status = TransactionStatus.POSTED.name,
            notes = "أُنشئت عبر المساعد الصوتي الذكي بعد تأكيد المالك"
        )
        _pendingVoiceTx.value = null
        recordTransaction(tx, existingTransactions)
    }

    fun clearSpokenReply() {
        _lastSpokenReply.value = null
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
    private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
}
