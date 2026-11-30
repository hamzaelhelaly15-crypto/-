package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.auth.OwnerAuthManager
import com.example.data.auth.OwnerAuthOutcome
import com.example.data.auth.OwnerSession
import com.example.ui.components.CrispCompanyLogo
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.PearlBackground
import com.example.ui.theme.PearlOutline
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.RoyalPurpleDeep
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import kotlinx.coroutines.launch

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
    var isRegisterMode by remember { mutableStateOf(false) }
    var errorMessage by remember {
        mutableStateOf((initialOutcome as? OwnerAuthOutcome.RejectedNotOwner)?.message)
    }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    // Non-blocking silent check in background (never disables buttons)
    LaunchedEffect(isOnline) {
        if (!isOnline || initialOutcome != null) return@LaunchedEffect
        val autoOutcome = ownerAuthManager.attemptAutoGoogleSignIn(credentialManager)
        if (!isLoading) {
            when (autoOutcome) {
                is OwnerAuthOutcome.Verified -> onAuthenticated(autoOutcome.session)
                is OwnerAuthOutcome.RejectedNotOwner -> errorMessage = autoOutcome.message
                else -> {}
            }
        }
    }

    fun handleOutcome(outcome: OwnerAuthOutcome) {
        when (outcome) {
            is OwnerAuthOutcome.Verified -> {
                errorMessage = null
                onAuthenticated(outcome.session)
            }
            is OwnerAuthOutcome.RejectedNotOwner -> errorMessage = outcome.message
            is OwnerAuthOutcome.Cancelled -> infoMessage = outcome.message
            is OwnerAuthOutcome.Failure -> errorMessage = outcome.message
            is OwnerAuthOutcome.NeedsEmailVerification -> infoMessage = outcome.message
            is OwnerAuthOutcome.NeedsPasswordChange -> onAuthenticated(outcome.session)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PearlBackground)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CrispCompanyLogo(size = 104.dp)

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "المدير المالي الذكي",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RoyalPurpleDeep,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "الشركة الوطنية اللوجستية",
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
                            text = "يلزم اتصال بالإنترنت لأول تسجيل دخول فقط، وبعدها يفتح التطبيق ويعمل بالكامل دون إنترنت.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF5A3700)
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, PearlOutline),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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

                    // 1-Tap Google Sign-In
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
                        enabled = !isLoading && isOnline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("جاري تسجيل الدخول...")
                        } else {
                            Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "الدخول السريع بحساب Google",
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
                            text = "  أو بالبريد الإلكتروني  ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = PearlOutline)
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("البريد الإلكتروني") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_email_input")
                    )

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

                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            infoMessage = null
                            isLoading = true
                            scope.launch {
                                val res = if (isRegisterMode) {
                                    ownerAuthManager.registerOwnerWithEmail(email, password)
                                } else {
                                    ownerAuthManager.signInWithEmail(email, password)
                                }
                                isLoading = false
                                handleOutcome(res)
                            }
                        },
                        enabled = !isLoading && isOnline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("email_auth_submit_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (isRegisterMode) "إنشاء حساب المالك والدخول" else "دخول بالبريد",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                isRegisterMode = !isRegisterMode
                                errorMessage = null
                                infoMessage = null
                            },
                            enabled = !isLoading
                        ) {
                            Text(
                                text = if (isRegisterMode) "لديك حساب؟ تسجيل الدخول" else "أول مرة؟ إنشاء حساب المالك",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricBlue
                            )
                        }
                        TextButton(
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                isLoading = true
                                scope.launch {
                                    ownerAuthManager.sendPasswordReset(email)
                                        .onSuccess {
                                            infoMessage = "تم إرسال رابط استعادة كلمة المرور إلى ${email.trim()}."
                                        }
                                        .onFailure {
                                            errorMessage = it.localizedMessage ?: "أدخل البريد الإلكتروني أولاً"
                                        }
                                    isLoading = false
                                }
                            },
                            enabled = !isLoading && isOnline
                        ) {
                            Text(
                                text = "نسيت كلمة المرور؟",
                                style = MaterialTheme.typography.labelMedium,
                                color = RoyalPurple
                            )
                        }
                    }
                }
            }
        }
    }
}
