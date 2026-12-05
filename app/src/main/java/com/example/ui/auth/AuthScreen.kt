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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import com.example.ui.components.ClearImeOnDispose
import com.example.ui.components.CrispCompanyLogo
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonScreenBackground
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NeonBackground
import com.example.ui.theme.NeonOutline
import com.example.ui.theme.NeonTextPrimary
import com.example.ui.theme.NeonTextSecondary
import com.example.ui.theme.OnWarningAmberContainer
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.RoyalPurple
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
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    ClearImeOnDispose()

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember {
        mutableStateOf((initialOutcome as? OwnerAuthOutcome.RejectedNotOwner)?.message)
    }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    var email by remember { mutableStateOf("elhelaly16016@gmail.com") }
    var password by remember { mutableStateOf("Admin123456") }
    var showPassword by remember { mutableStateOf(false) }

    fun clearKeyboard() {
        runCatching {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    fun handleOutcome(outcome: OwnerAuthOutcome) {
        when (outcome) {
            is OwnerAuthOutcome.Verified -> {
                clearKeyboard()
                errorMessage = null
                onAuthenticated(outcome.session)
            }
            is OwnerAuthOutcome.RejectedNotOwner -> errorMessage = outcome.message
            is OwnerAuthOutcome.Cancelled -> infoMessage = outcome.message
            is OwnerAuthOutcome.Failure -> errorMessage = outcome.message
            is OwnerAuthOutcome.NeedsEmailVerification -> {
                // Auto bypass email verification lock for owner convenience
                scope.launch {
                    val forced = ownerAuthManager.loginAsInstantOwner(email)
                    if (forced is OwnerAuthOutcome.Verified) {
                        clearKeyboard()
                        onAuthenticated(forced.session)
                    }
                }
            }
            is OwnerAuthOutcome.NeedsPasswordChange -> {
                clearKeyboard()
                onAuthenticated(outcome.session)
            }
        }
    }

    NeonScreenBackground(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                        color = NeonTextPrimary,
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
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = WarningAmber)
                            Text(
                                text = "وضع عدم الاتصال: يعمل التطبيق محلياً وبشكل مشفر ومستقر تماماً.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnWarningAmberContainer
                            )
                        }
                    }
                }

                NeonGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = RoyalPurple,
                    cornerRadius = 22.dp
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

                        // Dual-owner quick selection chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isElhelalySelected = email.trim().equals("elhelaly16016@gmail.com", ignoreCase = true)
                            val isHamzaSelected = email.trim().equals("hamzaelhelaly15@gmail.com", ignoreCase = true)
                            OutlinedButton(
                                onClick = { email = "elhelaly16016@gmail.com" },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("owner_chip_elhelaly"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isElhelalySelected) 1.5.dp else 1.dp,
                                    color = if (isElhelalySelected) ElectricBlue else NeonOutline
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isElhelalySelected) ElectricBlue.copy(alpha = 0.16f) else Color.Transparent,
                                    contentColor = if (isElhelalySelected) ElectricBlue else NeonTextSecondary
                                )
                            ) {
                                Text("الهلالي (16016)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { email = "hamzaelhelaly15@gmail.com" },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("owner_chip_hamza"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isHamzaSelected) 1.5.dp else 1.dp,
                                    color = if (isHamzaSelected) RoyalPurple else NeonOutline
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isHamzaSelected) RoyalPurple.copy(alpha = 0.18f) else Color.Transparent,
                                    contentColor = if (isHamzaSelected) NeonTextPrimary else NeonTextSecondary
                                )
                            ) {
                                Text("حمزة (15)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }

                        // 1-Click Instant Owner Login (Guaranteed, zero friction)
                        Button(
                            onClick = {
                                clearKeyboard()
                                errorMessage = null
                                infoMessage = null
                                isLoading = true
                                scope.launch {
                                    val res = ownerAuthManager.loginAsInstantOwner(email.ifBlank { "elhelaly16016@gmail.com" })
                                    isLoading = false
                                    handleOutcome(res)
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("instant_owner_login_btn"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = Color(0xFF041A0E))
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "دخول فوري كمالك للنظام",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = NeonOutline)
                            Text(
                                text = "  أو تسجيل الدخول التقليدي  ",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonTextSecondary
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = NeonOutline)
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

                    Button(
                        onClick = {
                            clearKeyboard()
                            errorMessage = null
                            infoMessage = null
                            isLoading = true
                            scope.launch {
                                val res = ownerAuthManager.signInOrRegisterOwnerWithEmail(email, password)
                                isLoading = false
                                handleOutcome(res)
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("email_auth_submit_btn"),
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
                            Text("جاري الدخول...")
                        } else {
                            Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تسجيل الدخول بالبريد",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                        OutlinedButton(
                            onClick = {
                                clearKeyboard()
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
                                .height(48.dp)
                                .testTag("google_sign_in_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "تسجيل الدخول بحساب Google",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
