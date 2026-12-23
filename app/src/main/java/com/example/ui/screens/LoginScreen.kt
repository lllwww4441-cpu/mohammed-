package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ShopSettings
import com.example.ui.components.ShopLogoAvatar
import com.example.ui.theme.*

@Composable
fun LoginScreen(
    shopSettings: ShopSettings = ShopSettings(),
    isAuthenticating: Boolean,
    isFirebaseConfigured: Boolean,
    isGoogleConfigured: Boolean,
    onGoogleSignInClick: () -> Unit,
    onEmailSignIn: (String, String) -> Unit,
    onEmailSignUp: (String, String) -> Unit,
    onPasswordReset: (String) -> Unit
) {
    val shopName = shopSettings.shopName.ifBlank { "الأصيل فون" }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(NavyDeep, NavyMid, RoyalBlue)
                )
            )
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardWhite,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ShopLogoAvatar(shopSettings = shopSettings, sizeDp = 72.dp)

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = shopName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkInk,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "نظام المحاسبة والكاشير والصيانة المتكامل (ر.ي)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onGoogleSignInClick,
                    enabled = !isAuthenticating && isGoogleConfigured,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NavyDeep,
                        contentColor = GoldPrimary,
                        disabledContainerColor = NavyDeep.copy(alpha = 0.6f),
                        disabledContentColor = GoldPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("login_drive_button")
                ) {
                    if (isAuthenticating) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "جاري تسجيل الدخول بحساب Google...",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "متابعة باستخدام حساب Google",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!isFirebaseConfigured) {
                    Text(
                        text = "تعذرت تهيئة Firebase. تحقق من ملف google-services.json وإعداد Google Services.",
                        color = DangerRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                } else if (!isGoogleConfigured) {
                    Text(
                        text = "تعذر العثور على معرّف Google Web Client. تحقق من إعدادات Google Services.",
                        color = MutedText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                HorizontalDivider(color = CardBorder)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "أو البريد الإلكتروني",
                    fontWeight = FontWeight.Bold,
                    color = NavyDeep
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    enabled = !isAuthenticating && isFirebaseConfigured,
                    label = { Text("البريد الإلكتروني") },
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Email
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("login_email_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    enabled = !isAuthenticating && isFirebaseConfigured,
                    label = { Text("كلمة المرور") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Password
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onEmailSignIn(email, password) },
                    enabled = !isAuthenticating && isFirebaseConfigured &&
                        email.isNotBlank() && password.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NavyDeep,
                        contentColor = GoldPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("login_email_button")
                ) {
                    Text("تسجيل الدخول بالبريد", fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = { onEmailSignUp(email, password) },
                        enabled = !isAuthenticating && isFirebaseConfigured &&
                            email.isNotBlank() && password.length >= 6,
                        modifier = Modifier.testTag("signup_email_button")
                    ) {
                        Text("إنشاء حساب", color = NavyDeep)
                    }
                    TextButton(
                        onClick = { onPasswordReset(email) },
                        enabled = !isAuthenticating && isFirebaseConfigured && email.isNotBlank(),
                        modifier = Modifier.testTag("password_reset_button")
                    ) {
                        Text("نسيت كلمة المرور؟", color = NavyDeep)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VaultBlueSoft,
                    border = BorderStroke(1.dp, VaultBlue.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = RoyalBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "تُحفظ العمليات محليًا وتتم مزامنتها سحابيًا بعد تسجيل الدخول بحسابك، مع دعم النسخ الاحتياطي المشفّر AES-256.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NavyDeep,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
