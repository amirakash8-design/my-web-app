package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AdminSettings
import com.example.data.DepositRequest
import com.example.data.DepositStatus
import com.example.data.GameMode
import com.example.data.RoundScoreRecord
import com.example.data.formatUsdt
import com.example.game.HazariEngine
import com.example.game.PlayerSeat
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldButton
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.GoldGlow
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.GoldTextDark
import com.example.ui.theme.ModalAdminBg
import com.example.ui.theme.ModalEmerald
import com.example.ui.theme.TextWhite
import com.example.ui.theme.UrgentRed
import com.example.ui.theme.UrgentRedLight

@Composable
private fun hazariTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GoldGlow,
    unfocusedBorderColor = EmeraldBorder,
    focusedTextColor = TextWhite,
    unfocusedTextColor = TextWhite,
    focusedContainerColor = Color(0x80000000),
    unfocusedContainerColor = Color(0x80000000),
    cursorColor = GoldGlow,
    focusedPlaceholderColor = EmeraldSoftText.copy(alpha = 0.5f),
    unfocusedPlaceholderColor = EmeraldSoftText.copy(alpha = 0.5f)
)

/**
 * Guards against duplicate keystroke/IME dispatch bugs (common on web streaming emulators
 * and certain mobile/password keyboards where pressing a key once emits two identical chars).
 */
internal class DeduplicatingInputTransformation(
    private val maxLength: Int? = null,
    private val minRepeatMs: Long = 120L,
    private val clockMs: () -> Long = { SystemClock.uptimeMillis() }
) : InputTransformation {
    private var lastChar: Char? = null
    private var lastTimeMs: Long = -1L

    @OptIn(ExperimentalFoundationApi::class)
    override fun TextFieldBuffer.transformInput() {
        val now = clockMs()
        if (changes.changeCount == 1) {
            val range = changes.getRange(0)
            val origRange = changes.getOriginalRange(0)
            val origLen = origRange.max - origRange.min
            val newLen = range.max - range.min
            val addedLen = newLen - origLen
            val seq = asCharSequence()

            when {
                addedLen < 0 -> {
                    lastChar = null
                    lastTimeMs = -1L
                }
                origLen == 0 && newLen == 2 -> {
                    val c0 = seq[range.min]
                    val c1 = seq[range.min + 1]
                    if (c0 == c1) {
                        replace(range.min + 1, range.max, "")
                        lastChar = c0
                        lastTimeMs = now
                    } else {
                        lastChar = c1
                        lastTimeMs = now
                    }
                }
                addedLen == 1 && newLen >= 1 -> {
                    val appendedIdx = range.max - 1
                    val ch = seq[appendedIdx]
                    val prevMatches = appendedIdx > 0 && seq[appendedIdx - 1] == ch
                    val isRapidDuplicate = prevMatches &&
                        ch == lastChar &&
                        lastTimeMs >= 0L &&
                        (now - lastTimeMs) in 0L..minRepeatMs
                    if (isRapidDuplicate) {
                        revertAllChanges()
                    } else {
                        lastChar = ch
                        lastTimeMs = now
                    }
                }
                else -> {
                    if (newLen > 0) {
                        lastChar = seq[range.max - 1]
                        lastTimeMs = now
                    }
                }
            }
        }

        if (maxLength != null && length > maxLength) {
            revertAllChanges()
        }
    }
}

private val PinMaskOutputTransformation = OutputTransformation {
    if (length > 0) {
        replace(0, length, "•".repeat(length))
    }
}

