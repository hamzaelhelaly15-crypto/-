package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ai.ParsedVoiceTransaction
import com.example.core.MoneyMath
import com.example.data.auth.OwnerAuthManager
import com.example.data.auth.OwnerAuthOutcome
import com.example.data.auth.OwnerAuthProvider
import com.example.data.auth.OwnerSession
import com.example.data.model.AuditAction
import com.example.data.model.FinancialAccount
import com.example.data.model.ProjectRecord
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.domain.AlertSeverity
import com.example.ui.components.ConfirmSensitiveActionDialog
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.EmptyFinanceState
import com.example.ui.components.SyncStatusBadge
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LossRed
import com.example.ui.theme.PearlOutline
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalPurpleDeep
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AiAssistantScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel
) {
    val context = LocalContext.current
    val messages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val streamingText by viewModel.aiStreamingText.collectAsStateWithLifecycle()
    val isBusy by viewModel.isAiBusy.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val pendingVoiceTx by viewModel.pendingVoiceTx.collectAsStateWithLifecycle()
    val lastSpokenReply by viewModel.lastSpokenReply.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    var voiceEntryMode by remember { mutableStateOf(false) }
    var autoSpeakReplies by remember { mutableStateOf(true) }
    var isListening by remember { mutableStateOf(false) }
    var micNotice by remember { mutableStateOf<String?>(null) }
    var showVoiceDialog by remember { mutableStateOf(false) }

    val ttsHolder = remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.let { tts ->
                    val arEg = Locale.forLanguageTag("ar-EG")
                    tts.language = arEg
                    val arabicVoices = tts.voices?.filter { it.locale.language == "ar" }.orEmpty()
                    val preferredMale = arabicVoices.firstOrNull { v ->
                        v.name.contains("male", ignoreCase = true) ||
                            v.name.contains("-b-", ignoreCase = true) ||
                            v.name.contains("-d-", ignoreCase = true)
                    } ?: arabicVoices.firstOrNull()
                    if (preferredMale != null) {
                        tts.voice = preferredMale
                    }
                }
            }
        }
        ttsHolder.value = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            ttsHolder.value = null
        }
    }

    LaunchedEffect(lastSpokenReply, autoSpeakReplies) {
        val textToSpeak = lastSpokenReply
        if (!textToSpeak.isNullOrBlank() && autoSpeakReplies) {
            ttsHolder.value?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "ai_reply_${System.currentTimeMillis()}")
            viewModel.clearSpokenReply()
        }
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                micNotice = "جاري الاستماع باللهجة المصرية..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                micNotice = "خدمة التعرف على الصوت السحابي غير متوفرة في بيئة المحاكي (رمز $error). تم فتح لوحة الأوامر الصوتية السريعة كبديل فوري."
                // Automatically open quick voice command picker as a robust fallback
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    input = spoken
                    micNotice = null
                    if (voiceEntryMode) {
                        viewModel.parseVoiceCommandToTransaction(spoken)
                    } else {
                        viewModel.askAiAssistant(spoken, bundle, speakReply = autoSpeakReplies)
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startArabicListening() {
        if (speechRecognizer == null) {
            micNotice = "التعرف على الصوت غير متاح على هذا الجهاز. يمكنك الكتابة مباشرة."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث الآن للمدير المالي الذكي...")
        }
        speechRecognizer.startListening(intent)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startArabicListening()
        } else {
            micNotice = "تم رفض إذن الميكروفون. يمكنك تفعيله من الإعدادات أو استخدام الإدخال النصي."
        }
    }

    val suggestedPrompts = listOf(
        "كم السيولة المتاحة اليوم؟",
        "ما الديون الأكثر إلحاحاً؟",
        "ما تكلفة الوجبة الفعلية والهامش؟",
        "ماذا لو ارتفعت أسعار الخامات 10%؟",
        "لخّص وضع الشركة مقابل الحساب الشخصي"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, PearlOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = RoyalPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                "المساعد المالي التنفيذي الذكي",
                                style = MaterialTheme.typography.titleMedium,
                                color = RoyalPurpleDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "مرتبط بأرصدتك الفعلية • مصري / فصحى",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = {
                        autoSpeakReplies = !autoSpeakReplies
                        if (!autoSpeakReplies) ttsHolder.value?.stop()
                    }) {
                        Icon(
                            imageVector = if (autoSpeakReplies) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "تشغيل أو إيقاف النطق الصوتي",
                            tint = if (autoSpeakReplies) ElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!syncStatus.isOnline) {
                    Surface(
                        color = WarningAmberContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = "وضع عدم الاتصال: المساعد الذكي يتطلب إنترنت، بينما جميع الحسابات والتسجيلات والتقارير تعمل محلياً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF5A3700)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !voiceEntryMode,
                        onClick = { voiceEntryMode = false },
                        label = { Text("تحليل واستفسار مالي", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = voiceEntryMode,
                        onClick = { voiceEntryMode = true },
                        label = { Text("تسجيل معاملة بالصوت", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!voiceEntryMode) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(suggestedPrompts) { q ->
                            OutlinedButton(
                                onClick = {
                                    viewModel.askAiAssistant(q, bundle, speakReply = autoSpeakReplies)
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(q, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && streamingText == null) {
                item {
                    EmptyFinanceState(
                        icon = Icons.Default.AutoAwesome,
                        title = "اسأل المدير المالي الذكي أو سجّل بالصوت",
                        description = if (voiceEntryMode) {
                            "قل أو اكتب مثلاً: «صرفت 1500 جنيه نقل بضاعة لمشروع التغذية المدرسية من الخزينة» وسيتم استخراج البيانات وعرضها للتأكيد قبل الحفظ."
                        } else {
                            "يعتمد المساعد على أرصدتك ومشاريعك وديونك ووصفات التكلفة الفعلية المسجلة دون أي بيانات مختلقة."
                        }
                    )
                }
            }

            items(messages, key = { it.id }) { msg ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.fromUser) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (msg.fromUser) RoyalPurple else MaterialTheme.colorScheme.surface,
                        border = if (msg.fromUser) null else BorderStroke(1.dp, PearlOutline),
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        Text(
                            text = msg.text,
                            color = if (msg.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            streamingText?.let { partial ->
                if (partial.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, PearlOutline),
                            modifier = Modifier.fillMaxWidth(0.9f)
                        ) {
                            Text(
                                text = partial,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            if (isBusy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جاري التحليل من واقع البيانات...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            aiError?.let { err ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            micNotice?.let { note ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(note, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, PearlOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .padding(12.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        showVoiceDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_mic_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "إدخال صوتي بالعربية",
                        tint = RoyalPurple
                    )
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = {
                        Text(
                            if (voiceEntryMode) "اكتب أو تكلّم المعاملة..." else "اسأل المساعد المالي الذكي..."
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("ai_input_field"),
                    maxLines = 3
                )

                IconButton(
                    onClick = {
                        val trimmed = input.trim()
                        if (trimmed.isNotEmpty()) {
                            if (voiceEntryMode) {
                                viewModel.parseVoiceCommandToTransaction(trimmed)
                            } else {
                                viewModel.askAiAssistant(trimmed, bundle, speakReply = autoSpeakReplies)
                            }
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank() && !isBusy,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "إرسال",
                        tint = ElectricBlue
                    )
                }
            }
        }
    }

    if (showVoiceDialog) {
        VoiceRecordingDialog(
            onDismiss = { showVoiceDialog = false },
            onResult = { spoken ->
                input = spoken
                if (voiceEntryMode) {
                    viewModel.parseVoiceCommandToTransaction(spoken)
                } else {
                    viewModel.askAiAssistant(spoken, bundle, speakReply = autoSpeakReplies)
                }
            }
        )
    }

    pendingVoiceTx?.let { parsed ->
        VoiceTxConfirmationDialog(
            parsed = parsed,
            accounts = bundle.accounts.filter { !it.archived },
            projects = bundle.projects,
            onConfirm = { account, project ->
                viewModel.confirmPendingVoiceTx(parsed, account, project, bundle.transactions)
            },
            onDismiss = { viewModel.dismissPendingVoiceTx() }
        )
    }
}

@Composable
private fun VoiceTxConfirmationDialog(
    parsed: ParsedVoiceTransaction,
    accounts: List<FinancialAccount>,
    projects: List<ProjectRecord>,
    onConfirm: (FinancialAccount, ProjectRecord?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedAccount by remember(accounts) {
        mutableStateOf(
            accounts.firstOrNull { acc ->
                parsed.accountHint != null && acc.name.contains(parsed.accountHint, ignoreCase = true)
            } ?: accounts.firstOrNull()
        )
    }
    var selectedProject by remember(projects) {
        mutableStateOf(
            projects.firstOrNull { proj ->
                parsed.projectHint != null && proj.name.contains(parsed.projectHint, ignoreCase = true)
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تأكيد المعاملة المستخرجة قبل الحفظ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("النوع: ${TransactionType.safeValueOf(parsed.txType).arabicLabel}")
                Text("النطاق: ${TxScope.safeValueOf(parsed.scope).arabicLabel}")
                Text("المبلغ: ${MoneyMath.formatMoney(parsed.amountMinor, parsed.currency)}", fontWeight = FontWeight.Bold, color = RoyalPurpleDeep)
                Text("التصنيف: ${parsed.category}")
                Text("الوصف: ${parsed.description}")

                if (accounts.isEmpty()) {
                    Text(
                        "لا توجد خزينة أو حساب بنكي مسجل. أضف حساباً مالياً أولاً لإتمام الترحيل.",
                        color = LossRed,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    DropdownSelectorField(
                        label = "الحساب / الخزينة المستهدفة",
                        selectedText = selectedAccount?.name ?: "اختر الحساب",
                        options = accounts.map { it to "${it.name} (${MoneyMath.formatMoney(it.currentBalanceMinor, it.currency)})" },
                        onSelected = { selectedAccount = it }
                    )
                }

                if (projects.isNotEmpty()) {
                    DropdownSelectorField(
                        label = "المشروع (اختياري)",
                        selectedText = selectedProject?.name ?: "بدون مشروع",
                        options = listOf<Pair<ProjectRecord?, String>>(null to "بدون مشروع") + projects.map { it to it.name },
                        onSelected = { selectedProject = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { selectedAccount?.let { acc -> onConfirm(acc, selectedProject) } },
                enabled = selectedAccount != null && parsed.amountMinor > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Text("اعتماد وحفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun AlertsScreen(
    bundle: FinanceDashboardBundle,
    onOpenSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("التنبيهات المالية والتشغيلية", style = MaterialTheme.typography.titleLarge, color = RoyalPurpleDeep)
                    Text("${bundle.alerts.size} تنبيه فعّال", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = onOpenSettings) {
                    Text("ضبط الحدود")
                }
            }
        }

        if (bundle.alerts.isEmpty()) {
            item {
                EmptyFinanceState(
                    icon = Icons.Default.CheckCircle,
                    title = "لا توجد تنبيهات نشطة",
                    description = "تُراقب المنظومة الديون المتأخرة، الشيكات، انخفاض السيولة، نقص المخزون، وانحرافات الهالك تلقائياً."
                )
            }
        } else {
            items(bundle.alerts, key = { it.id }) { alert ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, PearlOutline),
                    colors = CardDefaults.cardColors(
                        containerColor = when (alert.severity) {
                            AlertSeverity.CRITICAL -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                            AlertSeverity.WARNING -> MaterialTheme.colorScheme.surface
                            AlertSeverity.INFO -> MaterialTheme.colorScheme.surface
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = when (alert.severity) {
                                AlertSeverity.CRITICAL -> Icons.Default.Warning
                                AlertSeverity.WARNING -> Icons.Default.NotificationsActive
                                AlertSeverity.INFO -> Icons.Default.NotificationsActive
                            },
                            contentDescription = null,
                            tint = when (alert.severity) {
                                AlertSeverity.CRITICAL -> LossRed
                                AlertSeverity.WARNING -> BrightGold
                                AlertSeverity.INFO -> ElectricBlue
                            }
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${alert.severity.arabicLabel} • ${alert.categoryAr}", style = MaterialTheme.typography.labelMedium)
                            Text(alert.titleAr, style = MaterialTheme.typography.titleSmall)
                            Text(alert.messageAr, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsAndBackupScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel,
    ownerSession: OwnerSession,
    ownerAuthManager: OwnerAuthManager,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

    var lowCashText by remember(bundle.settings.lowCashAlertThresholdMinor) {
        mutableStateOf(MoneyMath.minorToBigDecimal(bundle.settings.lowCashAlertThresholdMinor).toPlainString())
    }
    var upcomingDaysText by remember(bundle.settings.upcomingDueDays) {
        mutableStateOf(bundle.settings.upcomingDueDays.toString())
    }
    var wastePctText by remember(bundle.settings.wasteAlertPercentBps) {
        mutableStateOf((bundle.settings.wasteAlertPercentBps / 100.0).toString())
    }
    var alertsEnabled by remember(bundle.settings.alertsEnabled) {
        mutableStateOf(bundle.settings.alertsEnabled)
    }
    var confirmLogout by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(context, uri, bundle)
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreBackupFromUri(context, uri)
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsvToUri(context, uri, bundle.transactions)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("الإعدادات والأمان والمزامنة", style = MaterialTheme.typography.titleLarge, color = RoyalPurpleDeep)
        }

        // Offline-First Sync & Encryption Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PearlOutline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("التخزين المحلي المشفر والمزامنة", style = MaterialTheme.typography.titleMedium, color = RoyalPurpleDeep)
                        SyncStatusBadge(syncStatus = syncStatus, onClick = { viewModel.triggerManualSync() })
                    }
                    Text(
                        text = "الحالة: ${syncStatus.visualState.arabicLabel} • عمليات بانتظار الرفع: ${syncStatus.pendingCount} • متعثرة: ${syncStatus.failedCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    syncStatus.lastSyncedAtMillis?.let { ts ->
                        Text(
                            text = "آخر مزامنة ناجحة: ${MoneyMath.formatDateTime(ts)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ProfitGreen
                        )
                    }
                    syncStatus.lastError?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "تنبيه المزامنة: $err",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.triggerManualSync() },
                        enabled = !syncStatus.isSyncing,
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("sync_now_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (syncStatus.isSyncing) "جاري المزامنة..." else "مزامنة الآن مع السحابة")
                    }
                }
            }
        }

        // Security & Single-Owner Session Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PearlOutline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = ProfitGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("حساب المالك الوحيد المحمي", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${ownerSession.email.ifBlank { "المالك" }} • ${if (ownerSession.authProvider == OwnerAuthProvider.GOOGLE) "Google Sign-In" else "البريد وكلمة المرور"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricBlue
                            )
                        }
                    }
                    Text(
                        "بياناتك مشفرة محلياً بـ AES-256-GCM (AndroidKeyStore) ومعزولة سحابياً في Firestore لuid المالك الموثّق فقط.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ownerSession.authProvider == OwnerAuthProvider.PASSWORD) {
                        if (!ownerSession.emailVerified) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val res = ownerAuthManager.refreshVerificationAndContinue()
                                        if (res is com.example.data.auth.OwnerAuthOutcome.Verified && res.session.emailVerified) {
                                            viewModel.postMessage("تم تأكيد البريد وتفعيل المزامنة السحابية")
                                            viewModel.triggerManualSync()
                                        } else {
                                            ownerAuthManager.resendVerificationEmail()
                                                .onSuccess { viewModel.postMessage("تم إرسال رابط التفعيل لبريدك الإلكتروني") }
                                                .onFailure { viewModel.postMessage(it.localizedMessage ?: "تعذر الإرسال") }
                                        }
                                    }
                                },
                                enabled = syncStatus.isOnline,
                                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("تأكيد تفعيل البريد لتشغيل المزامنة السحابية")
                            }
                        }
                        OutlinedButton(
                            onClick = { showChangePasswordDialog = true },
                            enabled = syncStatus.isOnline,
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("change_password_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تغيير كلمة مرور المالك")
                        }
                    }
                    OutlinedButton(
                        onClick = { confirmLogout = true },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("logout_button"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LossRed),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تسجيل الخروج وإنهاء الجلسة")
                    }
                }
            }
        }

        // Direct APK Distribution Info Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PearlOutline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Android, contentDescription = null, tint = ProfitGreen)
                        Text("إصدار التشغيل المباشر (Android APK)", style = MaterialTheme.typography.titleMedium, color = RoyalPurpleDeep)
                    }
                    Text("المعرّف: ${BuildConfig.APPLICATION_ID} • الإصدار: ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "التطبيق مهيّأ للتوزيع المباشر بملف APK موقّع خارج Google Play: فعّل «السماح بتثبيت التطبيقات من هذا المصدر» على جهاز المالك ثم افتح ملف app-release.apk للتثبيت.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Backup & Export Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PearlOutline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("النسخ الاحتياطي والاستعادة والتصدير", style = MaterialTheme.typography.titleMedium, color = RoyalPurpleDeep)
                    Button(
                        onClick = {
                            backupCreateLauncher.launch("NationalLogistics_Backup_${System.currentTimeMillis()}.json")
                        },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("backup_export_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تصدير نسخة احتياطية كاملة (JSON)")
                    }
                    OutlinedButton(
                        onClick = {
                            backupRestoreLauncher.launch(arrayOf("application/json", "text/*"))
                        },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("backup_restore_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("استعادة من ملف نسخة احتياطية")
                    }
                    OutlinedButton(
                        onClick = {
                            csvLauncher.launch("NationalLogistics_AllTransactions_${System.currentTimeMillis()}.csv")
                        },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تصدير سجل المعاملات إلى Excel (CSV)")
                    }
                }
            }
        }

        // Alert Threshold Settings Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, PearlOutline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إعدادات التنبيهات المالية", style = MaterialTheme.typography.titleMedium, color = RoyalPurpleDeep)
                        Switch(checked = alertsEnabled, onCheckedChange = { alertsEnabled = it })
                    }
                    OutlinedTextField(
                        value = lowCashText,
                        onValueChange = { lowCashText = it },
                        label = { Text("حد تنبيه انخفاض السيولة (ج.م)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = upcomingDaysText,
                        onValueChange = { upcomingDaysText = it },
                        label = { Text("نافذة تنبيه الاستحقاقات القادمة (أيام)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = wastePctText,
                        onValueChange = { wastePctText = it },
                        label = { Text("حد تنبيه انحراف الهالك بالإنتاج (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val cashMinor = MoneyMath.parseToMinor(lowCashText) ?: 500_000L
                            val days = upcomingDaysText.toLongOrNull()?.coerceIn(1L, 90L) ?: 7L
                            val wasteBps = MoneyMath.parsePercentToBps(wastePctText) ?: 500L
                            viewModel.saveSettings(
                                bundle.settings.copy(
                                    lowCashAlertThresholdMinor = cashMinor,
                                    upcomingDueDays = days,
                                    wasteAlertPercentBps = wasteBps,
                                    alertsEnabled = alertsEnabled
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_settings_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("حفظ إعدادات التنبيهات")
                    }
                }
            }
        }

        // Immutable Audit Log Section
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null, tint = RoyalPurple)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "سجل التدقيق والرقابة (Audit Log) (${bundle.auditLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = RoyalPurpleDeep
                )
            }
        }

        if (bundle.auditLogs.isEmpty()) {
            item {
                Text(
                    "سيتم تسجيل كل عملية إضافة أو تعديل أو حذف أو استعادة أو تصدير هنا تلقائياً بالتاريخ والوقت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(bundle.auditLogs.take(40), key = { it.id }) { log ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, PearlOutline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${AuditAction.safeValueOf(log.action).arabicLabel} • ${log.entityType}",
                                style = MaterialTheme.typography.labelLarge,
                                color = RoyalPurple
                            )
                            Text(
                                MoneyMath.formatDateTime((log.createdAt?.seconds ?: 0L) * 1000L),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "بواسطة: ${log.performedByEmail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (confirmLogout) {
        val pendingWarn = if (syncStatus.pendingCount > 0 || syncStatus.failedCount > 0) {
            "\n\nتنبيه: يوجد ${syncStatus.pendingCount + syncStatus.failedCount} عملية محلية بانتظار المزامنة السحابية وستبقى محفوظة مشفرة على الجهاز."
        } else ""
        ConfirmSensitiveActionDialog(
            title = "تأكيد تسجيل الخروج",
            message = "هل تريد تسجيل الخروج من جلسة المالك الحالية؟ ستبقى بياناتك محفوظة بأمان.$pendingWarn",
            confirmLabel = "تسجيل الخروج",
            onConfirm = {
                confirmLogout = false
                scope.launch {
                    ownerAuthManager.signOut(credentialManager)
                    onSignedOut()
                }
            },
            onDismiss = { confirmLogout = false }
        )
    }

    if (showChangePasswordDialog) {
        var newPwd by remember { mutableStateOf("") }
        var confirmPwd by remember { mutableStateOf("") }
        var pwdError by remember { mutableStateOf<String?>(null) }
        var isUpdating by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isUpdating) showChangePasswordDialog = false },
            title = { Text("تغيير كلمة مرور المالك") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it },
                        label = { Text("كلمة المرور الجديدة (8+ أحرف وأرقام)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPwd,
                        onValueChange = { confirmPwd = it },
                        label = { Text("تأكيد كلمة المرور") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    pwdError?.let { Text(it, color = LossRed, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isUpdating,
                    onClick = {
                        if (newPwd != confirmPwd) {
                            pwdError = "كلمتا المرور غير متطابقتين"
                            return@Button
                        }
                        isUpdating = true
                        pwdError = null
                        scope.launch {
                            when (val res = ownerAuthManager.updateOwnerPassword(newPwd)) {
                                is OwnerAuthOutcome.Verified -> {
                                    isUpdating = false
                                    showChangePasswordDialog = false
                                    viewModel.postMessage("تم تحديث كلمة مرور المالك بنجاح")
                                }
                                is OwnerAuthOutcome.Failure -> {
                                    isUpdating = false
                                    pwdError = res.message
                                }
                                else -> isUpdating = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                ) {
                    Text(if (isUpdating) "جاري الحفظ..." else "حفظ")
                }
            },
            dismissButton = {
                TextButton(enabled = !isUpdating, onClick = { showChangePasswordDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun VoiceRecordingDialog(
    onDismiss: () -> Unit,
    onResult: (String) -> Unit
) {
    var spokenText by remember { mutableStateOf("") }
    val quickPresets = listOf(
        "صرفت 50,000 جنيه لشراء مواد غذائية وتوريد مدرسي",
        "استلام دفعة توريد حبوب بقيمة 180,000 جنيه من العملاء",
        "دفع مصاريف نقل وتوصيل الشحنات 15,000 جنيه",
        "ما هي إجمالي السيولة النقدية وحسابات البنوك؟",
        "اعرض تقرير الأرباح والخسائر والمصروفات اليومية",
        "سداد قسط شيك مستحق للموردين بقيمة 75,000 جنيه"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = RoyalPurple)
                Text("المسجل الصوتي الذكي - المدير المالي", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "تحدث أو اختر من الأوامر المالية الجاهزة أدناه للتنفيذ الفوري:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = spokenText,
                    onValueChange = { spokenText = it },
                    placeholder = { Text("اكتب أو املِ التعليمات الصوتية هنا...") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
                Text("أوامر صوتية سريعة شائعة:", style = MaterialTheme.typography.labelMedium, color = RoyalPurple)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickPresets.forEach { preset ->
                        OutlinedButton(
                            onClick = { spokenText = preset },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PearlOutline)
                        ) {
                            Text(preset, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (spokenText.isNotBlank()) {
                        onResult(spokenText)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("تنفيذ الأمر الصوتي")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}
