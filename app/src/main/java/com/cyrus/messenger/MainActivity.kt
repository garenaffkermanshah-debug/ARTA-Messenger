package com.cyrus.messenger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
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
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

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
private enum class MainTab(val label: String) {
    CHATS("گفتگوها"), PEOPLE("یاران"), SEARCH("جستجو"), SETTINGS("تنظیمات")
}

@Serializable
private data class ProfileRow(
    val id: String,
    val username: String? = null,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val bio: String = ""
)
@Serializable
private data class ConversationRow(
    val id: String,
    val kind: String = "direct",
    val title: String? = null,
    @SerialName("created_by") val createdBy: String
)
@Serializable
private data class MemberRow(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("user_id") val userId: String,
    val role: String = "member"
)
@Serializable
private data class MessageRow(
    val id: String = UUID.randomUUID().toString(),
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("sender_id") val senderId: String,
    val body: String,
    @SerialName("message_type") val messageType: String = "text"
)

private object CyrusRepository {
    private val db get() = SupabaseProvider.client.postgrest

    suspend fun ensureProfile(email: String) {
        val user = SupabaseProvider.client.auth.currentUserOrNull()
            ?: error("نشست کاربری پیدا نشد؛ دوباره وارد شو.")
        val existing = db["profiles"].select {
            filter { eq("id", user.id) }
        }.decodeList<ProfileRow>().firstOrNull()
        if (existing != null) return

        // The database accepts 6-15 alphanumeric characters for usernames.
        // Use a stable UUID-derived value and never overwrite an existing profile.
        val username = user.id.replace("-", "").take(15)
        db["profiles"].insert(ProfileRow(
            id = user.id,
            username = username,
            displayName = email.substringBefore("@")
        ))
    }

    suspend fun people(): List<ProfileRow> =
        db["profiles"].select().decodeList<ProfileRow>()

    suspend fun conversations(userId: String): List<Pair<ConversationRow, String>> {
        val members = db["conversation_members"].select().decodeList<MemberRow>()
            .filter { it.userId == userId }
        val all = db["conversations"].select().decodeList<ConversationRow>()
        return members.mapNotNull { m -> all.firstOrNull { it.id == m.conversationId } }
            .map { it to it.id }
    }

    suspend fun messages(conversationId: String): List<MessageRow> =
        db["messages"].select().decodeList<MessageRow>()
            .filter { it.conversationId == conversationId }

    suspend fun startDirectChat(myId: String, otherId: String): String {
        val id = UUID.randomUUID().toString()
        db["conversations"].insert(ConversationRow(id = id, createdBy = myId))
        db["conversation_members"].insert(MemberRow(id, myId, "owner"))
        db["conversation_members"].insert(MemberRow(id, otherId, "member"))
        return id
    }

