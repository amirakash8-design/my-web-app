package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AdminSettings
import com.example.data.BdtPaymentTypes
import com.example.data.DepositRequest
import com.example.data.DepositStatus
import com.example.data.GameMode
import com.example.data.ReferralRecord
import com.example.data.ReferralStatus
import com.example.data.RoundScoreRecord
import com.example.data.WalletLimits
import com.example.data.WalletState
import com.example.data.WithdrawRequest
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
import com.example.ui.theme.ScoreboardBandBg
import com.example.ui.theme.ScoreboardBodyBg
import com.example.ui.theme.ScoreboardBorder
import com.example.ui.theme.ScoreboardCloseBottom
import com.example.ui.theme.ScoreboardCloseTop
import com.example.ui.theme.ScoreboardDivider
import com.example.ui.theme.ScoreboardHeaderBottom
import com.example.ui.theme.ScoreboardHeaderTop
import com.example.ui.theme.TextWhite
import com.example.ui.theme.UrgentRed
import com.example.ui.theme.UrgentRedLight

@Composable
internal fun hazariTextFieldColors() = OutlinedTextFieldDefaults.colors(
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
    onSubmit: (email: String, name: String, referralCode: String) -> Unit
) {
    val emailState = rememberTextFieldState("player@gmail.com")
    val nameState = rememberTextFieldState("Rafi Ahmed")
    val referralState = rememberTextFieldState("")
    val emailGuard = remember { DeduplicatingInputTransformation() }
    val nameGuard = remember { DeduplicatingInputTransformation() }
    val referralGuard = remember { DeduplicatingInputTransformation(maxLength = 16) }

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
                        Text("Gmail Login", style = MaterialTheme.typography.titleLarge, color = TextWhite)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = EmeraldSoftText)
                    }
                }
                Text(
                    "Sign in with your Gmail account (Demo Login):",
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
                    placeholder = { Text("Your name") },
                    inputTransformation = nameGuard,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = hazariTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("gmail_name_input")
                )
                OutlinedTextField(
                    state = referralState,
                    placeholder = { Text("Invite / Referral Code (Optional)") },
                    inputTransformation = referralGuard,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = hazariTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("gmail_referral_input")
                )
                Spacer(Modifier.height(4.dp))
                GoldMetallicButton(
                    text = "Confirm Login",
                    onClick = {
                        onSubmit(
                            emailState.text.toString(),
                            nameState.text.toString(),
                            referralState.text.toString()
                        )
                    },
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
    initialCurrency: String = "USDT",
    onDismiss: () -> Unit,
    onSubmit: (currency: String, amount: String, txId: String) -> Unit,
    onCopied: (String) -> Unit
) {
    var currency by remember { mutableStateOf(if (initialCurrency == "BDT") "BDT" else "USDT") }
    val amountState = rememberTextFieldState(if (initialCurrency == "BDT") "250" else "2")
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
                        Text("Demo Deposit", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = EmeraldSoftText)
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
                                .clickable {
                                    if (currency != curr) {
                                        currency = curr
                                        amountState.edit {
                                            replace(0, length, if (curr == "BDT") "250" else "2")
                                        }
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (curr == "USDT") "USDT (BEP-20)" else "Bangladeshi Taka (৳)",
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
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = if (currency == "USDT") {
                                    "Admin USDT Wallet (Demo):"
                                } else {
                                    "Admin bKash / Nagad Number (Demo):"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSoftText
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    address,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (currency == "BDT") {
                                    val payType = BdtPaymentTypes.normalize(adminSettings.bdtPaymentType)
                                    val isCashOut = payType == BdtPaymentTypes.CASH_OUT
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isCashOut) GoldMain.copy(alpha = 0.22f) else EmeraldBright.copy(alpha = 0.20f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isCashOut) GoldLight.copy(alpha = 0.75f) else EmeraldBright.copy(alpha = 0.7f)
                                        ),
                                        modifier = Modifier.testTag("deposit_bdt_payment_type_badge")
                                    ) {
                                        Text(
                                            text = payType,
                                            color = if (isCashOut) GoldLight else EmeraldBright,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            if (currency == "BDT") {
                                val payType = BdtPaymentTypes.normalize(adminSettings.bdtPaymentType)
                                Text(
                                    text = "Please use $payType to this number",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldLight.copy(alpha = 0.9f)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(address))
                                onCopied(
                                    if (currency == "USDT") "Wallet address copied!" else "Payment number copied!"
                                )
                            }
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = GoldLight, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (currency == "USDT") {
                    val uid = adminSettings.binanceUid.trim()
                    val hasUid = uid.isNotBlank()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = EmeraldBorder.copy(alpha = 0.5f)
                        )
                        Text(
                            text = "OR",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldLight
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = EmeraldBorder.copy(alpha = 0.5f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x80000000),
                        border = BorderStroke(1.dp, GoldMain.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("deposit_binance_uid_box")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Binance UID (Demo):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldLight
                                )
                                Text(
                                    text = if (hasUid) uid else "Not set by admin yet",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (hasUid) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (hasUid) TextWhite else EmeraldSoftText.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (hasUid) {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(uid))
                                        onCopied("Binance UID copied!")
                                    },
                                    modifier = Modifier.testTag("deposit_copy_binance_uid_button")
                                ) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "Copy Binance UID",
                                        tint = GoldLight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    state = amountState,
                    label = {
                        Text(
                            text = if (currency == "USDT") "Amount (USDT • Min: 2)" else "Amount (Bangladeshi Taka ৳ • Min: 250)",
                            color = EmeraldSoftText
                        )
                    },
                    placeholder = {
                        Text(if (currency == "USDT") "Min 2 USDT" else "Min ৳250")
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

                if (currency == "BDT") {
                    val bdtVal = amountState.text.toString().trim().toDoubleOrNull() ?: 0.0
                    val convertedUsdt = if (bdtVal > 0.0) WalletLimits.bdtToUsdt(bdtVal) else 0.0
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldButton.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Auto-convert rate: 1 USDT = ৳${WalletLimits.BDT_PER_USDT.toInt()}",
                                color = EmeraldBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "৳${kotlin.math.round(bdtVal).toInt()} → +$${"%.2f".format(convertedUsdt)} USDT (usable in Betting Mode)",
                                color = GoldLight,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                OutlinedTextField(
                    state = txIdState,
                    label = { Text("Transaction ID (TxID)", color = EmeraldSoftText) },
                    placeholder = {
                        Text(if (currency == "USDT") "e.g. TX984210 or Order ID..." else "e.g. BKX72910...")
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
                    "Note: This is a demo system. Balance is added once approved by the Admin.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = GoldLight.copy(alpha = 0.8f)
                )

                GoldMetallicButton(
                    text = "Submit Deposit Request",
                    onClick = { onSubmit(currency, amountState.text.toString(), txIdState.text.toString()) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "deposit_submit_button"
                )
            }
        }
    }
}

@Composable
fun WithdrawModal(
    wallet: WalletState,
    withdrawHistory: List<WithdrawRequest>,
    initialCurrency: String = "USDT",
    onDismiss: () -> Unit,
    onSubmit: (currency: String, method: String, amount: String, destination: String) -> Unit
) {
    var currency by remember { mutableStateOf(if (initialCurrency == "BDT") "BDT" else "USDT") }
    var bdtMethod by remember { mutableStateOf("bKash") }
    val amountState = rememberTextFieldState("")
    val destinationState = rememberTextFieldState("")
    val amountGuard = remember { DeduplicatingInputTransformation() }
    val destinationGuard = remember { DeduplicatingInputTransformation(maxLength = 64) }

    val availableUsdt = wallet.usdtBalance
    val availableBdt = wallet.bdtEquivalent
    val method = if (currency == "USDT") "BEP-20" else bdtMethod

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
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = EmeraldBright)
                        Text("Demo Withdraw", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = EmeraldSoftText)
                    }
                }

                // Currency Toggle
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
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { currency = curr }
                                .testTag("withdraw_currency_${curr.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (curr == "USDT") "USDT (BEP-20)" else "Bangladeshi Taka (৳)",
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

                // Available Demo Balance Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x80000000),
                    border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Available Demo Balance:",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSoftText
                        )
                        Text(
                            text = if (currency == "USDT") {
                                "$${formatUsdt(availableUsdt)} USDT"
                            } else {
                                "৳${kotlin.math.round(availableBdt).toInt()} (≈ $${"%.2f".format(availableUsdt)} USDT)"
                            },
                            color = GoldLight,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (currency == "USDT") 15.sp else 13.sp
                        )
                    }
                }

                // BDT Payment Method Toggle
                if (currency == "BDT") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("bKash", "Nagad", "Rocket").forEach { m ->
                            val active = bdtMethod == m
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) EmeraldButton else Color(0x66000000),
                                border = BorderStroke(1.dp, if (active) EmeraldBright else EmeraldBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { bdtMethod = m }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = m,
                                        color = TextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    state = amountState,
                    label = {
                        Text(
                            text = if (currency == "USDT") "Withdraw Amount (USDT • Min: 5)" else "Withdraw Amount (৳ • Min: 500)",
                            color = EmeraldSoftText
                        )
                    },
                    placeholder = { Text(if (currency == "USDT") "Min 5 USDT" else "Min ৳500") },
                    inputTransformation = amountGuard,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    shape = RoundedCornerShape(12.dp),
                    colors = hazariTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_amount_input")
                )

                if (currency == "BDT") {
                    val bdtVal = amountState.text.toString().trim().toDoubleOrNull() ?: 0.0
                    val equivUsdt = if (bdtVal > 0.0) WalletLimits.bdtToUsdt(bdtVal) else 0.0
                    Text(
                        text = "Rate: 1 USDT = ৳${WalletLimits.BDT_PER_USDT.toInt()} • ≈ $${"%.2f".format(equivUsdt)} USDT will be deducted",
                        color = EmeraldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedTextField(
                    state = destinationState,
                    label = {
                        Text(
                            text = if (currency == "USDT") "Your USDT (BEP-20) Address" else "Your $bdtMethod Number",
                            color = EmeraldSoftText
                        )
                    },
                    placeholder = {
                        Text(if (currency == "USDT") "0x..." else "017XXXXXXXX")
                    },
                    inputTransformation = destinationGuard,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = if (currency == "USDT") KeyboardType.Ascii else KeyboardType.Phone,
                        imeAction = ImeAction.Done
                    ),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    shape = RoundedCornerShape(12.dp),
                    colors = hazariTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_destination_input")
                )

                Text(
                    "Note: This is a virtual/demo system only. No real money or crypto payouts happen. Amount is held until approved or refunded in the Admin Panel.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = GoldLight.copy(alpha = 0.82f)
                )

                GoldMetallicButton(
                    text = "Submit Withdraw Request",
                    onClick = {
                        onSubmit(
                            currency,
                            method,
                            amountState.text.toString(),
                            destinationState.text.toString()
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "withdraw_submit_button"
                )

                // Recent Withdraw Requests History
                if (withdrawHistory.isNotEmpty()) {
                    HorizontalDivider(color = GoldMain.copy(alpha = 0.25f))
                    Text(
                        text = "Recent Withdraw Requests",
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldLight
                    )
                    withdrawHistory.take(4).forEach { req ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0x66000000),
                            border = BorderStroke(1.dp, EmeraldBorder.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (req.currency == "BDT") {
                                            "৳${req.amount.toInt()} • ${req.method}"
                                        } else {
                                            "$${formatUsdt(req.amount)} USDT • ${req.method}"
                                        },
                                        color = TextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = req.destination,
                                        color = EmeraldSoftText.copy(alpha = 0.75f),
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val badgeColor = when (req.status) {
                                    DepositStatus.PENDING -> AmberWarn
                                    DepositStatus.APPROVED -> EmeraldBright
                                    DepositStatus.REJECTED -> UrgentRedLight
                                }
                                Text(
                                    text = req.status.bnLabel,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPinModal(
    errorMessage: String?,
    isSetupMode: Boolean = false,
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
                Text(
                    if (isSetupMode) "Set Admin PIN" else "Admin Login",
                    style = MaterialTheme.typography.titleLarge,
                    color = GoldLight
                )
                Text(
                    if (isSetupMode) "Create your private 4–8 digit PIN to protect the Admin Panel"
                    else "Enter your private admin PIN",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldSoftText.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
                OutlinedTextField(
                    state = pinState,
                    placeholder = { Text(if (isSetupMode) "Create 4–8 digit PIN" else "Enter secret PIN") },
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
                                contentDescription = if (showPin) "Hide PIN" else "Show PIN",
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
                                                contentDescription = "Delete",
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
                            Text("Cancel", color = EmeraldSoftText, fontWeight = FontWeight.Bold)
                        }
                    }
                    GoldMetallicButton(
                        text = if (isSetupMode) "Save PIN" else "Enter",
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
    withdrawRequests: List<WithdrawRequest> = emptyList(),
    referralRecords: List<ReferralRecord> = emptyList(),
    adminFeeCollectedBdt: Double = 0.0,
    onDismiss: () -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
    onApproveWithdraw: (String) -> Unit = {},
    onRejectWithdraw: (String) -> Unit = {},
    onSaveSettings: (usdtAddr: String, binanceUid: String, bdtNumber: String, pin: String, bdtPaymentType: String) -> Unit,
    onPublishNotice: (String) -> Unit = {}
) {
    var activeTab by remember { mutableStateOf(0) } // 0 = Deposits, 1 = Withdraws, 2 = Settings
    val usdtAddrState = rememberTextFieldState(settings.usdtWalletAddress)
    val binanceUidState = rememberTextFieldState(settings.binanceUid)
    val bdtNumberState = rememberTextFieldState(settings.bdtPaymentNumber)
    var bdtPaymentType by remember(settings.bdtPaymentType) {
        mutableStateOf(BdtPaymentTypes.normalize(settings.bdtPaymentType))
    }
    val newPinState = rememberTextFieldState(settings.adminPin)
    val lobbyNoticeState = rememberTextFieldState(settings.lobbyNotice)
    val usdtAddrGuard = remember { DeduplicatingInputTransformation() }
    val binanceUidGuard = remember { DeduplicatingInputTransformation(maxLength = 20) }
    val bdtNumberGuard = remember { DeduplicatingInputTransformation() }
    val newPinGuard = remember { DeduplicatingInputTransformation(maxLength = 8) }
    val noticeGuard = remember { DeduplicatingInputTransformation(maxLength = 200) }

    val pendingDeposits = requests.count { it.status == DepositStatus.PENDING }
    val pendingWithdraws = withdrawRequests.count { it.status == DepositStatus.PENDING }
    val approvedCount = requests.count { it.status == DepositStatus.APPROVED } +
        withdrawRequests.count { it.status == DepositStatus.APPROVED }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 650.dp),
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
                            Text("Admin Panel", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                        }
                        Text(
                            "Deposit & withdraw approvals • wallet settings",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldSoftText.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = UrgentRedLight)
                    }
                }

                // Summary Stats Row
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    AdminStatChip("Dep.", HazariEngine.toBengaliDigits(pendingDeposits), AmberWarn, Modifier.weight(1f))
                    AdminStatChip("Wdr.", HazariEngine.toBengaliDigits(pendingWithdraws), GoldLight, Modifier.weight(1f))
                    AdminStatChip("OK", HazariEngine.toBengaliDigits(approvedCount), EmeraldBright, Modifier.weight(1f))
                    AdminStatChip("Fee (৳)", "${adminFeeCollectedBdt.toInt()}", GoldGlow, Modifier.weight(1f))
                }

                // 3 Tabs: Deposits | Withdraws | Settings
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "Deposits ($pendingDeposits)",
                        "Withdraws ($pendingWithdraws)",
                        "Settings"
                    ).forEachIndexed { idx, label ->
                        val active = activeTab == idx
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) GoldMain else Color(0x66000000),
                            border = BorderStroke(1.dp, if (active) GoldLight else EmeraldBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { activeTab = idx }
                                .testTag(
                                    when (idx) {
                                        0 -> "admin_tab_deposits"
                                        1 -> "admin_tab_withdraws"
                                        else -> "admin_tab_settings"
                                    }
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    label,
                                    color = if (active) GoldTextDark else TextWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = GoldMain.copy(alpha = 0.25f))

                when (activeTab) {
                    0 -> {
                        if (requests.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No deposit requests",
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
                                                text = buildString {
                                                    if (req.currency == "BDT") {
                                                        val conv = WalletLimits.bdtToUsdt(req.amount)
                                                        append("Auto-convert: +$${"%.2f".format(conv)} USDT (1 USDT = ৳125)  •  ")
                                                    }
                                                    append("TxID: ${req.txId}  •  ID: ${req.id}")
                                                },
                                                color = EmeraldSoftText.copy(alpha = 0.85f),
                                                fontSize = 11.sp
                                            )
                                            val matchedRef = referralRecords.firstOrNull {
                                                it.referredUserName.equals(req.userName, ignoreCase = true)
                                            }
                                            if (matchedRef != null) {
                                                val alreadyPaid = matchedRef.status == ReferralStatus.REWARDED
                                                Text(
                                                    text = if (alreadyPaid && req.status != DepositStatus.PENDING) {
                                                        "Referral: ${matchedRef.referrerCode} • +৳${matchedRef.bonusBdt.toInt()} rewarded"
                                                    } else if (!alreadyPaid && req.status == DepositStatus.PENDING) {
                                                        "Referral: ${matchedRef.referrerCode} • +৳${matchedRef.bonusBdt.toInt()} to inviter on approve"
                                                    } else {
                                                        "Referral: ${matchedRef.referrerCode} (${matchedRef.status.label})"
                                                    },
                                                    color = if (alreadyPaid) EmeraldBright else GoldLight,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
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
                                                        Text("Approve", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    Button(
                                                        onClick = { onReject(req.id) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = UrgentRed.copy(alpha = 0.75f)),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Text("Reject", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (withdrawRequests.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No withdraw requests",
                                    color = EmeraldSoftText.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 310.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(withdrawRequests, key = { it.id }) { req ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0x73000000),
                                        border = BorderStroke(1.dp, GoldMain.copy(alpha = 0.45f))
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
                                                        "${req.userName} • ৳${req.amount.toInt()} (${req.method})"
                                                    } else {
                                                        "${req.userName} • $${formatUsdt(req.amount)} USDT"
                                                    },
                                                    color = TextWhite,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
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
                                                text = buildString {
                                                    if (req.currency == "BDT") {
                                                        val conv = WalletLimits.bdtToUsdt(req.amount)
                                                        append("≈ $${"%.2f".format(conv)} USDT  •  ")
                                                    }
                                                    append("To: ${req.destination}  •  ID: ${req.id}")
                                                },
                                                color = EmeraldSoftText.copy(alpha = 0.85f),
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (req.status == DepositStatus.PENDING) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(
                                                        onClick = { onApproveWithdraw(req.id) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldButton),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Approve", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                    Button(
                                                        onClick = { onRejectWithdraw(req.id) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = UrgentRed.copy(alpha = 0.75f)),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Text("Reject & Refund", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            state = usdtAddrState,
                            label = { Text("USDT Wallet Address", color = EmeraldSoftText) },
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
                            state = binanceUidState,
                            label = { Text("Binance UID (Optional)", color = EmeraldSoftText) },
                            placeholder = { Text("e.g. 123456789") },
                            inputTransformation = binanceUidGuard,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = hazariTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("admin_binance_uid_input")
                        )
                        OutlinedTextField(
                            state = bdtNumberState,
                            label = { Text("Bangladeshi Taka Number (bKash/Nagad)", color = EmeraldSoftText) },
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
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Deposit Transfer Type (Shown on Number)",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSoftText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BdtPaymentTypes.ALL.forEach { option ->
                                    val selected = bdtPaymentType == option
                                    val tag = if (option == BdtPaymentTypes.SEND_MONEY) {
                                        "admin_bdt_type_send_money"
                                    } else {
                                        "admin_bdt_type_cash_out"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) GoldMain else Color(0x66000000),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) GoldLight else EmeraldBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag(tag)
                                            .clickable { bdtPaymentType = option }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = option,
                                                color = if (selected) GoldTextDark else TextWhite,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            state = newPinState,
                            label = { Text("Admin PIN (min 4 digits)", color = EmeraldSoftText) },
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
                            text = "Save Settings",
                            onClick = {
                                onSaveSettings(
                                    usdtAddrState.text.toString(),
                                    binanceUidState.text.toString(),
                                    bdtNumberState.text.toString(),
                                    newPinState.text.toString(),
                                    bdtPaymentType
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "admin_save_settings_button"
                        )
                        HorizontalDivider(
                            color = EmeraldBorder.copy(alpha = 0.45f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                tint = GoldLight,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Lobby Notice (Shown to All Players)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldLight
                            )
                        }
                        OutlinedTextField(
                            state = lobbyNoticeState,
                            placeholder = { Text("e.g. আজ রাত ৯টায় টুর্নামেন্ট শুরু হবে!") },
                            inputTransformation = noticeGuard,
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
                            shape = RoundedCornerShape(12.dp),
                            colors = hazariTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_notice_input")
                        )
                        Text(
                            text = "${lobbyNoticeState.text.length}/200 characters",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSoftText.copy(alpha = 0.75f),
                            modifier = Modifier.align(Alignment.End)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    lobbyNoticeState.edit { replace(0, length, "") }
                                    onPublishNotice("")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0x66000000)),
                                border = BorderStroke(1.dp, UrgentRedLight.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_clear_notice_button")
                            ) {
                                Text("Clear", color = UrgentRedLight, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onPublishNotice(lobbyNoticeState.text.toString()) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldButton),
                                border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                                    .testTag("admin_publish_notice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = TextWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Publish Notice", color = TextWhite, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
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
                        Text("Hazari Game Rules", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = EmeraldSoftText)
                    }
                }

                Text(
                    "Arrange your 13 cards into 4 groups: 3 • 3 • 3 • 4. Tap or drag cards to reorder them. Tap 'Sort' to group by suit.",
                    color = TextWhite.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.bodyMedium
                )
                HorizontalDivider(color = GoldMain.copy(alpha = 0.25f))
                Text("Hand Rankings (Highest to Lowest):", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                val ranks = listOf(
                    "1. Troy" to "3 cards of the same rank (e.g. A-A-A)",
                    "2. Color Run" to "3 consecutive cards of same suit (A-K-Q high, A-2-3 low)",
                    "3. Run" to "3 consecutive mixed-suit cards (A-K-Q high, A-2-3 low)",
                    "4. Color" to "3 cards of the same suit",
                    "5. Pair" to "2 cards of the same rank + 1 kicker",
                    "6. Indi" to "Ranked by highest card"
                )
                ranks.forEach { (title, desc) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(title, color = EmeraldSoftText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(desc, color = TextWhite.copy(alpha = 0.8f), fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    }
                }
                HorizontalDivider(color = GoldMain.copy(alpha = 0.25f))
                Text("Scoring (360 total/round):", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("• A, K, Q, J, 10 = 10 points\n• 9, 8, 7, 6, 5, 4, 3, 2 = 5 points\n• First to reach 1000 points wins!", color = TextWhite.copy(alpha = 0.9f), fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                GoldMetallicButton(
                    text = "Got it!",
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
    val orderedSeats = remember(seats) { seats.sortedBy { it.index } }
    val humanSeat = orderedSeats.firstOrNull { it.isHuman }
    val humanRank = remember(orderedSeats) {
        if (humanSeat != null) {
            orderedSeats.count { it.totalScore > humanSeat.totalScore } + 1
        } else 1
    }
    val placeLabel = when (humanRank) {
        1 -> "First Place"
        2 -> "Second Place"
        3 -> "Third Place"
        else -> "Fourth Place"
    }
    val headerTitle = if (isRoundTransition) {
        "Score - $placeLabel • R${HazariEngine.toBengaliDigits(roundNumber)}"
    } else {
        "Score - $placeLabel"
    }
    val topTotal = remember(orderedSeats) { orderedSeats.maxOfOrNull { it.totalScore } ?: 0 }

    // Combine completed rounds with live in-progress points (without duplicating a recorded round)
    val scoreRows = remember(history, orderedSeats, roundNumber) {
        val completed = history.map { it.pointsBySeat }
        val currentRecorded = history.any { it.roundNumber == roundNumber }
        if (!currentRecorded && orderedSeats.any { it.roundPoints > 0 }) {
            completed + orderedSeats.associate { it.index to it.roundPoints }
        } else {
            completed
        }
    }

    val scrollState = rememberScrollState()
    val bodyMinHeight = if (isRoundTransition) 92.dp else 120.dp
    val bodyMaxHeight = if (isRoundTransition) 132.dp else 172.dp

    Dialog(
        onDismissRequest = { if (!isRoundTransition) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            // Main translucent emerald scoreboard panel inset slightly so the corner close button overlaps cleanly
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (isRoundTransition) 4.dp else 16.dp,
                        end = if (isRoundTransition) 4.dp else 16.dp,
                        start = if (isRoundTransition) 4.dp else 8.dp
                    )
                    .shadow(16.dp, RoundedCornerShape(4.dp))
                    .clip(RoundedCornerShape(4.dp))
                    .background(ScoreboardBodyBg)
                    .border(1.2.dp, ScoreboardBorder, RoundedCornerShape(4.dp))
                    .testTag("scoreboard_panel")
            ) {
                // Subtle diagonal sheen & faint card motif behind score columns
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.045f),
                        start = Offset(0f, size.height * 0.72f),
                        end = Offset(size.width * 0.75f, size.height * 0.12f),
                        strokeWidth = size.height * 0.28f
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    // 1. Emerald Title Header Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(ScoreboardHeaderTop, ScoreboardHeaderBottom)
                                )
                            )
                            .padding(horizontal = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = headerTitle,
                            color = TextWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // 2. Player Names Row (All 4 players always visible side-by-side)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .background(ScoreboardBandBg)
                            .padding(start = 6.dp, end = 28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        orderedSeats.forEach { seat ->
                            val label = if (seat.isHuman) "You" else seat.name
                            Text(
                                text = label,
                                color = if (seat.isHuman) GoldLight else TextWhite,
                                fontSize = 13.sp,
                                fontWeight = if (seat.isHuman) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 2.dp)
                            )
                        }
                    }

                    // 3. Scrollable Round-by-Round Score Area + Right Vertical "Game Length : 1000"
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = bodyMinHeight, max = bodyMaxHeight)
                    ) {
                        if (scoreRows.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(bodyMinHeight)
                                    .padding(end = 28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No rounds scored yet",
                                    color = TextWhite.copy(alpha = 0.55f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(scrollState)
                                    .padding(start = 6.dp, end = 28.dp, top = 8.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                scoreRows.forEach { pointsBySeat ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        orderedSeats.forEach { seat ->
                                            val pts = pointsBySeat[seat.index] ?: 0
                                            Text(
                                                text = HazariEngine.toBengaliDigits(pts),
                                                color = TextWhite.copy(alpha = 0.95f),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Vertical rotated "Game Length : 1000" along the right edge
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(26.dp)
                                .fillMaxHeight()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Game Length : 1000",
                                color = TextWhite.copy(alpha = 0.88f),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.layout { measurable, constraints ->
                                    val placeable = measurable.measure(
                                        constraints.copy(
                                            minWidth = 0,
                                            maxWidth = Constraints.Infinity,
                                            minHeight = 0,
                                            maxHeight = Constraints.Infinity
                                        )
                                    )
                                    layout(placeable.height, placeable.width) {
                                        placeable.placeWithLayer(
                                            x = (placeable.height - placeable.width) / 2,
                                            y = (placeable.width - placeable.height) / 2
                                        ) {
                                            rotationZ = -90f
                                        }
                                    }
                                }
                            )
                        }
                    }

                    // 4. Bottom Totals Row aligned pixel-for-pixel with all 4 players
                    HorizontalDivider(thickness = 0.8.dp, color = ScoreboardDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .background(ScoreboardBandBg)
                            .padding(start = 6.dp, end = 28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        orderedSeats.forEach { seat ->
                            val isLeader = topTotal > 0 && seat.totalScore == topTotal
                            Text(
                                text = HazariEngine.toBengaliDigits(seat.totalScore),
                                color = if (isLeader) GoldLight else TextWhite,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 5. Compact Round Transition Bar (shown only between rounds)
                    if (isRoundTransition) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ModalAdminBg.copy(alpha = 0.88f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (autoAdvanceSeconds > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = GoldMain.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, GoldGlow.copy(alpha = 0.55f)),
                                    modifier = Modifier.testTag("round_summary_countdown")
                                ) {
                                    Text(
                                        text = "Next round in ${HazariEngine.toBengaliDigits(autoAdvanceSeconds)}s...",
                                        color = GoldLight,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(4.dp))
                            }
                            GoldMetallicButton(
                                text = "Start Next Round",
                                onClick = onContinueNextRound,
                                modifier = Modifier.height(48.dp),
                                testTag = "next_round_button"
                            )
                        }
                    }
                }
            }

            // Glossy orange circular Close (X) button overlapping the top-right corner
            if (!isRoundTransition) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .testTag("scoreboard_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(ScoreboardCloseTop, ScoreboardCloseBottom)
                                )
                            )
                            .border(1.8.dp, Color.White.copy(alpha = 0.92f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close scoreboard",
                            tint = TextWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
    Dialog(
        onDismissRequest = onLobby,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = GoldGlow,
            cornerRadius = 24,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .heightIn(max = 380.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Compact top header with trophy, champion title, and quick close-to-lobby button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(GoldMain.copy(alpha = 0.24f))
                            .border(1.8.dp, GoldGlow, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "Champion Trophy",
                            tint = GoldLight,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isHumanWin) "You're the Champion!" else "${winner.name} is the Champion!",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            ),
                            color = GoldLight,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Final Score: ${HazariEngine.toBengaliDigits(winner.totalScore)} pts",
                            color = EmeraldSoftText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                    IconButton(
                        onClick = onLobby,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("champion_close_lobby_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0x99000000))
                                .border(1.2.dp, GoldGlow.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Back to Lobby",
                                tint = GoldLight,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (gameMode == GameMode.ONLINE_BET && prizeWonUsdt > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = GoldMain.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, GoldGlow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Won: +$${formatUsdt(prizeWonUsdt)} USDT (৳10 admin fee deducted)",
                            color = GoldLight,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Scrollable winner standings so bottom buttons are always pinned and visible
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    seats.sortedByDescending { it.totalScore }.forEachIndexed { idx, s ->
                        val isLeader = idx == 0
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isLeader) GoldMain.copy(alpha = 0.16f) else Color(0x4D000000),
                            border = BorderStroke(
                                1.dp,
                                if (isLeader) GoldGlow.copy(alpha = 0.75f) else EmeraldBorder.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${HazariEngine.toBengaliDigits(idx + 1)}. ${s.name}${if (s.isHuman) " (You)" else ""}",
                                    color = if (isLeader || s.isHuman) GoldLight else TextWhite,
                                    fontWeight = if (isLeader) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${HazariEngine.toBengaliDigits(s.totalScore)} pts",
                                    color = if (isLeader) GoldLight else EmeraldSoftText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                // Pinned side-by-side actions: always visible in Free, Betting, and Online modes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xB3062B1F),
                        border = BorderStroke(1.3.dp, EmeraldBright.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onLobby)
                            .testTag("back_to_lobby_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Back to Lobby",
                                color = TextWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    GoldMetallicButton(
                        text = "Play Again",
                        onClick = onRematch,
                        modifier = Modifier.weight(1f),
                        testTag = "rematch_button"
                    )
                }
            }
        }
    }
}
