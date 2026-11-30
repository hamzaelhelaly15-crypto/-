package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.auth.OwnerAuthManager
import com.example.data.auth.OwnerAuthOutcome
import com.example.data.auth.OwnerSession
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LossRed
import com.example.ui.theme.PearlBackground
import com.example.ui.theme.PearlOutline
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalPurpleDeep
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import kotlinx.coroutines.launch

private enum class EmailAuthTab(val label: String) {
    SIGN_IN("دخول بالبريد"),
    REGISTER("حساب المالك الأول"),
    RESET("استعادة كلمة المرور")
}

@Composable
fun AuthScreen(
    ownerAuthManager: OwnerAuthManager,
    isOnline: Boolean,
    initialOutcome: OwnerAuthOutcome? = null,
    onAuthenticated: (OwnerSession) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var isCheckingAuto by remember { mutableStateOf(isOnline && initialOutcome == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var activeOutcome by remember(initialOutcome) { mutableStateOf(initialOutcome) }

    var emailTab by remember { mutableStateOf(EmailAuthTab.SIGN_IN) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var requireFirstPasswordChange by remember { mutableStateOf(true) }

    LaunchedEffect(initialOutcome, isOnline) {
        if (initialOutcome != null) {
            isCheckingAuto = false
            return@LaunchedEffect
        }
        if (!isOnline) {
            isCheckingAuto = false
            return@LaunchedEffect
        }
        val autoOutcome = ownerAuthManager.attemptAutoGoogleSignIn(credentialManager)
        isCheckingAuto = false
        when (autoOutcome) {
            is OwnerAuthOutcome.Verified -> onAuthenticated(autoOutcome.session)
            is OwnerAuthOutcome.NeedsEmailVerification,
            is OwnerAuthOutcome.NeedsPasswordChange -> activeOutcome = autoOutcome
            is OwnerAuthOutcome.RejectedNotOwner -> errorMessage = autoOutcome.message
            else -> {}
        }
    }

    fun handleOutcome(outcome: OwnerAuthOutcome) {
        when (outcome) {
            is OwnerAuthOutcome.Verified -> {
                errorMessage = null
                onAuthenticated(outcome.session)
            }
            is OwnerAuthOutcome.NeedsEmailVerification -> {
                errorMessage = null
                infoMessage = outcome.message
                activeOutcome = outcome
            }
            is OwnerAuthOutcome.NeedsPasswordChange -> {
                errorMessage = null
                activeOutcome = outcome
            }
            is OwnerAuthOutcome.RejectedNotOwner -> {
                activeOutcome = null
                errorMessage = outcome.message
            }
            is OwnerAuthOutcome.Cancelled -> {
                infoMessage = outcome.message
            }
            is OwnerAuthOutcome.Failure -> {
                errorMessage = outcome.message
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PearlBackground)
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Crisp transparent company emblem (never cropped)
            Image(
                painter = painterResource(id = R.drawable.ic_company_logo),
                contentDescription = "شعار الشركة الوطنية اللوجستية",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(116.dp)
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "المدير المالي الذكي",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RoyalPurpleDeep,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "الشركة الوطنية اللوجستية | National Logistics",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricBlue,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            if (!isOnline) {
                Surface(
                    color = WarningAmberContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CloudOff, contentDescription = null, tint = WarningAmber)
                        Text(
                            text = "لا يوجد اتصال بالإنترنت. يتطلب أول تسجيل دخول أو تفعيل بريد المالك اتصالاً، وبعدها يعمل التطبيق محلياً دون إنترنت.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF5A3700)
                        )
                    }
                }
            }

            when (val gate = activeOutcome) {
                is OwnerAuthOutcome.NeedsEmailVerification -> {
                    EmailVerificationGateCard(
                        email = gate.email,
                        message = infoMessage ?: gate.message,
                        errorMessage = errorMessage,
                        isBusy = isLoading,
                        onCheckVerified = {
                            errorMessage = null
                            isLoading = true
                            scope.launch {
                                val res = ownerAuthManager.refreshVerificationAndContinue()
                                isLoading = false
                                handleOutcome(res)
                            }
                        },
                        onResendEmail = {
                            errorMessage = null
                            isLoading = true
                            scope.launch {
                                ownerAuthManager.resendVerificationEmail()
                                    .onSuccess {
                                        infoMessage = "تم إعادة إرسال رابط التفعيل إلى ${gate.email}. راجع البريد الوارد أو الرسائل غير المرغوب فيها."
                                    }
                                    .onFailure {
                                        errorMessage = it.localizedMessage ?: "تعذر إعادة الإرسال"
                                    }
                                isLoading = false
                            }
                        },
                        onBackToSignIn = {
                            scope.launch {
                                ownerAuthManager.signOut(credentialManager)
                                activeOutcome = null
                                errorMessage = null
                                infoMessage = null
                            }
                        }
                    )
                }

                is OwnerAuthOutcome.NeedsPasswordChange -> {
                    MandatoryPasswordChangeCard(
                        email = gate.session.email,
                        errorMessage = errorMessage,
                        isBusy = isLoading,
                        onUpdatePassword = { newPwd ->
                            errorMessage = null
                            isLoading = true
                            scope.launch {
                                val res = ownerAuthManager.updateOwnerPassword(newPwd)
                                isLoading = false
                                handleOutcome(res)
                            }
                        },
                        onSignOut = {
                            scope.launch {
                                ownerAuthManager.signOut(credentialManager)
                                activeOutcome = null
                            }
                        }
                    )
                }

                else -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, PearlOutline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = RoyalPurple)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "دخول المالك الوحيد للنظام",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = RoyalPurpleDeep
                                )
                            }

                            errorMessage?.let { err ->
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = err,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            infoMessage?.let { info ->
                                Surface(
                                    color = ProfitGreenContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = info,
                                        color = ProfitGreen,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            // Primary Google Sign-In Button
                            Button(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    isLoading = true
                                    scope.launch {
                                        val res = ownerAuthManager.signInWithGoogle(context, credentialManager)
                                        isLoading = false
                                        handleOutcome(res)
                                    }
                                },
                                enabled = !isLoading && !isCheckingAuto && isOnline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("google_sign_in_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                            ) {
                                if (isLoading || isCheckingAuto) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(if (isCheckingAuto) "جاري التحقق من الجلسة..." else "جاري المعالجة...")
                                } else {
                                    Text(
                                        text = "تسجيل الدخول بحساب Google",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HorizontalDivider(modifier = Modifier.weight(1f), color = PearlOutline)
                                Text(
                                    text = "  أو عبر البريد الإلكتروني  ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(modifier = Modifier.weight(1f), color = PearlOutline)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EmailAuthTab.entries.forEach { tab ->
                                    FilterChip(
                                        selected = emailTab == tab,
                                        onClick = {
                                            emailTab = tab
                                            errorMessage = null
                                            infoMessage = null
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("البريد الإلكتروني للمالك") },
                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("owner_email_input")
                            )

                            if (emailTab != EmailAuthTab.RESET) {
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text("كلمة المرور") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = "إظهار أو إخفاء كلمة المرور"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("owner_password_input")
                                )
                            }

                            if (emailTab == EmailAuthTab.REGISTER) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = requireFirstPasswordChange,
                                        onCheckedChange = { requireFirstPasswordChange = it }
                                    )
                                    Text(
                                        text = "فرض تغيير كلمة المرور عند أول دخول بعد التفعيل",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    isLoading = true
                                    scope.launch {
                                        when (emailTab) {
                                            EmailAuthTab.SIGN_IN -> {
                                                val res = ownerAuthManager.signInWithEmail(email, password)
                                                isLoading = false
                                                handleOutcome(res)
                                            }
                                            EmailAuthTab.REGISTER -> {
                                                val res = ownerAuthManager.registerOwnerWithEmail(
                                                    email = email,
                                                    password = password,
                                                    requirePasswordChangeOnFirstLogin = requireFirstPasswordChange
                                                )
                                                isLoading = false
                                                handleOutcome(res)
                                            }
                                            EmailAuthTab.RESET -> {
                                                ownerAuthManager.sendPasswordReset(email)
                                                    .onSuccess {
                                                        infoMessage = "تم إرسال رابط إعادة تعيين كلمة المرور إلى ${email.trim()}."
                                                    }
                                                    .onFailure {
                                                        errorMessage = it.localizedMessage ?: "تعذر إرسال رابط الاستعادة"
                                                    }
                                                isLoading = false
                                            }
                                        }
                                    }
                                },
                                enabled = !isLoading && !isCheckingAuto && isOnline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("email_auth_submit_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = when (emailTab) {
                                        EmailAuthTab.SIGN_IN -> "دخول بالبريد وكلمة المرور"
                                        EmailAuthTab.REGISTER -> "تسجيل حساب المالك الوحيد"
                                        EmailAuthTab.RESET -> "إرسال رابط استعادة كلمة المرور"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            Text(
                                text = "أول حساب موثّق بالبريد أو Google يتم تثبيته كمالك وحيد، ويُحظر أي مستخدم آخر من الوصول أو التسجيل.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmailVerificationGateCard(
    email: String,
    message: String,
    errorMessage: String?,
    isBusy: Boolean,
    onCheckVerified: () -> Unit,
    onResendEmail: () -> Unit,
    onBackToSignIn: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, PearlOutline)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.MarkEmailRead, contentDescription = null, tint = RoyalPurple, modifier = Modifier.size(40.dp))
            Text("تفعيل بريد المالك مطلوب", style = MaterialTheme.typography.titleMedium, color = RoyalPurpleDeep)
            if (email.isNotBlank()) {
                Text(email, style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
            }
            Text(message, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            errorMessage?.let {
                Text(it, color = LossRed, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            Button(
                onClick = onCheckVerified,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("verify_email_continue_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("تحققت من البريد — متابعة")
            }
            OutlinedButton(
                onClick = onResendEmail,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("إعادة إرسال رابط التفعيل")
            }
            TextButton(onClick = onBackToSignIn, enabled = !isBusy) {
                Text("العودة لتبديل الحساب", color = LossRed)
            }
        }
    }
}

@Composable
private fun MandatoryPasswordChangeCard(
    email: String,
    errorMessage: String?,
    isBusy: Boolean,
    onUpdatePassword: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, PearlOutline)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Key, contentDescription = null, tint = RoyalPurple)
                Text("تغيير كلمة المرور عند أول دخول", style = MaterialTheme.typography.titleMedium, color = RoyalPurpleDeep)
            }
            Text(
                text = "لحماية حساب المالك ($email)، أدخل كلمة مرور جديدة قوية لا تقل عن 8 أحرف وتجمع بين الحروف والأرقام.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(
                value = newPwd,
                onValueChange = { newPwd = it },
                label = { Text("كلمة المرور الجديدة") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = confirmPwd,
                onValueChange = { confirmPwd = it },
                label = { Text("تأكيد كلمة المرور الجديدة") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val err = localError ?: errorMessage
            if (err != null) {
                Text(err, color = LossRed, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    localError = when {
                        newPwd != confirmPwd -> "كلمتا المرور غير متطابقتين"
                        else -> null
                    }
                    if (localError == null) onUpdatePassword(newPwd)
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("confirm_first_pwd_change_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("حفظ كلمة المرور والدخول")
            }
            TextButton(onClick = onSignOut, enabled = !isBusy) {
                Text("تسجيل الخروج", color = LossRed)
            }
        }
    }
}
