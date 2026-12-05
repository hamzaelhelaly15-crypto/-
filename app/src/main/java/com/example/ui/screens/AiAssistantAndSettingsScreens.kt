package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipDescription
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import com.example.ai.OwnerReportRelation
import com.example.ai.ParsedVoiceTransaction
import com.example.ai.PendingAssistantAction
import com.example.ai.ReportAnalysisResult
import com.example.ai.ReportAnalyzerEngine
import com.example.ai.ReportExtractedEntry
import com.example.core.MoneyMath
import com.example.data.auth.OwnerAuthManager
import com.example.data.auth.OwnerAuthOutcome
import com.example.data.auth.OwnerAuthProvider
import com.example.data.auth.OwnerSession
import com.example.data.model.AuditAction
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialScope
import com.example.data.model.LiabilityCategory
import com.example.data.model.ProjectRecord
import com.example.data.model.SettlementStatementRecord
import com.example.data.model.TransactionType
import com.example.data.model.TxScope
import com.example.domain.AlertSeverity
import com.example.domain.BackupExportService
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.mutableFloatStateOf
import com.example.ui.components.ConfirmSensitiveActionDialog
import com.example.ui.components.ClearImeOnDispose
import com.example.ui.components.DropdownSelectorField
import com.example.ui.components.rememberSafeImeAction
import com.example.ui.components.EmptyFinanceState
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonIconBadge
import com.example.ui.components.SyncStatusBadge
import com.example.ui.components.neonOutwardPop
import com.example.ui.theme.BrightGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FinanceDimens
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedContainer
import com.example.ui.theme.NeonGlassSurface
import com.example.ui.theme.NeonOutline
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.OnWarningAmberContainer
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.FinanceDashboardBundle
import com.example.ui.viewmodel.FinanceViewModel
import kotlinx.coroutines.launch
import java.util.Locale