@Composable
fun GmailLoginModal(
    onDismiss: () -> Unit,
    onSubmit: (email: String, name: String) -> Unit
) {
    val emailState = rememberTextFieldState("player.bd@gmail.com")
    val nameState = rememberTextFieldState("রাফি আহমেদ")
    val emailGuard = remember { DeduplicatingInputTransformation() }
    val nameGuard = remember { DeduplicatingInputTransformation() }

    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = GoldMain.copy(alpha = 0.55f),
            cornerRadius = 26,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.GppGood, contentDescription = null, tint = GoldLight)
                        Text("জিমেইল লগইন", style = MaterialTheme.typography.titleLarge, color = TextWhite)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = EmeraldSoftText)
                    }
                }
                Text(
                    "আপনার জিমেইল অ্যাকাউন্ট দিয়ে প্রবেশ করুন (ডেমো লগইন):",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldSoftText.copy(alpha = 0.85f)
                )
                OutlinedTextField(
                    state = emailState,
                    placeholder = { Text("example@gmail.com") },
                    inputTransformation = emailGuard,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = hazariTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("gmail_email_input")
                )
                OutlinedTextField(
                    state = nameState,
                    placeholder = { Text("আপনার নাম") },
                    inputTransformation = nameGuard,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = hazariTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("gmail_name_input")
                )
                Spacer(Modifier.height(4.dp))
                GoldMetallicButton(
                    text = "লগইন নিশ্চিত করুন",
                    onClick = { onSubmit(emailState.text.toString(), nameState.text.toString()) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "gmail_submit_button"
                )
            }
        }
    }
}

@Composable
fun DepositModal(
    adminSettings: AdminSettings,
    onDismiss: () -> Unit,
    onSubmit: (currency: String, amount: String, txId: String) -> Unit,
    onCopied: (String) -> Unit
) {
    var currency by remember { mutableStateOf("USDT") }
    val amountState = rememberTextFieldState("10")
    val txIdState = rememberTextFieldState("")
    val amountGuard = remember { DeduplicatingInputTransformation() }
    val txIdGuard = remember { DeduplicatingInputTransformation() }
    val clipboard = LocalClipboardManager.current
    val address = if (currency == "USDT") adminSettings.usdtWalletAddress else adminSettings.bdtPaymentNumber

    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = GoldMain.copy(alpha = 0.6f),
            cornerRadius = 26,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = GoldLight)
                        Text("ডেমো ডিপোজিট", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = EmeraldSoftText)
                    }
                }

                // Currency Toggle: USDT first, Bangladeshi Taka (BDT) second
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("USDT", "BDT").forEach { curr ->
                        val active = currency == curr
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) GoldMain else Color(0x66000000),
                            border = BorderStroke(1.dp, if (active) GoldLight else EmeraldBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { currency = curr }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (curr == "USDT") "USDT (BEP-20)" else "বাংলাদেশি টাকা (৳)",
                                    color = if (active) GoldTextDark else TextWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (curr == "USDT") 13.sp else 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Admin Wallet Address / bKash-Nagad Number Box
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x80000000),
                    border = BorderStroke(1.dp, EmeraldBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (currency == "USDT") {
                                    "অ্যাডমিন USDT ওয়ালেট (ডেমো):"
                                } else {
                                    "অ্যাডমিন বিকাশ / নগদ নম্বর (ডেমো):"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSoftText
                            )
                            Text(
                                address,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(address))
                                onCopied(
                                    if (currency == "USDT") "ওয়ালেট ঠিকানা কপি হয়েছে!" else "পেমেন্ট নম্বর কপি হয়েছে!"
                                )
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "কপি করুন", tint = GoldLight, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                OutlinedTextField(
                    state = amountState,
                    label = {
                        Text(
                            text = if (currency == "USDT") "পরিমাণ (USDT)" else "পরিমাণ (বাংলাদেশি টাকা ৳)",
                            color = EmeraldSoftText
                        )
                    },
                    inputTransformation = amountGuard,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    shape = RoundedCornerShape(12.dp),
                    colors = hazariTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("deposit_amount_input")
                )

                OutlinedTextField(
                    state = txIdState,
                    label = { Text("ট্রানজেকশন আইডি (TxID)", color = EmeraldSoftText) },
                    placeholder = {
                        Text(if (currency == "USDT") "যেমন: TX984210..." else "যেমন: BKX72910...")
                    },
                    inputTransformation = txIdGuard,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done
                    ),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    shape = RoundedCornerShape(12.dp),
                    colors = hazariTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("deposit_txid_input")
                )

                Text(
                    "নোট: এটি একটি ডেমো সিস্টেম। রিকোয়েস্ট পাঠানোর পর অ্যাডমিন প্যানেল থেকে (পিন: 1234) এপ্রুভ করলে ব্যালেন্স যোগ হবে।",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = GoldLight.copy(alpha = 0.8f)
                )

                GoldMetallicButton(
                    text = "ডিপোজিট রিকোয়েস্ট পাঠান",
                    onClick = { onSubmit(currency, amountState.text.toString(), txIdState.text.toString()) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "deposit_submit_button"
                )
            }
        }
    }
}

