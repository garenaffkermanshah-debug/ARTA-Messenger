package com.cyrus.messenger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.providers.builtin.OTP
import kotlinx.coroutines.launch

private val Ink = Color(0xFF090B10)
private val Panel = Color(0xFF141820)
private val Gold = Color(0xFFC9A76A)
private val TextMain = Color(0xFFF4F1E9)
private val TextMuted = Color(0xFF9299A5)
private val ErrorRed = Color(0xFFFF7777)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(9, 11, 16)
        window.navigationBarColor = android.graphics.Color.rgb(9, 11, 16)
        setContent { CyrusApp() }
    }
}

private enum class AuthStage { EMAIL, OTP }

@Composable
private fun CyrusApp() {
    var email by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf(AuthStage.EMAIL) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var signedIn by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Gold,
        onPrimary = Ink, onBackground = TextMain, onSurface = TextMain
    )) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF151923), Ink, Color(0xFF08090D))))
                    .systemBarsPadding()
                    .padding(horizontal = 24.dp)
            ) {
                if (signedIn) {
                    SignedInScreen(email = email, onSignOut = {
                        scope.launch {
                            runCatching { SupabaseProvider.client.auth.signOut() }
                            signedIn = false
                            stage = AuthStage.EMAIL
                            otp = ""
                            message = null
                        }
                    })
                } else {
                    Column(
                        Modifier.fillMaxWidth().align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BrandMark()
                        Spacer(Modifier.height(28.dp))
                        Text(
                            if (stage == AuthStage.EMAIL) "به CYRUS خوش آمدی" else "تأیید ایمیل",
                            color = TextMain, fontSize = 25.sp, fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(9.dp))
                        Text(
                            if (stage == AuthStage.EMAIL) "ایمیل خود را وارد کن تا کد ورود برایت ارسال شود"
                            else "کد شش‌رقمی ارسال‌شده به ایمیلت را وارد کن",
                            color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(34.dp))

                        if (stage == AuthStage.EMAIL) {
                            Text("آدرس ایمیل", color = TextMain, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                BasicTextField(
                                    value = email,
                                    onValueChange = { email = it.trim().take(254) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    textStyle = TextStyle(color = TextMain, fontSize = 16.sp),
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
                                        .background(Panel).border(1.dp, Color(0xFF303744), RoundedCornerShape(17.dp))
                                        .padding(horizontal = 16.dp, vertical = 18.dp),
                                    decorationBox = { inner ->
                                        if (email.isEmpty()) Text("name@example.com", color = Color(0xFF68717E), fontSize = 15.sp)
                                        inner()
                                    }
                                )
                            }
                        } else {
                            Text("کد تأیید", color = TextMain, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                BasicTextField(
                                    value = otp,
                                    onValueChange = { otp = it.filter(Char::isDigit).take(6) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    textStyle = TextStyle(
                                        color = TextMain, fontSize = 25.sp, letterSpacing = 12.sp,
                                        textAlign = TextAlign.Center, fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
                                        .background(Panel).border(1.dp, Color(0xFF303744), RoundedCornerShape(17.dp))
                                        .padding(vertical = 18.dp, horizontal = 16.dp),
                                    decorationBox = { inner ->
                                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            if (otp.isEmpty()) Text("••••••", color = Color(0xFF59616D), fontSize = 22.sp)
                                            inner()
                                        }
                                    }
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = {
                                stage = AuthStage.EMAIL
                                otp = ""
                                message = null
                            }) { Text("ویرایش ایمیل  $email", color = Gold, fontSize = 13.sp) }
                        }

                        message?.let {
                            Spacer(Modifier.height(14.dp))
                            Text(it, color = ErrorRed, fontSize = 12.sp, textAlign = TextAlign.Center)
                        }

                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = {
                                message = null
                                if (!SupabaseProvider.isConfigured) {
                                    message = "اتصال Supabase هنوز تنظیم نشده است."
                                    return@Button
                                }
                                scope.launch {
                                    busy = true
                                    try {
                                        if (stage == AuthStage.EMAIL) {
                                            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                                                message = "آدرس ایمیل معتبر وارد کن."
                                            } else {
                                                SupabaseProvider.client.auth.signInWith(OTP) { this.email = email }
                                                stage = AuthStage.OTP
                                                message = "کد ورود به ایمیلت ارسال شد. پوشه Spam را هم بررسی کن."
                                            }
                                        } else {
                                            if (otp.length != 6) {
                                                message = "کد باید دقیقاً ۶ رقم باشد."
                                            } else {
                                                SupabaseProvider.client.auth.verifyEmailOtp(
                                                    type = OtpType.Email.EMAIL,
                                                    email = email,
                                                    token = otp
                                                )
                                                signedIn = true
                                            }
                                        }
                                    } catch (e: Exception) {
                                        message = e.message?.take(180) ?: "ارتباط با سرور برقرار نشد. دوباره تلاش کن."
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                            enabled = !busy && (if (stage == AuthStage.EMAIL) email.isNotBlank() else otp.length == 6),
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(17.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Gold, contentColor = Ink,
                                disabledContainerColor = Color(0xFF65563D),
                                disabledContentColor = Color(0xFFB7AA91)
                            )
                        ) {
                            if (busy) CircularProgressIndicator(Modifier.size(22.dp), color = Ink, strokeWidth = 2.dp)
                            else Text(
                                if (stage == AuthStage.EMAIL) "ارسال کد به ایمیل" else "تأیید کد و ورود",
                                fontSize = 16.sp, fontWeight = FontWeight.Bold
                            )
                        }

                        if (stage == AuthStage.OTP) {
                            Spacer(Modifier.height(8.dp))
                            TextButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    message = null
                                    try {
                                        SupabaseProvider.client.auth.signInWith(OTP) { this.email = email }
                                        message = "درخواست ارسال کد تازه ثبت شد. ایمیلت را بررسی کن."
                                    } catch (e: Exception) {
                                        message = e.message?.take(180) ?: "ارسال دوباره کد ناموفق بود."
                                    } finally {
                                        busy = false
                                    }
                                }
                            }) { Text("ارسال دوباره کد", color = Gold) }
                        }

                        Spacer(Modifier.height(28.dp))
                        Text(
                            "با ادامه، با شرایط استفاده و حریم خصوصی CYRUS موافقت می‌کنی.",
                            color = Color(0xFF69717D), fontSize = 11.sp,
                            textAlign = TextAlign.Center, lineHeight = 18.sp
                        )
                    }
                }
                Text(
                    "CYRUS  •  ارتباطی امن و ساده",
                    color = Color(0xFF59616D), fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun BrandMark() {
    Box(
        Modifier.size(82.dp).clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFFE1C58F), Color(0xFF8D6C3D))))
            .border(1.dp, Color(0xFFE9D4AB), CircleShape),
        contentAlignment = Alignment.Center
    ) { Text("C", color = Ink, fontSize = 43.sp, fontWeight = FontWeight.Black) }
    Spacer(Modifier.height(13.dp))
    Text("CYRUS", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
}

@Composable
private fun SignedInScreen(email: String, onSignOut: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 90.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BrandMark()
        Spacer(Modifier.height(30.dp))
        Text("ورود با موفقیت انجام شد", color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(email, color = TextMuted, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        Text(
            "حساب کاربری CYRUS ایجاد شد. مرحله بعد، ساخت صفحه گفتگوها و امکانات پیام‌رسان است.",
            color = TextMuted, fontSize = 13.sp, lineHeight = 22.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        OutlinedButton(
            onClick = onSignOut, shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)
        ) { Text("خروج از حساب") }
    }
}