private data class QuickCommandTile(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val icon: ImageVector,
    val tint: Color,
    val autoExecute: Boolean = true
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AiAssistantScreen(
    bundle: FinanceDashboardBundle,
    viewModel: FinanceViewModel,
    autoStartMic: Boolean = false,
    onAutoMicConsumed: () -> Unit = {},
    onOpenFilteredTransactions: () -> Unit = {}
) {
    val context = LocalContext.current
    val messages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val streamingText by viewModel.aiStreamingText.collectAsStateWithLifecycle()
    val isBusy by viewModel.isAiBusy.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val pendingVoiceTx by viewModel.pendingVoiceTx.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAssistantAction.collectAsStateWithLifecycle()
    val lastSpokenReply by viewModel.lastSpokenReply.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val attachedReportFile by viewModel.attachedReportFile.collectAsStateWithLifecycle()
    val activeReportAnalysis by viewModel.activeReportAnalysis.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var autoSpeakReplies by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var partialSpeechText by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }
    var micLevelNormalized by remember { mutableFloatStateOf(0f) }
    var heardSpeechActivity by remember { mutableStateOf(false) }
    var showGooglePopupFallback by remember { mutableStateOf(false) }
    var isDragHovering by remember { mutableStateOf(false) }

    val reportFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.attachReportFromUri(
                context = context,
                uri = uri,
                autoAnalyze = true,
                userInstruction = input.trim()
            )
        }
    }

    val dragAndDropCallback = remember(context, viewModel) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                isDragHovering = true
            }

            override fun onExited(event: DragAndDropEvent) {
                isDragHovering = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                isDragHovering = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                isDragHovering = false
                val androidEvent = event.toAndroidDragEvent()
                val clipData = androidEvent.clipData ?: return false
                if (clipData.itemCount <= 0) return false
                val item = clipData.getItemAt(0)
                val uri = item.uri
                if (uri != null) {
                    val dropPerm = (context as? Activity)?.requestDragAndDropPermissions(androidEvent)
                    viewModel.attachReportFromUri(
                        context = context,
                        uri = uri,
                        autoAnalyze = true,
                        userInstruction = input.trim(),
                        onAfterRead = { runCatching { dropPerm?.release() } }
                    )
                    return true
                }
                val textPayload = item.coerceToText(context)?.toString().orEmpty()
                if (textPayload.isNotBlank()) {
                    viewModel.attachDroppedText(
                        label = "تقرير_مسحوب.txt",
                        text = textPayload,
                        autoAnalyze = true,
                        userInstruction = input.trim()
                    )
                    return true
                }
                return false
            }
        }
    }

    val speechAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context))
    }

    val ttsHolder = remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.let { tts ->
                    tts.language = Locale.forLanguageTag("ar-EG")
                    val arabicVoices = tts.voices?.filter { it.locale.language == "ar" }.orEmpty()
                    val preferredVoice = arabicVoices.firstOrNull { v ->
                        v.name.contains("male", ignoreCase = true) ||
                            v.name.contains("-b-", ignoreCase = true) ||
                            v.name.contains("-d-", ignoreCase = true)
                    } ?: arabicVoices.firstOrNull()
                    if (preferredVoice != null) {
                        tts.voice = preferredVoice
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

    LaunchedEffect(messages.size, pendingAction, streamingText, activeReportAnalysis, aiError, isBusy) {
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val speechRecognizer = remember(context, speechAvailable, syncStatus.isOnline) {
        when {
            !syncStatus.isOnline && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context) ->
                runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
            SpeechRecognizer.isRecognitionAvailable(context) ->
                runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            else -> null
        }
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                partialSpeechText = ""
                micNotice = null
                micLevelNormalized = 0f
                heardSpeechActivity = false
                showGooglePopupFallback = false
            }

            override fun onBeginningOfSpeech() {
                heardSpeechActivity = true
            }

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                micLevelNormalized = normalized
                if (rmsdB > 2.5f) {
                    heardSpeechActivity = true
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) {
                if (buffer != null && buffer.any { it.toInt() != 0 }) {
                    heardSpeechActivity = true
                }
            }

            override fun onEndOfSpeech() {
                isListening = false
                micLevelNormalized = 0f
            }

            override fun onError(error: Int) {
                isListening = false
                micLevelNormalized = 0f
                partialSpeechText = ""
                val silentCapture = !heardSpeechActivity && (
                    error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_AUDIO
                    )
                showGooglePopupFallback = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_AUDIO ||
                    error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                micNotice = when {
                    silentCapture ->
                        "لم يصل أي صوت فعلي إلى ميكروفون النظام (صمت تام - رمز $error). إذا كنت تستخدم المعاينة على المتصفح فالميكروفون الافتراضي لا ينقل صوت المتصفح إلى المحاكي؛ يعمل الميكروفون مباشرة على الهاتف الفعلي، أو جرّب «نافذة جوجل الصوتية» والكتابة أدناه."
                    error == SpeechRecognizer.ERROR_AUDIO ->
                        "تعذر التقاط الصوت من الميكروفون. تأكد من عدم استخدامه بواسطة تطبيق آخر."
                    error == SpeechRecognizer.ERROR_CLIENT ->
                        "تم إيقاف جلسة الاستماع."
                    error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "يرجى منح إذن الميكروفون لاستخدام الإدخال الصوتي."
                    error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "خدمة التعرف الصوتي السحابية غير متاحة حالياً دون إنترنت."
                    error == SpeechRecognizer.ERROR_NO_MATCH ->
                        "لم يتم التعرف على كلام واضح. تكلّم بوضوح قرب الميكروفون أو جرّب «نافذة جوجل الصوتية»."
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        "خدمة الصوت مشغولة حالياً، حاول مرة أخرى بعد لحظة."
                    error == SpeechRecognizer.ERROR_SERVER ->
                        "تعذر الاتصال بخدمة التعرف الصوتي."
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "انتهت مهلة الانتظار دون سماع صوت."
                    else -> "تعذر إتمام التسجيل الصوتي (رمز $error)."
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                micLevelNormalized = 0f
                partialSpeechText = ""
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isNotEmpty()) {
                    micNotice = null
                    showGooglePopupFallback = false
                    input = ""
                    viewModel.executeAssistantPrompt(spoken, speakReply = autoSpeakReplies)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    heardSpeechActivity = true
                    partialSpeechText = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun buildArabicSpeechIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-EG")
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 900L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
        putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث الآن للمدير المالي الذكي...")
    }

    val googleVoicePopupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                micNotice = null
                showGooglePopupFallback = false
                input = ""
                viewModel.executeAssistantPrompt(spoken, speakReply = autoSpeakReplies)
            } else {
                micNotice = "لم يرجع محرك جوجل نصاً مسموعاً."
            }
        }
    }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    ClearImeOnDispose()

    fun launchGoogleVoicePopup() {
        runCatching {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            googleVoicePopupLauncher.launch(buildArabicSpeechIntent())
        }.onFailure {
            micNotice = "نافذة جوجل الصوتية غير مدعومة على هذا النظام."
        }
    }

    fun startArabicListening() {
        runCatching {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
        val recognizer = speechRecognizer
        if (recognizer == null) {
            launchGoogleVoicePopup()
            return
        }
        runCatching {
            recognizer.startListening(buildArabicSpeechIntent())
        }.onFailure {
            isListening = false
            showGooglePopupFallback = true
            micNotice = "تعذر تشغيل الميكروفون المدمج: ${it.localizedMessage ?: "خطأ غير متوقع"}"
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startArabicListening()
        } else {
            micNotice = "تم رفض إذن الميكروفون. يمكنك تفعيله من إعدادات الهاتف أو الكتابة مباشرة."
        }
    }

    LaunchedEffect(autoStartMic) {
        if (autoStartMic) {
            onAutoMicConsumed()
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                startArabicListening()
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val quickCommands = remember {
        listOf(
            QuickCommandTile(
                title = "رصيد الخزينة",
                subtitle = "الأرصدة الفعلية للحسابات",
                prompt = "اعرض رصيد الخزينة",
                icon = Icons.Default.AccountBalanceWallet,
                tint = ElectricBlue
            ),
            QuickCommandTile(
                title = "الإيرادات والمصروفات",
                subtitle = "صافي التشغيل الفعلي",
                prompt = "اعرض إجمالي الإيرادات والمصروفات",
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                tint = ProfitGreen
            ),
            QuickCommandTile(
                title = "آخر 5 معاملات",
                subtitle = "أحدث القيود المسجلة",
                prompt = "اعرض آخر 5 معاملات",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                tint = RoyalPurple
            ),
            QuickCommandTile(
                title = "العملاء والموردون",
                subtitle = "كشوف الحسابات القائمة",
                prompt = "اعرض حسابات العملاء والموردين",
                icon = Icons.Default.Groups,
                tint = BrightGold
            ),
            QuickCommandTile(
                title = "تقرير الشهر الحالي",
                subtitle = "استخراج من السجل الفعلي",
                prompt = "استخرج تقريراً مالياً لهذا الشهر",
                icon = Icons.Default.Summarize,
                tint = ElectricBlue
            ),
            QuickCommandTile(
                title = "تسجيل مصروف سريع",
                subtitle = "إدخال مبلغ ووصف للتأكيد",
                prompt = "سجّل مصروف بقيمة ",
                icon = Icons.Default.AddCircleOutline,
                tint = WarningAmber,
                autoExecute = false
            ),
            QuickCommandTile(
                title = "تسجيل التزام مالي",
                subtitle = "دين / شيك / التزام مورد",
                prompt = "سجل لي التزام مالي بقيمة ",
                icon = Icons.Default.AddCircleOutline,
                tint = BrightGold,
                autoExecute = false
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
            .dragAndDropTarget(
                shouldStartDragAndDrop = { true },
                target = dragAndDropCallback
            )
            .testTag("ai_drag_drop_container")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        // Executive Command Header
        NeonGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinanceDimens.ScreenHorizontalPadding, vertical = 4.dp),
            accentColor = RoyalPurple,
            cornerRadius = FinanceDimens.HeroCornerRadius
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        NeonIconBadge(
                            icon = Icons.Default.AutoAwesome,
                            tint = ElectricBlue,
                            size = 32.dp,
                            iconSize = FinanceDimens.AiAssistantIconSize,
                            cornerRadius = FinanceDimens.CardIconCornerRadius
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "المساعد المالي التنفيذي",
                                style = MaterialTheme.typography.titleSmall,
                                color = NeonTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (syncStatus.isOnline) {
                                    "متصل بـ Gemini التفاعلي • محادثة وتحليل PDF/صور"
                                } else {
                                    "وضع محلي سريع • يقرأ الأوامر والنصوص والجداول"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.clearAssistantChat() },
                                modifier = Modifier
                                    .size(FinanceDimens.SmallIconButtonSize)
                                    .testTag("ai_clear_chat_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "مسح المحادثة",
                                    tint = NeonTextSecondary,
                                    modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                autoSpeakReplies = !autoSpeakReplies
                                if (!autoSpeakReplies) ttsHolder.value?.stop()
                            },
                            modifier = Modifier
                                .size(FinanceDimens.SmallIconButtonSize)
                                .testTag("ai_tts_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (autoSpeakReplies) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "تشغيل أو إيقاف النطق الصوتي",
                                tint = if (autoSpeakReplies) ElectricBlue else NeonTextSecondary,
                                modifier = Modifier.size(FinanceDimens.SmallActionIconSize)
                            )
                        }
                    }
                }

                if (!syncStatus.isOnline) {
                    Surface(
                        color = WarningAmberContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(15.dp))
                            Text(
                                text = "وضع عدم الاتصال: الأوامر المباشرة تعمل محلياً، والتحليل التفاعلي بالذكاء الاصطناعي يتطلب إنترنت.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnWarningAmberContainer
                            )
                        }
                    }
                }
            }
        }

        // Main Workspace / Conversation Stream (fills space cleanly with compact cards)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = FinanceDimens.ScreenHorizontalPadding, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
        ) {
            if (messages.isEmpty() && streamingText == null) {
                item {
                    NeonGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentColor = ElectricBlue,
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
                                Text(
                                    text = "ملخص الأرصدة الحية الآن",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricBlue
                                )
                                Text(
                                    text = "${bundle.transactions.size} معاملة مسجلة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonTextSecondary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.05f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.28f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text("سيولة الشركة", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary)
                                        Text(
                                            MoneyMath.formatMoney(bundle.overview.company.cashAvailableMinor),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ElectricBlue,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.05f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, RoyalPurple.copy(alpha = 0.35f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text("السيولة الشخصية", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary)
                                        Text(
                                            MoneyMath.formatMoney(bundle.overview.personal.cashAvailableMinor),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NeonTextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "أوامر التنفيذ المباشر بضغطة واحدة",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonTextPrimary,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                }

                val rows = quickCommands.chunked(2)
                items(rows) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
                    ) {
                        pair.forEach { cmd ->
                            NeonGlassCard(
                                modifier = Modifier.weight(1f),
                                accentColor = cmd.tint,
                                cornerRadius = FinanceDimens.CardCornerRadius,
                                onClick = {
                                    if (cmd.autoExecute) {
                                        viewModel.executeAssistantPrompt(cmd.prompt, speakReply = autoSpeakReplies)
                                    } else {
                                        input = cmd.prompt
                                    }
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    NeonIconBadge(
                                        icon = cmd.icon,
                                        tint = cmd.tint,
                                        size = 26.dp,
                                        iconSize = 14.dp,
                                        cornerRadius = 8.dp
                                    )
                                    Text(
                                        text = cmd.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = cmd.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NeonTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    NeonGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_upload_report_card"),
                        accentColor = BrightGold,
                        cornerRadius = FinanceDimens.CardCornerRadius,
                        onClick = { reportFilePickerLauncher.launch(arrayOf("*/*")) }
                    ) {
                        Column(
                            modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NeonIconBadge(
                                    icon = Icons.Default.UploadFile,
                                    tint = BrightGold,
                                    size = 28.dp,
                                    iconSize = 16.dp,
                                    cornerRadius = 8.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "اضغط هنا لرفع أو سحب أي ملف تقرير",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BrightGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "يقبل PDF / Excel / Word / صور / نصوص — ويحسب موقفك تلقائياً (ليا / عليا / واخد)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NeonTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.fromUser) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    if (msg.fromUser) {
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, RoyalPurple.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .background(
                                    Brush.linearGradient(
                                        listOf(RoyalPurple.copy(alpha = 0.38f), ElectricBlue.copy(alpha = 0.22f))
                                    ),
                                    shape = RoundedCornerShape(13.dp)
                                )
                        ) {
                            Text(
                                text = msg.text,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        NeonGlassCard(
                            modifier = Modifier.fillMaxWidth(0.94f),
                            accentColor = ElectricBlue,
                            cornerRadius = 13.dp
                        ) {
                            Text(
                                text = msg.text,
                                color = NeonTextPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            streamingText?.let { partial ->
                if (partial.isNotEmpty()) {
                    item {
                        NeonGlassCard(
                            modifier = Modifier.fillMaxWidth(0.94f),
                            accentColor = ElectricBlue,
                            cornerRadius = 13.dp
                        ) {
                            Text(
                                text = partial,
                                color = NeonTextPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            activeReportAnalysis?.let { analysis ->
                item(key = "report_analysis_${analysis.id}") {
                    ReportAnalysisWorkspaceCard(
                        analysis = analysis,
                        accounts = bundle.accounts.filter { !it.archived },
                        onApplyAccountFilter = { party, relation ->
                            viewModel.applyReportFilterToAccount(
                                selectedParty = party,
                                selectedRelation = relation
                            )
                            onOpenFilteredTransactions()
                        },
                        onImportEntriesToAccount = { entries, account ->
                            viewModel.importFilteredReportEntriesToAccount(entries, account)
                        },
                        onSaveAsSettlement = { settlement ->
                            viewModel.saveSettlementStatement(
                                statement = settlement,
                                syncNetDebtToLiabilities = true
                            )
                        },
                        onPrintDetailedSettlement = { settlement ->
                            val bytes = BackupExportService.buildSettlementPdfBytes(settlement)
                            BackupExportService.printPdfBytes(context, settlement.title, bytes)
                                .onFailure { viewModel.postMessage(it.localizedMessage ?: "تعذر بدء الطباعة") }
                        },
                        onDismissReport = { viewModel.clearReportAnalysis() }
                    )
                }
            }

            pendingAction?.let { pending ->
                item {
                    PendingActionConfirmationCard(
                        action = pending,
                        isBusy = isBusy,
                        onConfirm = { confirmedAction ->
                            viewModel.confirmPendingAssistantAction(
                                speakReply = autoSpeakReplies,
                                overridePending = confirmedAction
                            )
                        },
                        onCancel = { viewModel.cancelPendingAssistantAction() }
                    )
                }
            }

            if (isBusy) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ElectricBlue)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "جاري التنفيذ والتحقق من قاعدة البيانات...",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonTextSecondary
                        )
                    }
                }
            }

            aiError?.let { err ->
                item {
                    Surface(
                        color = LossRedContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, LossRed.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            err,
                            color = Color(0xFFFFD2D8),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            micNotice?.let { note ->
                item {
                    NeonGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        accentColor = WarningAmber,
                        cornerRadius = 16.dp,
                        containerColor = WarningAmberContainer.copy(alpha = 0.92f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = note,
                                color = OnWarningAmberContainer,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (speechAvailable) {
                                    OutlinedButton(
                                        onClick = { startArabicListening() },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.75f)),
                                        modifier = Modifier.weight(1f).height(40.dp)
                                    ) {
                                        Icon(Icons.Default.Mic, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("إعادة الاستماع", color = ElectricBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (showGooglePopupFallback && speechAvailable) {
                                    OutlinedButton(
                                        onClick = { launchGoogleVoicePopup() },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.75f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .testTag("ai_google_voice_popup_btn")
                                    ) {
                                        Text("نافذة جوجل", color = WarningAmber, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Voice Recording Banner with live hardware RMS indicator
        if (isListening) {
            Surface(
                color = LossRedContainer.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, LossRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .neonOutwardPop(LossRed, cornerRadius = 14.dp, elevation = 8.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "جاري الاستماع الآن عبر الميكروفون...",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            if (partialSpeechText.isNotBlank()) {
                                Text(
                                    partialSpeechText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFFD2D8),
                                    maxLines = 2
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                speechRecognizer?.stopListening()
                                isListening = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = LossRed.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                        ) {
                            Text(
                                "إيقاف",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { micLevelNormalized.coerceAtLeast(0.05f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = ElectricBlue,
                        trackColor = Color.White.copy(alpha = 0.18f)
                    )
                }
            }
        }

        if (messages.isNotEmpty() && !isBusy && pendingAction == null) {
            val followUps = listOf(
                "حلل السيولة والمخاطر",
                "اقترح خطة تقليل المصروفات",
                "رتّب أولوية سداد الديون",
                "تقرير الشهر الحالي"
            )
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp)
                    .testTag("ai_followup_chips"),
                contentPadding = PaddingValues(horizontal = FinanceDimens.ScreenHorizontalPadding, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(followUps) { suggestion ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            viewModel.executeAssistantPrompt(suggestion, speakReply = autoSpeakReplies)
                        },
                        label = {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    )
                }
            }
        }

        attachedReportFile?.let { attached ->
            Surface(
                color = ElectricBlue.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FinanceDimens.ScreenHorizontalPadding, vertical = 4.dp)
                    .testTag("ai_attached_file_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attached.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${attached.fileCategoryLabel} • ${attached.humanSizeLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        onClick = {
                            viewModel.analyzeAttachedReport(
                                userInstruction = input.trim(),
                                speakReply = autoSpeakReplies
                            )
                            input = ""
                        },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("ai_analyze_attached_btn")
                    ) {
                        Text("تحليل الآن", color = BrightGold, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                        onClick = { viewModel.removeAttachedReportFile() },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إزالة الملف", tint = NeonTextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Elevated Outward-Popping Composer Bar
        Surface(
            color = NeonGlassSurface,
            border = BorderStroke(1.2.dp, NeonOutline),
            modifier = Modifier
                .fillMaxWidth()
                .neonOutwardPop(ElectricBlue, cornerRadius = 0.dp, elevation = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = {
                        reportFilePickerLauncher.launch(arrayOf("*/*"))
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (attachedReportFile != null) BrightGold.copy(alpha = 0.18f) else RoyalPurple.copy(alpha = 0.20f),
                    border = BorderStroke(1.2.dp, if (attachedReportFile != null) BrightGold else ElectricBlue.copy(alpha = 0.70f)),
                    modifier = Modifier
                        .size(FinanceDimens.AiComposerButtonSize)
                        .neonOutwardPop(
                            accentColor = if (attachedReportFile != null) BrightGold else RoyalPurple,
                            cornerRadius = 14.dp,
                            elevation = 6.dp
                        )
                        .testTag("ai_attach_file_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AttachFile,
                            contentDescription = "إرفاق أي ملف تقرير",
                            tint = if (attachedReportFile != null) BrightGold else ElectricBlue,
                            modifier = Modifier.size(FinanceDimens.AiMicIconSize)
                        )
                    }
                }

                if (speechAvailable) {
                    Surface(
                        onClick = {
                            if (isListening) {
                                speechRecognizer?.stopListening()
                                isListening = false
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    startArabicListening()
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isListening) LossRed.copy(alpha = 0.24f) else ElectricBlue.copy(alpha = 0.16f),
                        border = BorderStroke(1.2.dp, if (isListening) LossRed else ElectricBlue.copy(alpha = 0.80f)),
                        modifier = Modifier
                            .size(FinanceDimens.AiComposerButtonSize)
                            .neonOutwardPop(
                                accentColor = if (isListening) LossRed else ElectricBlue,
                                cornerRadius = 14.dp,
                                elevation = 8.dp
                            )
                            .testTag("ai_mic_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = if (isListening) "إيقاف الاستماع" else "إدخال صوتي بالعربية",
                                tint = if (isListening) LossRed else ElectricBlue,
                                modifier = Modifier.size(FinanceDimens.AiMicIconSize)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = {
                        Text(
                            "اكتب أمراً أو اسحب/أرفق أي ملف تقرير...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NeonTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = NeonTextPrimary),
                    modifier = Modifier.weight(1f).testTag("ai_input_field"),
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp)
                )

                val sendEnabled = (input.isNotBlank() || attachedReportFile != null) && !isBusy
                Surface(
                    onClick = {
                        if (sendEnabled) {
                            val trimmed = input.trim()
                            runCatching {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                            }
                            input = ""
                            if (attachedReportFile != null) {
                                viewModel.analyzeAttachedReport(
                                    userInstruction = trimmed,
                                    speakReply = autoSpeakReplies
                                )
                            } else if (trimmed.isNotEmpty()) {
                                viewModel.executeAssistantPrompt(trimmed, speakReply = autoSpeakReplies)
                            }
                        }
                    },
                    enabled = sendEnabled,
                    shape = RoundedCornerShape(14.dp),
                    color = if (sendEnabled) RoyalPurple else Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.2.dp, if (sendEnabled) ElectricBlue else NeonOutline),
                    modifier = Modifier
                        .size(FinanceDimens.AiComposerButtonSize)
                        .neonOutwardPop(
                            accentColor = if (sendEnabled) RoyalPurple else NeonOutline,
                            cornerRadius = 14.dp,
                            elevation = if (sendEnabled) 8.dp else 2.dp
                        )
                        .testTag("ai_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "تنفيذ وإرسال",
                            tint = if (sendEnabled) Color.White else NeonTextSecondary,
                            modifier = Modifier.size(FinanceDimens.AiSendIconSize)
                        )
                    }
                }
            }
        }
        }

        if (isDragHovering) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD9090D1C))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = RoyalPurple.copy(alpha = 0.28f),
                    border = BorderStroke(2.dp, ElectricBlue),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "أفلت ملف التقرير هنا",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "يدعم كافة الصيغ (PDF / Excel / Word / صور / نصوص) لتحليل موقفك وفلترة الحساب المالي",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonTextSecondary
                        )
                    }
                }
            }
        }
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
private fun PendingActionConfirmationCard(
    action: PendingAssistantAction,
    isBusy: Boolean,
    onConfirm: (PendingAssistantAction) -> Unit,
    onCancel: () -> Unit
) {
    val liabilityAction = action as? PendingAssistantAction.CreateLiability
    val receivableAction = action as? PendingAssistantAction.CreateReceivable
    val chooseKindAction = action as? PendingAssistantAction.ChooseTransactionKind

    var editedTitle by remember(action.actionId, liabilityAction?.title) {
        mutableStateOf(liabilityAction?.title.orEmpty())
    }
    var editedCreditor by remember(action.actionId, liabilityAction?.creditorName) {
        mutableStateOf(liabilityAction?.creditorName.orEmpty())
    }
    var editedScope by remember(action.actionId, liabilityAction?.scope) {
        mutableStateOf(liabilityAction?.scope ?: FinancialScope.COMPANY)
    }
    var editedParty by remember(action.actionId, receivableAction?.partyName, chooseKindAction?.partyName) {
        mutableStateOf(receivableAction?.partyName ?: chooseKindAction?.partyName.orEmpty())
    }
    var selectedKindChoice by remember(action.actionId, chooseKindAction?.selectedChoice) {
        mutableStateOf(chooseKindAction?.selectedChoice ?: "EXPENSE")
    }
    var validationError by remember(action.actionId) { mutableStateOf<String?>(null) }

    NeonGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("assistant_pending_action_card"),
        accentColor = BrightGold,
        cornerRadius = FinanceDimens.HeroCornerRadius
    ) {
        Column(
            modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NeonIconBadge(
                    icon = Icons.Default.Warning,
                    tint = BrightGold,
                    size = 28.dp,
                    iconSize = 15.dp,
                    cornerRadius = 8.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = action.summaryTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = BrightGold,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = NeonOutline)
            action.summaryLines.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonTextPrimary
                )
            }

            if (chooseKindAction != null) {
                HorizontalDivider(color = NeonOutline)
                Text(
                    text = "اختر تصنيف المبلغ (${MoneyMath.formatMoney(chooseKindAction.amountMinor, chooseKindAction.currency)}):",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricBlue
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedKindChoice == "INCOME",
                        onClick = {
                            selectedKindChoice = "INCOME"
                            validationError = null
                        },
                        label = { Text("اللي داخل +", maxLines = 1) },
                        modifier = Modifier.weight(1f).testTag("choose_kind_income")
                    )
                    FilterChip(
                        selected = selectedKindChoice == "EXPENSE",
                        onClick = {
                            selectedKindChoice = "EXPENSE"
                            validationError = null
                        },
                        label = { Text("اللي خارج -", maxLines = 1) },
                        modifier = Modifier.weight(1f).testTag("choose_kind_expense")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedKindChoice == "ON_ME",
                        onClick = {
                            selectedKindChoice = "ON_ME"
                            validationError = null
                        },
                        label = { Text("مديونية علينا", maxLines = 1) },
                        modifier = Modifier.weight(1f).testTag("choose_kind_on_me")
                    )
                    FilterChip(
                        selected = selectedKindChoice == "FOR_ME",
                        onClick = {
                            selectedKindChoice = "FOR_ME"
                            validationError = null
                        },
                        label = { Text("حساب لينا", maxLines = 1) },
                        modifier = Modifier.weight(1f).testTag("choose_kind_for_me")
                    )
                }
                if (selectedKindChoice == "ON_ME" || selectedKindChoice == "FOR_ME") {
                    OutlinedTextField(
                        value = editedParty,
                        onValueChange = {
                            editedParty = it
                            validationError = null
                        },
                        label = { Text(if (selectedKindChoice == "FOR_ME") "اسم الشخص (لنا عنده) *" else "اسم الدائن / الجهة (علينا له)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("choose_kind_party_input")
                    )
                }
            }

            if (receivableAction != null) {
                HorizontalDivider(color = NeonOutline)
                OutlinedTextField(
                    value = editedParty,
                    onValueChange = {
                        editedParty = it
                        validationError = null
                    },
                    label = { Text("اسم الشخص / الجهة *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pending_receivable_party_input")
                )
            }

            if (liabilityAction != null) {
                HorizontalDivider(color = NeonOutline)
                Text(
                    text = "راجع أو استكمل بيانات الالتزام قبل الحفظ:",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricBlue
                )
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = {
                        editedTitle = it
                        validationError = null
                    },
                    label = { Text("بيان الالتزام *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_liability_title_input")
                )
                OutlinedTextField(
                    value = editedCreditor,
                    onValueChange = {
                        editedCreditor = it
                        validationError = null
                    },
                    label = { Text("الدائن / المستفيد *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_liability_creditor_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = editedScope == FinancialScope.COMPANY,
                        onClick = { editedScope = FinancialScope.COMPANY },
                        label = { Text("حسابات الشركة") },
                        modifier = Modifier.testTag("pending_liability_scope_company")
                    )
                    FilterChip(
                        selected = editedScope == FinancialScope.PERSONAL,
                        onClick = { editedScope = FinancialScope.PERSONAL },
                        label = { Text("الحساب الشخصي") },
                        modifier = Modifier.testTag("pending_liability_scope_personal")
                    )
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    color = LossRed,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("assistant_cancel_action_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("إلغاء", color = NeonTextPrimary)
                }
                Button(
                    onClick = {
                        when {
                            chooseKindAction != null -> {
                                if (selectedKindChoice == "FOR_ME" && editedParty.isBlank()) {
                                    validationError = "يرجى كتابة اسم الشخص الذي لنا عنده هذا المبلغ"
                                } else {
                                    onConfirm(
                                        chooseKindAction.copy(
                                            selectedChoice = selectedKindChoice,
                                            partyName = editedParty.trim()
                                        )
                                    )
                                }
                            }
                            receivableAction != null -> {
                                if (editedParty.isBlank()) {
                                    validationError = "يرجى كتابة اسم الشخص أو الجهة قبل الحفظ"
                                } else {
                                    onConfirm(receivableAction.copy(partyName = editedParty.trim()))
                                }
                            }
                            liabilityAction != null -> {
                                if (editedTitle.isBlank() || editedCreditor.isBlank()) {
                                    validationError = "يرجى إدخال بيان الالتزام واسم الدائن قبل الحفظ"
                                } else {
                                    val updatedCategory = if (editedScope == FinancialScope.PERSONAL &&
                                        liabilityAction.category == LiabilityCategory.COMPANY_DEBT
                                    ) {
                                        LiabilityCategory.PERSONAL_DEBT
                                    } else if (editedScope == FinancialScope.COMPANY &&
                                        liabilityAction.category == LiabilityCategory.PERSONAL_DEBT
                                    ) {
                                        LiabilityCategory.COMPANY_DEBT
                                    } else {
                                        liabilityAction.category
                                    }
                                    onConfirm(
                                        liabilityAction.copy(
                                            title = editedTitle.trim(),
                                            creditorName = editedCreditor.trim(),
                                            scope = editedScope,
                                            category = updatedCategory,
                                            scopeExplicit = true,
                                            needsMissingDetails = false
                                        )
                                    )
                                }
                            }
                            else -> onConfirm(action)
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ProfitGreen,
                        contentColor = Color(0xFF041A0E)
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .minimumInteractiveComponentSize()
                        .testTag("assistant_confirm_action_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("تأكيد والتنفيذ الفعلي", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ReportAnalysisWorkspaceCard(
    analysis: ReportAnalysisResult,
    accounts: List<FinancialAccount>,
    onApplyAccountFilter: (String?, OwnerReportRelation?) -> Unit,
    onImportEntriesToAccount: (List<ReportExtractedEntry>, FinancialAccount?) -> Unit,
    onSaveAsSettlement: (SettlementStatementRecord) -> Unit,
    onPrintDetailedSettlement: (SettlementStatementRecord) -> Unit,
    onDismissReport: () -> Unit
) {
    var selectedRelation by remember(analysis.id) { mutableStateOf<OwnerReportRelation?>(null) }
    var selectedParty by remember(analysis.id) { mutableStateOf<String?>(null) }
    var entrySearch by remember(analysis.id) { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var showSaveSettlementDialog by remember { mutableStateOf(false) }

    val filteredEntries = remember(analysis.entries, selectedRelation, selectedParty, entrySearch) {
        ReportAnalyzerEngine.filterEntries(
            entries = analysis.entries,
            selectedRelation = selectedRelation,
            selectedParty = selectedParty,
            searchQuery = entrySearch
        )
    }

    val netColor = when {
        analysis.netOwnerPositionMinor > 0L -> ProfitGreen
        analysis.netOwnerPositionMinor < 0L -> LossRed
        else -> ElectricBlue
    }

    NeonGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_report_analysis_card"),
        accentColor = ElectricBlue,
        cornerRadius = FinanceDimens.HeroCornerRadius
    ) {
        Column(
            modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    NeonIconBadge(
                        icon = Icons.Default.Summarize,
                        tint = ElectricBlue,
                        size = 28.dp,
                        iconSize = 15.dp,
                        cornerRadius = 8.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "تحليل التقرير: ${analysis.sourceFileName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = NeonTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = analysis.positionVerdictLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = netColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                IconButton(
                    onClick = onDismissReport,
                    modifier = Modifier.size(FinanceDimens.SmallIconButtonSize)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق التحليل", tint = NeonTextSecondary, modifier = Modifier.size(16.dp))
                }
            }

            // Owner Financial Position Summary Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = ProfitGreen.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ProfitGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        Text("ليا (مستحق لي)", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary, maxLines = 1)
                        Text(
                            MoneyMath.formatMoney(analysis.totalForMeMinor),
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
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, LossRed.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        Text("عليا (مستحق عليّ)", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary, maxLines = 1)
                        Text(
                            MoneyMath.formatMoney(analysis.totalOnMeMinor),
                            style = MaterialTheme.typography.labelMedium,
                            color = LossRed,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = ElectricBlue.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        Text("واخد (مقبوض)", style = MaterialTheme.typography.labelSmall, color = NeonTextSecondary, maxLines = 1)
                        Text(
                            MoneyMath.formatMoney(analysis.totalTakenMinor),
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Relation filter chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedRelation == null,
                        onClick = { selectedRelation = null },
                        label = { Text("الكل (${analysis.entries.size})", style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        modifier = Modifier.testTag("report_filter_all")
                    )
                }
                items(OwnerReportRelation.entries) { rel ->
                    val count = analysis.entries.count { it.ownerRelation == rel }
                    if (count > 0) {
                        FilterChip(
                            selected = selectedRelation == rel,
                            onClick = { selectedRelation = if (selectedRelation == rel) null else rel },
                            label = { Text("${rel.shortLabel} ($count)", style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.testTag("report_filter_${rel.name.lowercase()}")
                        )
                    }
                }
            }

            // Per-party balance filter chips
            if (analysis.partySummaries.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(analysis.partySummaries, key = { it.partyName }) { party ->
                        val isSel = selectedParty == party.partyName
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                selectedParty = if (isSel) null else party.partyName
                            },
                            label = {
                                Text(
                                    "${party.partyName} • ${party.statusLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = entrySearch,
                onValueChange = { entrySearch = it },
                placeholder = { Text("تصفية بنود التقرير بالاسم أو المبلغ...", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = NeonTextPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_entries_search")
            )

            // Filtered entries preview (bounded so LazyColumn never stalls)
            if (filteredEntries.isEmpty()) {
                Text(
                    text = "لا توجد بنود مطابقة للفلتر المحدد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonTextSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    filteredEntries.take(20).forEach { entry ->
                        val relTint = when (entry.ownerRelation) {
                            OwnerReportRelation.FOR_ME -> ProfitGreen
                            OwnerReportRelation.ON_ME -> LossRed
                            OwnerReportRelation.TAKEN -> ElectricBlue
                            OwnerReportRelation.THIRD_PARTY -> BrightGold
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.04f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, relTint.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${entry.fromParty} ← ${entry.toParty}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (entry.description.isNotBlank()) {
                                        Text(
                                            text = entry.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NeonTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = MoneyMath.formatMoney(entry.amountMinor, entry.currency),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = relTint,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = entry.ownerRelation.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = relTint
                                    )
                                }
                            }
                        }
                    }
                    if (filteredEntries.size > 20) {
                        Text(
                            text = "يتم عرض أول 20 بنداً من أصل ${filteredEntries.size} بند مفلتر.",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonTextSecondary
                        )
                    }
                }
            }

            if (analysis.missingOrUnclearLines.isNotEmpty()) {
                Surface(
                    color = WarningAmberContainer.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "أسطر تحتاج توضيحاً (${analysis.missingOrUnclearLines.size}):",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber,
                            fontWeight = FontWeight.Bold
                        )
                        analysis.missingOrUnclearLines.take(5).forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.bodySmall, color = OnWarningAmberContainer)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onApplyAccountFilter(selectedParty, selectedRelation) },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color(0xFF041422)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag("apply_report_filter_to_account_btn")
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("فلترة الحساب المالي", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                val importableCount = filteredEntries.count { it.isImportableToAccount }
                OutlinedButton(
                    onClick = { showImportDialog = true },
                    enabled = importableCount > 0,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BrightGold.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag("import_report_entries_btn")
                ) {
                    Text(
                        "ترحيل ($importableCount)",
                        color = BrightGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showSaveSettlementDialog = true },
                    enabled = analysis.entries.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag("save_report_as_settlement_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("حفظ كتسوية (لنا وعلينا)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        val draft = ReportAnalyzerEngine.toSettlementStatement(
                            analysis = analysis,
                            partyName = selectedParty.orEmpty()
                        )
                        onPrintDetailedSettlement(draft)
                    },
                    enabled = analysis.entries.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(0.9f)
                        .height(FinanceDimens.PrimaryActionButtonSize)
                        .testTag("print_report_settlement_btn")
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("طباعة المفصل", color = ElectricBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    if (showSaveSettlementDialog) {
        val initialDraft = remember(analysis.id, selectedParty) {
            ReportAnalyzerEngine.toSettlementStatement(
                analysis = analysis,
                partyName = selectedParty.orEmpty()
            )
        }
        var partyInput by remember(initialDraft.id) { mutableStateOf(initialDraft.partyName) }
        var titleInput by remember(initialDraft.id) { mutableStateOf(initialDraft.title) }
        var settlementScope by remember { mutableStateOf(FinancialScope.COMPANY) }

        ClearImeOnDispose()
        AlertDialog(
            onDismissRequest = { showSaveSettlementDialog = false },
            title = { Text("حفظ كشف التسوية في الحسابات") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "المستحق لنا: ${MoneyMath.formatMoney(initialDraft.totalCreditsMinor)} | المخصوم/علينا: ${MoneyMath.formatMoney(initialDraft.totalDebitsMinor)} | الصافي: ${MoneyMath.formatMoney(initialDraft.netBalanceMinor)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrightGold,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = partyInput,
                        onValueChange = { partyInput = it },
                        label = { Text("اسم الجهة / العميل / المشروع *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("report_settlement_party_input")
                    )
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("عنوان الكشف المطبوع") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownSelectorField(
                        label = "النطاق المحاسبي",
                        selectedText = settlementScope.arabicLabel,
                        options = FinancialScope.entries.map { it to it.arabicLabel },
                        onSelected = { settlementScope = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalStatement = initialDraft.copy(
                            partyName = partyInput.trim().ifBlank { initialDraft.partyName },
                            title = titleInput.trim().ifBlank { initialDraft.title },
                            scope = settlementScope.name
                        )
                        showSaveSettlementDialog = false
                        onSaveAsSettlement(finalStatement)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                    modifier = Modifier.testTag("confirm_save_report_settlement_btn")
                ) {
                    Text("حفظ في الحسابات")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveSettlementDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showImportDialog) {
        val importable = filteredEntries.filter { it.isImportableToAccount }
        ImportReportEntriesDialog(
            entries = importable,
            accounts = accounts,
            onConfirm = { chosenAccount ->
                showImportDialog = false
                onImportEntriesToAccount(importable, chosenAccount)
            },
            onDismiss = { showImportDialog = false }
        )
    }
}

@Composable
private fun ImportReportEntriesDialog(
    entries: List<ReportExtractedEntry>,
    accounts: List<FinancialAccount>,
    onConfirm: (FinancialAccount?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedAccount by remember(accounts) { mutableStateOf(accounts.firstOrNull()) }
    val totalAmountMinor = remember(entries) { entries.sumOf { it.amountMinor } }

    ClearImeOnDispose()
    val safeDismiss = rememberSafeImeAction(onDismiss)

    AlertDialog(
        onDismissRequest = safeDismiss,
        title = { Text("تأكيد ترحيل بنود التقرير للحساب المالي") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "سيتم ترحيل ${entries.size} بند بمبلغ إجمالي ${MoneyMath.formatMoney(totalAmountMinor)} إلى الحساب المختار فقط بعد تأكيدك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonTextPrimary
                )
                if (accounts.isEmpty()) {
                    Text(
                        text = "سيتم إنشاء «الخزينة الرئيسية» تلقائياً وترحيل البنود إليها فوراً.",
                        color = ElectricBlue,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    DropdownSelectorField(
                        label = "الحساب / الخزينة المستهدفة (شركة أو شخصي)",
                        selectedText = selectedAccount?.let { "${it.name} (${FinancialScope.safeValueOf(it.scope).arabicLabel})" }.orEmpty(),
                        options = accounts.map { acc ->
                            acc to "${acc.name} (${FinancialScope.safeValueOf(acc.scope).arabicLabel}) • ${MoneyMath.formatMoney(acc.currentBalanceMinor, acc.currency)}"
                        },
                        onSelected = { selectedAccount = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedAccount) },
                enabled = entries.isNotEmpty() && (accounts.isEmpty() || selectedAccount != null)
            ) {
                Text("تأكيد الترحيل")
            }
        },
        dismissButton = {
            TextButton(onClick = safeDismiss) { Text("إلغاء") }
        }
    )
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

    ClearImeOnDispose()
    val safeDismiss = rememberSafeImeAction(onDismiss)

    AlertDialog(
        onDismissRequest = safeDismiss,
        title = { Text("تأكيد المعاملة المستخرجة قبل الحفظ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("النوع: ${TransactionType.safeValueOf(parsed.txType).arabicLabel}")
                Text("النطاق: ${TxScope.safeValueOf(parsed.scope).arabicLabel}")
                Text("المبلغ: ${MoneyMath.formatMoney(parsed.amountMinor, parsed.currency)}", fontWeight = FontWeight.Bold, color = ElectricBlue)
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
            val safeConfirm = rememberSafeImeAction {
                selectedAccount?.let { acc -> onConfirm(acc, selectedProject) }
            }
            Button(
                onClick = safeConfirm,
                enabled = selectedAccount != null && parsed.amountMinor > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
            ) {
                Text("اعتماد وحفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = safeDismiss) { Text("إلغاء") }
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
                    Text("التنبيهات المالية والتشغيلية", style = MaterialTheme.typography.titleLarge, color = NeonTextPrimary)
                    Text("${bundle.alerts.size} تنبيه فعّال", style = MaterialTheme.typography.bodySmall, color = NeonTextSecondary)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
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
                val accent = when (alert.severity) {
                    AlertSeverity.CRITICAL -> LossRed
                    AlertSeverity.WARNING -> BrightGold
                    AlertSeverity.INFO -> ElectricBlue
                }
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = accent,
                    cornerRadius = FinanceDimens.CardCornerRadius,
                    containerColor = if (alert.severity == AlertSeverity.CRITICAL) {
                        LossRedContainer.copy(alpha = 0.72f)
                    } else NeonGlassSurface
                ) {
                    Row(
                        modifier = Modifier.padding(FinanceDimens.CardInnerPadding),
                        verticalAlignment = Alignment.Top
                    ) {
                        NeonIconBadge(
                            icon = when (alert.severity) {
                                AlertSeverity.CRITICAL -> Icons.Default.Warning
                                AlertSeverity.WARNING -> Icons.Default.NotificationsActive
                                AlertSeverity.INFO -> Icons.Default.NotificationsActive
                            },
                            tint = accent,
                            size = FinanceDimens.CardIconContainerSize,
                            iconSize = FinanceDimens.CardIconSize,
                            cornerRadius = FinanceDimens.CardIconCornerRadius
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${alert.severity.arabicLabel} • ${alert.categoryAr}", style = MaterialTheme.typography.labelMedium, color = accent)
                            Text(alert.titleAr, style = MaterialTheme.typography.titleSmall, color = NeonTextPrimary)
                            Text(alert.messageAr, style = MaterialTheme.typography.bodySmall, color = NeonTextSecondary)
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
        contentPadding = PaddingValues(
            horizontal = FinanceDimens.ScreenHorizontalPadding,
            vertical = FinanceDimens.ScreenVerticalPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FinanceDimens.CardGap)
    ) {
        item {
            Text("الإعدادات والأمان والمزامنة", style = MaterialTheme.typography.titleLarge, color = NeonTextPrimary)
        }

        // Offline-First Sync & Encryption Card
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = ElectricBlue,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("التخزين المحلي المشفر والمزامنة", style = MaterialTheme.typography.titleSmall, color = NeonTextPrimary)
                        SyncStatusBadge(syncStatus = syncStatus, onClick = { viewModel.triggerManualSync() })
                    }
                    Text(
                        text = if (!syncStatus.isCloudLinked) {
                            "الوضع: محفوظ ومشفر محلياً على هذا الجهاز بأمان (الربط السحابي اختياري)"
                        } else {
                            "الحالة: ${syncStatus.visualState.arabicLabel} • عمليات بانتظار الرفع: ${syncStatus.pendingCount} • متعثرة: ${syncStatus.failedCount}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary
                    )
                    syncStatus.lastSyncedAtMillis?.let { ts ->
                        Text(
                            text = "آخر مزامنة ناجحة: ${MoneyMath.formatDateTime(ts)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ProfitGreen
                        )
                    }
                    if (syncStatus.isCloudLinked) {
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
                    }
                    Button(
                        onClick = { viewModel.triggerManualSync() },
                        enabled = !syncStatus.isSyncing,
                        modifier = Modifier.fillMaxWidth().height(FinanceDimens.PrimaryActionButtonSize).testTag("sync_now_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color(0xFF070A14)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                syncStatus.isSyncing -> "جاري المزامنة..."
                                !syncStatus.isCloudLinked -> "الحفظ المحلي مفعّل (اضغط للتفاصيل)"
                                else -> "مزامنة الآن مع السحابة"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Security & Single-Owner Session Card
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = ProfitGreen,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NeonIconBadge(
                            icon = Icons.Default.CloudDone,
                            tint = ProfitGreen,
                            size = FinanceDimens.CardIconContainerSize,
                            iconSize = FinanceDimens.CardIconSize,
                            cornerRadius = FinanceDimens.CardIconCornerRadius
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("حساب المالك الوحيد المحمي", style = MaterialTheme.typography.titleSmall, color = NeonTextPrimary)
                            Text(
                                "${ownerSession.email.ifBlank { "المالك" }} • ${if (ownerSession.authProvider == OwnerAuthProvider.GOOGLE) "Google Sign-In" else "البريد وكلمة المرور"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricBlue
                            )
                        }
                    }
                    Text(
                        "بياناتك مشفرة محلياً بـ AES-256-GCM (AndroidKeyStore) ومعزولة سحابياً في Firestore لـ uid المالك الموثّق فقط.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary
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
                                modifier = Modifier.fillMaxWidth().height(FinanceDimens.PrimaryActionButtonSize),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("تأكيد تفعيل البريد لتشغيل المزامنة السحابية")
                            }
                        }
                        OutlinedButton(
                            onClick = { showChangePasswordDialog = true },
                            enabled = syncStatus.isOnline,
                            modifier = Modifier.fillMaxWidth().height(FinanceDimens.PrimaryActionButtonSize).testTag("change_password_btn"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تغيير كلمة مرور المالك")
                        }
                    }
                    OutlinedButton(
                        onClick = { confirmLogout = true },
                        modifier = Modifier.fillMaxWidth().height(FinanceDimens.PrimaryActionButtonSize).testTag("logout_button"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = LossRed),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تسجيل الخروج وإنهاء الجلسة")
                    }
                }
            }
        }

        // Direct APK Distribution Info Card
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = ProfitGreen,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeonIconBadge(
                            icon = Icons.Default.Android,
                            tint = ProfitGreen,
                            size = FinanceDimens.CardIconContainerSize,
                            iconSize = FinanceDimens.CardIconSize,
                            cornerRadius = FinanceDimens.CardIconCornerRadius
                        )
                        Text("إصدار التشغيل المباشر (Android APK)", style = MaterialTheme.typography.titleSmall, color = NeonTextPrimary)
                    }
                    Text("المعرّف: ${BuildConfig.APPLICATION_ID} • الإصدار: ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = ElectricBlue)
                    Text(
                        "التطبيق مهيّأ للتوزيع المباشر بملف APK موقّع خارج Google Play: فعّل «السماح بتثبيت التطبيقات من هذا المصدر» على جهاز المالك ثم افتح ملف app-release.apk للتثبيت.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonTextSecondary
                    )
                }
            }
        }

        // Backup & Export Card
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = RoyalPurple,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("النسخ الاحتياطي والاستعادة والتصدير", style = MaterialTheme.typography.titleSmall, color = NeonTextPrimary)
                    Button(
                        onClick = {
                            backupCreateLauncher.launch("NationalLogistics_Backup_${System.currentTimeMillis()}.json")
                        },
                        modifier = Modifier.fillMaxWidth().height(FinanceDimens.PrimaryActionButtonSize).testTag("backup_export_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تصدير نسخة احتياطية كاملة (JSON)")
                    }
                    OutlinedButton(
                        onClick = {
                            backupRestoreLauncher.launch(arrayOf("application/json", "text/*"))
                        },
                        modifier = Modifier.fillMaxWidth().height(FinanceDimens.PrimaryActionButtonSize).testTag("backup_restore_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استعادة من ملف نسخة احتياطية")
                    }
                    OutlinedButton(
                        onClick = {
                            csvLauncher.launch("NationalLogistics_AllTransactions_${System.currentTimeMillis()}.csv")
                        },
                        modifier = Modifier.fillMaxWidth().height(FinanceDimens.PrimaryActionButtonSize),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(FinanceDimens.PrimaryActionIconSize))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تصدير سجل المعاملات إلى Excel (CSV)")
                    }
                }
            }
        }

        // Alert Threshold Settings Card
        item {
            NeonGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = BrightGold,
                cornerRadius = FinanceDimens.CardCornerRadius
            ) {
                Column(modifier = Modifier.padding(FinanceDimens.CardInnerPadding), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إعدادات التنبيهات المالية", style = MaterialTheme.typography.titleMedium, color = NeonTextPrimary)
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
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color(0xFF070A14)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("حفظ إعدادات التنبيهات", fontWeight = FontWeight.Bold)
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
                    color = NeonTextPrimary
                )
            }
        }

        if (bundle.auditLogs.isEmpty()) {
            item {
                Text(
                    "سيتم تسجيل كل عملية إضافة أو تعديل أو حذف أو استعادة أو تصدير هنا تلقائياً بالتاريخ والوقت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonTextSecondary
                )
            }
        } else {
            items(bundle.auditLogs.take(40), key = { it.id }) { log ->
                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = RoyalPurple,
                    cornerRadius = 14.dp
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${AuditAction.safeValueOf(log.action).arabicLabel} • ${log.entityType}",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricBlue
                            )
                            Text(
                                MoneyMath.formatDateTime((log.createdAt?.seconds ?: 0L) * 1000L),
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonTextSecondary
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
        ClearImeOnDispose()
        var newPwd by remember { mutableStateOf("") }
        var confirmPwd by remember { mutableStateOf("") }
        var pwdError by remember { mutableStateOf<String?>(null) }
        var isUpdating by remember { mutableStateOf(false) }
        val safeClosePwdDialog = rememberSafeImeAction {
            if (!isUpdating) showChangePasswordDialog = false
        }

        AlertDialog(
            onDismissRequest = safeClosePwdDialog,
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
                val safeSavePwd = rememberSafeImeAction {
                    if (newPwd != confirmPwd) {
                        pwdError = "كلمتا المرور غير متطابقتين"
                        return@rememberSafeImeAction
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
                }
                Button(
                    enabled = !isUpdating,
                    onClick = safeSavePwd,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                ) {
                    Text(if (isUpdating) "جاري الحفظ..." else "حفظ")
                }
            },
            dismissButton = {
                TextButton(enabled = !isUpdating, onClick = safeClosePwdDialog) {
                    Text("إلغاء")
                }
            }
        )
    }
}