@Composable
fun AdminPinModal(
    errorMessage: String?,
    onDismiss: () -> Unit,
    onVerify: (String) -> Unit
) {
    val pinState = rememberTextFieldState("")
    val pinGuard = remember { DeduplicatingInputTransformation(maxLength = 8) }
    var showPin by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = GoldMain.copy(alpha = 0.65f),
            cornerRadius = 26,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(GoldMain.copy(alpha = 0.2f))
                        .border(1.dp, GoldLight.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = GoldLight, modifier = Modifier.size(24.dp))
                }
                Text("অ্যাডমিন লগইন", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                Text(
                    "শুধুমাত্র অ্যাডমিনের জন্য গোপন পিন দিন",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldSoftText.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
                OutlinedTextField(
                    state = pinState,
                    placeholder = { Text("গোপন পিন লিখুন (1234)") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    inputTransformation = pinGuard,
                    outputTransformation = if (showPin) null else PinMaskOutputTransformation,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    onKeyboardAction = { onVerify(pinState.text.toString()) },
                    trailingIcon = {
                        IconButton(onClick = { showPin = !showPin }) {
                            Icon(
                                imageVector = if (showPin) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPin) "পিন লুকান" else "পিন দেখুন",
                                tint = EmeraldSoftText
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = hazariTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("admin_pin_input")
                )
                if (errorMessage != null) {
                    Text(errorMessage, color = UrgentRedLight, style = MaterialTheme.typography.bodyMedium)
                }

                // Built-in numeric keypad avoids IME/emulator double-keystroke issues completely
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("C", "0", "DEL")
                    )
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { key ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (key == "C" || key == "DEL") Color(0x66000000) else Color(0x88000000),
                                    border = BorderStroke(1.dp, EmeraldBorder.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag(
                                            when (key) {
                                                "C" -> "pin_key_clear"
                                                "DEL" -> "pin_key_backspace"
                                                else -> "pin_key_$key"
                                            }
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            when (key) {
                                                "C" -> pinState.edit { replace(0, length, "") }
                                                "DEL" -> pinState.edit {
                                                    if (length > 0) replace(length - 1, length, "")
                                                }
                                                else -> pinState.edit {
                                                    if (length < 8) replace(length, length, key)
                                                }
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "DEL") {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "মুছুন",
                                                tint = GoldLight,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Text(
                                                text = key,
                                                color = if (key == "C") UrgentRedLight else TextWhite,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 18.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x73000000),
                        border = BorderStroke(1.dp, EmeraldBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("বাতিল", color = EmeraldSoftText, fontWeight = FontWeight.Bold)
                        }
                    }
                    GoldMetallicButton(
                        text = "প্রবেশ করুন",
                        onClick = { onVerify(pinState.text.toString()) },
                        modifier = Modifier.weight(1f),
                        testTag = "admin_pin_submit"
                    )
                }
            }
        }
    }
}

@Composable
fun AdminPanelModal(
    settings: AdminSettings,
    requests: List<DepositRequest>,
    onDismiss: () -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    onSaveSettings: (usdtAddr: String, bdtNumber: String, pin: String) -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0 = Requests, 1 = Settings
    val usdtAddrState = rememberTextFieldState(settings.usdtWalletAddress)
    val bdtNumberState = rememberTextFieldState(settings.bdtPaymentNumber)
    val newPinState = rememberTextFieldState(settings.adminPin)
    val usdtAddrGuard = remember { DeduplicatingInputTransformation() }
    val bdtNumberGuard = remember { DeduplicatingInputTransformation() }
    val newPinGuard = remember { DeduplicatingInputTransformation(maxLength = 8) }

    val pendingCount = requests.count { it.status == DepositStatus.PENDING }
    val approvedCount = requests.count { it.status == DepositStatus.APPROVED }
    val totalUsdtApproved = requests.filter { it.status == DepositStatus.APPROVED && it.currency == "USDT" }.sumOf { it.amount }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
            backgroundColor = ModalAdminBg,
            borderColor = GoldMain.copy(alpha = 0.7f),
            cornerRadius = 26,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = GoldLight, modifier = Modifier.size(22.dp))
                            Text("অ্যাডমিন প্যানেল", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                        }
                        Text(
                            "ডিপোজিট রিকোয়েস্ট এপ্রুভাল ও ওয়ালেট সেটিংস",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldSoftText.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = UrgentRedLight)
                    }
                }

                // Summary Stats Row
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AdminStatChip("পেন্ডিং", HazariEngine.toBengaliDigits(pendingCount), AmberWarn, Modifier.weight(1f))
                    AdminStatChip("অনুমোদিত", HazariEngine.toBengaliDigits(approvedCount), EmeraldBright, Modifier.weight(1f))
                    AdminStatChip("USDT মোট", "$${"%.1f".format(totalUsdtApproved)}", GoldLight, Modifier.weight(1f))
                }

                // Tabs
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("রিকোয়েস্ট ($pendingCount)", "ওয়ালেট সেটিংস").forEachIndexed { idx, label ->
                        val active = activeTab == idx
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) GoldMain else Color(0x66000000),
                            border = BorderStroke(1.dp, if (active) GoldLight else EmeraldBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { activeTab = idx }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    label,
                                    color = if (active) GoldTextDark else TextWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = GoldMain.copy(alpha = 0.25f))

                if (activeTab == 0) {
                    if (requests.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "কোনো ডিপোজিট রিকোয়েস্ট নেই",
                                color = EmeraldSoftText.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 310.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(requests, key = { it.id }) { req ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0x73000000),
                                    border = BorderStroke(1.dp, EmeraldBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (req.currency == "BDT") {
                                                    "${req.userName} • ৳${req.amount.toInt()}"
                                                } else {
                                                    "${req.userName} • ${req.amount} ${req.currency}"
                                                },
                                                color = TextWhite,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            val badgeColor = when (req.status) {
                                                DepositStatus.PENDING -> AmberWarn
                                                DepositStatus.APPROVED -> EmeraldBright
                                                DepositStatus.REJECTED -> UrgentRedLight
                                            }
                                            Text(
                                                req.status.bnLabel,
                                                color = badgeColor,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                        }
                                        Text(
                                            "TxID: ${req.txId}  •  ID: ${req.id}",
                                            color = EmeraldSoftText.copy(alpha = 0.75f),
                                            fontSize = 11.sp
                                        )
                                        if (req.status == DepositStatus.PENDING) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onApprove(req.id) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldButton),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) {
                                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("অনুমোদন", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Button(
                                                    onClick = { onReject(req.id) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = UrgentRed.copy(alpha = 0.75f)),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) {
                                                    Text("বাতিল", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            state = usdtAddrState,
                            label = { Text("USDT ওয়ালেট ঠিকানা", color = EmeraldSoftText) },
                            inputTransformation = usdtAddrGuard,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = hazariTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            state = bdtNumberState,
                            label = { Text("বাংলাদেশি টাকা নম্বর (বিকাশ/নগদ)", color = EmeraldSoftText) },
                            inputTransformation = bdtNumberGuard,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = hazariTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            state = newPinState,
                            label = { Text("অ্যাডমিন পিন (ন্যূনতম ৪ সংখ্যা)", color = EmeraldSoftText) },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            inputTransformation = newPinGuard,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = hazariTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        GoldMetallicButton(
                            text = "সেটিংস সংরক্ষণ করুন",
                            onClick = {
                                onSaveSettings(
                                    usdtAddrState.text.toString(),
                                    bdtNumberState.text.toString(),
                                    newPinState.text.toString()
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0x80000000),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(label, color = EmeraldSoftText.copy(alpha = 0.8f), fontSize = 11.sp)
        }
    }
}

@Composable
fun RulesModal(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = GoldMain.copy(alpha = 0.6f),
            cornerRadius = 26,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = GoldLight)
                        Text("হাজারী খেলার নিয়ম", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = EmeraldSoftText)
                    }
                }

                Text(
                    "১৩টি কার্ড ৪টি গ্রুপে সাজান: ৩ • ৩ • ৩ • ৪। প্রথমে যেকোনো কার্ডে ট্যাপ করে অন্য কার্ডের সাথে অদল-বদল (বা ড্র্যাগ) করুন। 'সাজান' বাটনে চাপ দিলে সেরা সেট তৈরি হবে।",
                    color = TextWhite.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.bodyMedium
                )
                HorizontalDivider(color = GoldMain.copy(alpha = 0.25f))
                Text("হ্যান্ড র‍্যাংকিং (বড় থেকে ছোট):", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                val ranks = listOf(
                    "১. ত্রয়ী (Troy)" to "একই মানের ৩টি কার্ড (যেমন: A-A-A)",
                    "২. কালার রান" to "একই রঙের পরপর ৩টি (A-K-Q ও A-2-3 সেরা)",
                    "৩. রান (Run)" to "ভিন্ন রঙের পরপর ৩টি কার্ড",
                    "৪. কালার (Color)" to "একই রঙের ৩টি কার্ড",
                    "৫. পেয়ার (Pair)" to "একই মানের ২টি কার্ড + ১টি",
                    "৬. ইন্ডি (Indi)" to "সর্বোচ্চ কার্ড অনুযায়ী"
                )
                ranks.forEach { (title, desc) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(title, color = EmeraldSoftText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(desc, color = TextWhite.copy(alpha = 0.8f), fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    }
                }
                HorizontalDivider(color = GoldMain.copy(alpha = 0.25f))
                Text("পয়েন্ট হিসাব (মোট ৩৬০/রাউন্ড):", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("• A, K, Q, J, 10 = ১০ পয়েন্ট\n• 9, 8, 7, 6, 5, 4, 3, 2 = ৫ পয়েন্ট\n• যে আগে ১০০০ পয়েন্ট করবে সে চ্যাম্পিয়ন!", color = TextWhite.copy(alpha = 0.9f), fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                GoldMetallicButton(
                    text = "বুঝেছি!",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ScoreboardModal(
    roundNumber: Int,
    seats: List<PlayerSeat>,
    history: List<RoundScoreRecord>,
    isRoundTransition: Boolean,
    autoAdvanceSeconds: Int = 0,
    onContinueNextRound: () -> Unit,
    onDismiss: () -> Unit
) {
    val sorted = remember(seats) { seats.sortedByDescending { it.totalScore } }

    Dialog(onDismissRequest = { if (!isRoundTransition) onDismiss() }) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = GoldMain.copy(alpha = 0.7f),
            cornerRadius = 26,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isRoundTransition) "রাউন্ড ${HazariEngine.toBengaliDigits(roundNumber)} ফলাফল" else "স্কোরবোর্ড (টার্গেট ১০০০)",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldLight
                    )
                    if (!isRoundTransition) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = EmeraldSoftText)
                        }
                    }
                }

                // Rankings
                sorted.forEachIndexed { pos, seat ->
                    val isLeader = pos == 0
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (seat.isHuman) GoldMain.copy(alpha = 0.16f) else Color(0x66000000),
                        border = BorderStroke(1.dp, if (isLeader) GoldGlow else EmeraldBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (isLeader) GoldMain else Color(0xFF334155)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        HazariEngine.toBengaliDigits(pos + 1),
                                        color = if (isLeader) GoldTextDark else TextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                                Column {
                                    Text(
                                        seat.name + if (seat.isHuman) " (আপনি)" else "",
                                        color = TextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        "এই রাউন্ডে: +${HazariEngine.toBengaliDigits(seat.roundPoints)}",
                                        color = EmeraldSoftText,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Text(
                                "${HazariEngine.toBengaliDigits(seat.totalScore)} / ১০০০",
                                color = if (isLeader) GoldLight else TextWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }

                if (history.isNotEmpty()) {
                    Text(
                        "মোট সম্পন্ন রাউন্ড: ${HazariEngine.toBengaliDigits(history.size)}",
                        color = EmeraldSoftText.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }

                Spacer(Modifier.height(2.dp))
                if (isRoundTransition) {
                    if (autoAdvanceSeconds > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = GoldMain.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, GoldGlow.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .testTag("round_summary_countdown")
                        ) {
                            Text(
                                text = "${HazariEngine.toBengaliDigits(autoAdvanceSeconds)} সেকেন্ড পর পরবর্তী রাউন্ড শুরু হচ্ছে...",
                                color = GoldLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                    GoldMetallicButton(
                        text = "পরবর্তী রাউন্ড শুরু করুন",
                        onClick = onContinueNextRound,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "next_round_button"
                    )
                } else {
                    GoldMetallicButton(
                        text = "খেলায় ফিরুন",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun ChampionModal(
    winner: PlayerSeat,
    seats: List<PlayerSeat>,
    gameMode: GameMode,
    prizeWonUsdt: Double,
    onRematch: () -> Unit,
    onLobby: () -> Unit
) {
    val isHumanWin = winner.isHuman
    Dialog(onDismissRequest = {}) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = GoldGlow,
            cornerRadius = 28,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(GoldMain.copy(alpha = 0.22f))
                        .border(2.dp, GoldGlow, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = GoldLight, modifier = Modifier.size(40.dp))
                }
                Text(
                    if (isHumanWin) "অভিনন্দন! আপনি চ্যাম্পিয়ন!" else "${winner.name} চ্যাম্পিয়ন!",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                    color = GoldLight,
                    textAlign = TextAlign.Center
                )
                Text(
                    "চূড়ান্ত স্কোর: ${HazariEngine.toBengaliDigits(winner.totalScore)} পয়েন্ট",
                    color = EmeraldSoftText,
                    fontWeight = FontWeight.SemiBold
                )
                if (gameMode == GameMode.ONLINE_BET && prizeWonUsdt > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GoldMain.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, GoldGlow)
                    ) {
                        Text(
                            "🏆 ৪ গুণ পুরস্কার জিতেছেন: +$${formatUsdt(prizeWonUsdt)} USDT",
                            color = GoldLight,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            fontSize = 13.sp
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                seats.sortedByDescending { it.totalScore }.forEachIndexed { idx, s ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${HazariEngine.toBengaliDigits(idx + 1)}. ${s.name}", color = if (s.isHuman) GoldLight else TextWhite, fontSize = 13.sp)
                        Text("${HazariEngine.toBengaliDigits(s.totalScore)} পয়েন্ট", color = EmeraldSoftText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                GoldMetallicButton(
                    text = "আবার খেলুন",
                    onClick = onRematch,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "rematch_button"
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x73000000),
                    border = BorderStroke(1.dp, EmeraldBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable(onClick = onLobby)
                        .testTag("back_to_lobby_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("লবিতে ফিরে যান", color = EmeraldSoftText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