    suspend fun sendMessage(conversationId: String, senderId: String, body: String) {
        db["messages"].insert(MessageRow(conversationId = conversationId, senderId = senderId, body = body))
    }
}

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
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF151923), Ink, Color(0xFF08090D)))).systemBarsPadding()) {
                if (signedIn) {
                    MainMessenger(email, initialStatus = message, onSignOut = {
                        scope.launch {
                            runCatching { SupabaseProvider.client.auth.signOut() }
                            signedIn = false; stage = AuthStage.EMAIL; otp = ""; message = null
                        }
                    })
                } else {
                    Column(
                        Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BrandMark()
                        Spacer(Modifier.height(26.dp))
                        Text(if (stage == AuthStage.EMAIL) "به CYRUS خوش آمدی" else "تأیید ایمیل", color = TextMain, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(9.dp))
                        Text(if (stage == AuthStage.EMAIL) "ایمیل خود را وارد کن تا کد ورود برایت ارسال شود" else "کد شش‌رقمی ارسال‌شده به ایمیلت را وارد کن", color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(30.dp))
                        AuthField(if (stage == AuthStage.EMAIL) email else otp, { if (stage == AuthStage.EMAIL) email = it.take(254) else otp = it.filter(Char::isDigit).take(6) }, if (stage == AuthStage.EMAIL) "آدرس ایمیل" else "کد شش‌رقمی", if (stage == AuthStage.EMAIL) KeyboardType.Email else KeyboardType.NumberPassword)
                        message?.let { Spacer(Modifier.height(12.dp)); Text(it, color = ErrorRed, fontSize = 12.sp, textAlign = TextAlign.Center) }
                        Spacer(Modifier.height(22.dp))
                        Button(
                            onClick = {
                                message = null
                                if (!SupabaseProvider.isConfigured) { message = "اتصال Supabase تنظیم نشده است."; return@Button }
                                scope.launch {
                                    busy = true
                                    try {
                                        if (stage == AuthStage.EMAIL) {
                                            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) message = "آدرس ایمیل معتبر وارد کن."
                                            else {
                                                SupabaseProvider.client.auth.signInWith(OTP) { this.email = email }
                                                stage = AuthStage.OTP
                                                message = "کد ورود ارسال شد؛ پوشه Spam را هم بررسی کن."
                                            }
                                        } else if (otp.length != 6) message = "کد باید دقیقاً ۶ رقم باشد."
                                        else {
                                            // OTP verification is the authentication boundary.
                                            // Do not keep the user on the login screen if profile setup fails.
                                            SupabaseProvider.client.auth.verifyEmailOtp(type = OtpType.Email.EMAIL, email = email, token = otp)
                                            signedIn = true
                                            message = null
                                            try {
                                                CyrusRepository.ensureProfile(email)
                                            } catch (profileError: Exception) {
                                                message = "ورود موفق بود؛ تکمیل پروفایل با خطا روبه‌رو شد: " +
                                                    (profileError.message?.take(100) ?: "خطای نامشخص")
                                            }
                                        }
                                    } catch (e: Exception) { message = e.message?.take(180) ?: "ارتباط با سرور برقرار نشد." }
                                    finally { busy = false }
                                }
                            },
                            enabled = !busy && (if (stage == AuthStage.EMAIL) email.isNotBlank() else otp.length == 6),
                            modifier = Modifier.fillMaxWidth().height(55.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)
                        ) {
                            if (busy) CircularProgressIndicator(Modifier.size(21.dp), color = Ink)
                            else Text(if (stage == AuthStage.EMAIL) "ارسال کد به ایمیل" else "تأیید کد و ورود", fontWeight = FontWeight.Bold)
                        }
                        if (stage == AuthStage.OTP) TextButton(onClick = { stage = AuthStage.EMAIL; otp = ""; message = null }) { Text("ویرایش ایمیل", color = Gold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthField(value: String, onChange: (String) -> Unit, label: String, type: KeyboardType) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = TextMain, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = type),
                textStyle = TextStyle(color = TextMain, fontSize = 16.sp),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).padding(17.dp),
                decorationBox = { inner -> Box { if (value.isEmpty()) Text(if (type == KeyboardType.Email) "name@example.com" else "••••••", color = TextMuted); inner() } }
            )
        }
    }
}

