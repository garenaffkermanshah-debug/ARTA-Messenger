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
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.providers.OTP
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

private enum class AuthStage { PHONE, OTP }

@Composable
private fun CyrusApp() {
    var phone by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("+98") }
    var otp by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf(AuthStage.PHONE) }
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
                    SignedInScreen(
                        phone = countryCode + phone,
                        onSignOut = {
                            scope.launch {
                                runCatching { SupabaseProvider.client.auth.signOut() }
                                signedIn = false
                                stage = AuthStage.PHONE
                                otp = ""
                                message = null
                            }
                        }
                    )
                } else {
                    Column(
                        Modifier.fillMaxWidth().align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BrandMark()
                        Spacer(Modifier.height(28.dp))
                        Text(
                            if (stage == AuthStage.PHONE) "به CYRUS خوش آمدی" else "تأیید شماره همراه",
                            color = TextMain, fontSize = 25.sp, fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(9.dp))
                        Text(
                            if (stage == AuthStage.PHONE) "برای شروع، شماره تلفنت را وارد کن"
                            else "کد شش‌رقمی ارسال‌شده را وارد کن",
                            color = TextMuted, fontSize = 14.sp
                        )
                        Spacer(Modifier.height(34.dp))

                        if (stage == AuthStage.PHONE) {
                            Text("شماره تلفن", color = TextMain, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
                                    .background(Panel).border(1.dp, Color(0xFF303744), RoundedCornerShape(17.dp))
                                    .padding(horizontal = 15.dp, vertical = 17.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    BasicTextField(
                                        value = countryCode,
                                        onValueChange = { countryCode = it.filter { c -> c.isDigit() || c == '+' }.take(4) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        textStyle = TextStyle(color = Gold, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.width(48.dp)
                                    )
                                    Box(Modifier.width(1.dp).height(25.dp).background(Color(0xFF3A414D)))
                                    Spacer(Modifier.width(14.dp))
                                    BasicTextField(
                                        value = phone,
                                        onValueChange = { phone = it.filter(Char::isDigit).take(13) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        textStyle = TextStyle(color = TextMain, fontSize = 17.sp),
                                        modifier = Modifier.weight(1f),
                                        decorationBox = { inner ->
                                            if (phone.isEmpty()) Text("912 000 0000", color = Color(0xFF68717E), fontSize = 16.sp)
                                            inner()
                                        }
                                    )
                                }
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
                                stage = AuthStage.PHONE
                                otp = ""
                                message = null
                            }) {
                                Text("ویرایش شماره  " + countryCode + phone, color = Gold, fontSize = 13.sp)
                            }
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
                                        val fullPhone = countryCode + phone
                                        if (stage == AuthStage.PHONE) {
                                            if (!countryCode.startsWith("+") || phone.length !in 8..13) {
                                                message = "شماره تلفن را با کد کشور درست وارد کن."
                                            } else {
                                                SupabaseProvider.client.auth.signInWith(OTP) { phone = fullPhone }
                                                stage = AuthStage.OTP
                                                message = "کد تأیید ارسال شد. پیامک را بررسی کن."
                                            }
                                        } else {
                                            if (otp.length != 6) {
                                                message = "کد باید دقیقاً ۶ رقم باشد."
                                            } else {
                                                SupabaseProvider.client.auth.verifyPhoneOtp(
                                                    type = OtpType.Phone.SMS,
                                                    phone = fullPhone,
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
                            enabled = !busy && (if (stage == AuthStage.PHONE) phone.length >= 8 else otp.length == 6),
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
                                if (stage == AuthStage.PHONE) "دریافت کد ورود" else "تأیید و ورود",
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
                                        SupabaseProvider.client.auth.signInWith(OTP) { phone = countryCode + phone }
                                        message = "کد تازه ارسال شد."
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
    ) {
        Text("C", color = Ink, fontSize = 43.sp, fontWeight = FontWeight.Black)
    }
    Spacer(Modifier.height(13.dp))
    Text("CYRUS", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
}

@Composable
private fun SignedInScreen(phone: String, onSignOut: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(top = 90.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BrandMark()
        Spacer(Modifier.height(30.dp))
        Text("ورود با موفقیت انجام شد", color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(phone, color = TextMuted, fontSize = 14.sp)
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