@Composable
private fun MainMessenger(email: String, initialStatus: String? = null, onSignOut: () -> Unit) {
    val userId = remember { SupabaseProvider.client.auth.currentUserOrNull()?.id.orEmpty() }
    var tab by remember { mutableStateOf(MainTab.CHATS) }
    var people by remember { mutableStateOf<List<ProfileRow>>(emptyList()) }
    var chats by remember { mutableStateOf<List<Pair<ConversationRow, String>>>(emptyList()) }
    var selectedChat by remember { mutableStateOf<String?>(null) }
    var selectedUser by remember { mutableStateOf<ProfileRow?>(null) }
    var messages by remember { mutableStateOf<List<MessageRow>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(initialStatus) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            loading = true; status = null
            try {
                people = CyrusRepository.people().filter { it.id != userId }
                chats = CyrusRepository.conversations(userId)
                selectedChat?.let { messages = CyrusRepository.messages(it) }
            } catch (e: Exception) { status = e.message?.take(150) ?: "دریافت اطلاعات ناموفق بود." }
            finally { loading = false }
        }
    }
    LaunchedEffect(userId) { refresh() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("CYRUS", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            Text(if (selectedChat != null) "گفتگو" else tab.label, color = TextMain, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { refresh() }) { Text("تازه‌سازی", color = Gold, fontSize = 11.sp) }
        }
        status?.let { Text(it, color = ErrorRed, modifier = Modifier.padding(horizontal = 16.dp), fontSize = 12.sp) }
        if (selectedChat != null) {
            TextButton(onClick = { selectedChat = null; selectedUser = null; refresh() }) { Text("بازگشت به گفتگوها", color = Gold) }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), reverseLayout = false) {
                items(messages) { msg ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.senderId == userId) Arrangement.Start else Arrangement.End) {
                        Surface(color = if (msg.senderId == userId) Color(0xFF493B27) else Panel, shape = RoundedCornerShape(14.dp)) {
                            Text(msg.body, color = TextMain, modifier = Modifier.padding(12.dp))
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(draft, { draft = it }, modifier = Modifier.weight(1f).background(Panel, RoundedCornerShape(20.dp)).padding(14.dp), textStyle = TextStyle(color = TextMain))
                Button(onClick = {
                    val text = draft.trim(); val chatId = selectedChat
                    if (text.isNotEmpty() && chatId != null) scope.launch {
                        try { CyrusRepository.sendMessage(chatId, userId, text); draft = ""; messages = CyrusRepository.messages(chatId) }
                        catch (e: Exception) { status = e.message?.take(150) }
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)) { Text("ارسال") }
            }
        } else {
            when (tab) {
                MainTab.CHATS -> {
                    if (chats.isEmpty()) EmptyState("هنوز گفتگویی نداری", "از بخش یاران یک نفر را انتخاب کن و گفتگو را شروع کن.")
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        items(chats) { item ->
                            ListRow("گفتگوی CYRUS", item.first.title ?: "گفتگوی شخصی", "برای مشاهده پیام‌ها بزن") {
                                selectedChat = item.second
                                scope.launch { runCatching { messages = CyrusRepository.messages(item.second) }.onFailure { status = it.message } }
                            }
                        }
                    }
                }
                MainTab.PEOPLE -> {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        items(people) { person ->
                            ListRow(person.displayName.ifBlank { person.username ?: "کاربر CYRUS" }, "@" + (person.username ?: "user"), person.bio.ifBlank { "عضو جامعه CYRUS" }) { selectedUser = person
                                scope.launch {
                                    try {
                                        val existing = CyrusRepository.conversations(userId).firstOrNull { pair ->
                                            val members = SupabaseProvider.client.postgrest["conversation_members"].select().decodeList<MemberRow>()
                                            members.any { it.conversationId == pair.second && it.userId == person.id }
                                        }
                                        val chatId = existing?.second ?: CyrusRepository.startDirectChat(userId, person.id)
                                        selectedChat = chatId; messages = CyrusRepository.messages(chatId)
                                    } catch (e: Exception) { status = e.message?.take(150) }
                                }
                            }
                        }
                    }
                }
                MainTab.SEARCH -> {
                    AuthField(query, { query = it }, "جستجوی نام یا نام کاربری", KeyboardType.Text)
                    val found = people.filter { query.isBlank() || it.displayName.contains(query, true) || (it.username ?: "").contains(query, true) }
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) { items(found) { p ->
                        ListRow(p.displayName.ifBlank { "کاربر CYRUS" }, "@" + (p.username ?: ""), "شروع گفتگو") {
                            scope.launch {
                                try { val id = CyrusRepository.startDirectChat(userId, p.id); selectedChat = id; messages = emptyList() }
                                catch (e: Exception) { status = e.message?.take(150) }
                            }
                        }
                    } }
                }
                MainTab.SETTINGS -> {
                    Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        BrandMark()
                        Spacer(Modifier.height(18.dp))
                        Text(email, color = TextMain)
                        Spacer(Modifier.height(8.dp))
                        Text("حساب کاربری CYRUS", color = TextMuted)
                        Spacer(Modifier.height(28.dp))
                        OutlinedButton(onClick = onSignOut, colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)) { Text("خروج از حساب") }
                    }
                }
            }
        }
        NavigationBar(containerColor = Color(0xFF10141B)) {
            MainTab.entries.forEach { item ->
                val icon = when (item) {
                    MainTab.CHATS -> Icons.Filled.Chat
                    MainTab.PEOPLE -> Icons.Filled.Group
                    MainTab.SEARCH -> Icons.Filled.Search
                    MainTab.SETTINGS -> Icons.Filled.Settings
                }
                NavigationBarItem(selected = tab == item && selectedChat == null, onClick = { selectedChat = null; tab = item; if (item == MainTab.PEOPLE || item == MainTab.CHATS) refresh() }, icon = { Icon(icon, contentDescription = item.label) }, label = { Text(item.label, fontSize = 10.sp) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Gold, selectedTextColor = Gold, indicatorColor = Color(0xFF332A1D), unselectedIconColor = TextMuted, unselectedTextColor = TextMuted))
            }
        }
    }
}

@Composable
private fun ListRow(title: String, subtitle: String, detail: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 13.dp)) {
        Text(title, color = TextMain, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Spacer(Modifier.height(3.dp))
        Text(subtitle, color = Gold, fontSize = 12.sp)
        Text(detail, color = TextMuted, fontSize = 11.sp)
    }
    HorizontalDivider(color = Color(0xFF242B35))
}

@Composable
private fun EmptyState(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().padding(35.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(detail, color = TextMuted, textAlign = TextAlign.Center, fontSize = 13.sp)
    }
}

@Composable
private fun BrandMark() {
    Text("CYRUS", color = Gold, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
    Text("پیام‌رسان قدرتمند ایرانی", color = TextMuted, fontSize = 12.sp)
}
