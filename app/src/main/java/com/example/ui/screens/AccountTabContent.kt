package com.example.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.HazariUiState
import com.example.data.ReferralStatus
import com.example.data.WalletLimits
import com.example.ui.components.DeduplicatingInputTransformation
import com.example.ui.components.GlassPanel
import com.example.ui.components.GoldMetallicButton
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldButton
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldGlow
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.GoldTextDark
import com.example.ui.theme.ModalEmerald
import com.example.ui.theme.TextWhite
import com.example.ui.theme.UrgentRedLight

data class CountryOption(val name: String, val flag: String)

val SUPPORTED_COUNTRIES = listOf(
    CountryOption("Bangladesh", "\uD83C\uDDE7\uD83C\uDDE9"),
    CountryOption("India", "\uD83C\uDDEE\uD83C\uDDF3"),
    CountryOption("Pakistan", "\uD83C\uDDF5\uD83C\uDDF0"),
    CountryOption("United States", "\uD83C\uDDFA\uD83C\uDDF8"),
    CountryOption("United Kingdom", "\uD83C\uDDEC\uD83C\uDDE7"),
    CountryOption("Saudi Arabia", "\uD83C\uDDF8\uD83C\uDDE6"),
    CountryOption("UAE", "\uD83C\uDDE6\uD83C\uDDEA"),
    CountryOption("Malaysia", "\uD83C\uDDF2\uD83C\uDDFE"),
    CountryOption("Singapore", "\uD83C\uDDF8\uD83C\uDDEC"),
    CountryOption("Canada", "\uD83C\uDDE8\uD83C\uDDE6"),
    CountryOption("Australia", "\uD83C\uDDE6\uD83C\uDDFA"),
    CountryOption("Italy", "\uD83C\uDDEE\uD83C\uDDF9"),
    CountryOption("Other", "\uD83C\uDF0D")
)

@Composable
fun ProfileAvatar(
    photoPath: String?,
    displayName: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val bitmap: ImageBitmap? = remember(photoPath) {
        if (photoPath.isNullOrBlank()) null
        else runCatching { BitmapFactory.decodeFile(photoPath)?.asImageBitmap() }.getOrNull()
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(GoldLight, GoldDark)))
            .border(2.dp, GoldLight.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initial = displayName.trim().take(1).uppercase()
            if (initial.isNotEmpty()) {
                Text(
                    text = initial,
                    color = GoldTextDark,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.42f).sp
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = "Player",
                    tint = GoldTextDark,
                    modifier = Modifier.size(size * 0.56f)
                )
            }
        }
    }
}

@Composable
fun AccountTabContent(
    state: HazariUiState,
    onUpdateName: (String) -> Unit,
    onUpdateCountry: (String, String) -> Unit,
    onPickPhoto: (Uri) -> Unit,
    onRemovePhoto: () -> Unit,
    onOpenDeposit: () -> Unit,
    onOpenWithdraw: () -> Unit = {},
    onApplyReferralCode: (String) -> Unit = {},
    onShowToast: (String) -> Unit = {},
    onLogout: () -> Unit,
    onRequestDeleteAccount: () -> Unit
) {
    val user = state.user
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val nameState = rememberTextFieldState(user?.name ?: "Guest Player")
    val nameGuard = remember { DeduplicatingInputTransformation(maxLength = 32) }
    val inviteInputState = rememberTextFieldState("")
    val inviteGuard = remember { DeduplicatingInputTransformation(maxLength = 16) }
    var showCountryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(user?.name) {
        val currentName = user?.name ?: "Guest Player"
        if (nameState.text.toString() != currentName) {
            nameState.edit { replace(0, length, currentName) }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickPhoto(uri)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = "Player Account",
            style = MaterialTheme.typography.titleLarge,
            color = GoldLight,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        // Main Profile Card: Photo, Name, Country
        GlassPanel(
            borderColor = GoldMain.copy(alpha = 0.55f),
            backgroundColor = Color(0x80000000),
            cornerRadius = 22,
            contentPadding = PaddingValues(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Avatar with camera badge
                Box(contentAlignment = Alignment.BottomEnd) {
                    ProfileAvatar(
                        photoPath = user?.photoPath,
                        displayName = user?.name ?: "Guest Player",
                        size = 92.dp,
                        modifier = Modifier
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("account_avatar_image")
                    )
                    Surface(
                        shape = CircleShape,
                        color = EmeraldButton,
                        border = BorderStroke(2.dp, GoldLight),
                        modifier = Modifier
                            .size(34.dp)
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Change profile photo",
                                tint = TextWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = user?.name ?: "Guest Player",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextWhite
                    )
                    Text(
                        text = "${user?.countryFlag ?: "\uD83C\uDDE7\uD83C\uDDE9"} ${user?.country ?: "Bangladesh"} • ${
                            when {
                                user?.isGuest == true -> "Guest Mode"
                                !user?.phone.isNullOrBlank() -> user?.phone
                                !user?.email.isNullOrBlank() -> user?.email
                                else -> "Registered Account"
                            }
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldBright,
                        textAlign = TextAlign.Center
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldButton),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("account_change_photo_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Change Photo", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    if (!user?.photoPath.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onRemovePhoto,
                            border = BorderStroke(1.dp, UrgentRedLight.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Remove", color = UrgentRedLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = GoldMain.copy(alpha = 0.2f))

                // Editable Name Field
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Player Name",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldSoftText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            state = nameState,
                            placeholder = { Text("Enter your name") },
                            inputTransformation = nameGuard,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Done
                            ),
                            onKeyboardAction = { onUpdateName(nameState.text.toString()) },
                            leadingIcon = {
                                Icon(Icons.Filled.Edit, contentDescription = null, tint = GoldLight, modifier = Modifier.size(18.dp))
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldGlow,
                                unfocusedBorderColor = EmeraldBorder,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite,
                                focusedContainerColor = Color(0x80000000),
                                unfocusedContainerColor = Color(0x80000000),
                                cursorColor = GoldGlow
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("account_name_input")
                        )
                        GoldMetallicButton(
                            text = "Save",
                            onClick = { onUpdateName(nameState.text.toString()) },
                            testTag = "account_save_name_button"
                        )
                    }
                }

                // Country Selector
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Country / Region",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldSoftText
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x80000000),
                        border = BorderStroke(1.2.dp, EmeraldBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showCountryDialog = true }
                            .testTag("account_country_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = user?.countryFlag ?: "\uD83C\uDDE7\uD83C\uDDE9",
                                    fontSize = 22.sp
                                )
                                Text(
                                    text = user?.country ?: "Bangladesh",
                                    color = TextWhite,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Select country",
                                tint = GoldLight
                            )
                        }
                    }
                }
            }
        }

        // Wallet Summary Card
        GlassPanel(
            borderColor = EmeraldBright.copy(alpha = 0.45f),
            backgroundColor = Color(0x78000000),
            cornerRadius = 20,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = GoldLight)
                    Text("Demo Wallet Summary", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = GoldLight)
                }
                val activeCurrency = state.wallet.activeCurrency
                val usdtBal = state.wallet.usdtBalance
                val bdtBal = kotlin.math.round(state.wallet.bdtEquivalent).toInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeCurrency == null || activeCurrency == "USDT") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0x70000000),
                            border = BorderStroke(1.dp, EmeraldBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("USDT (Demo)", color = EmeraldBright, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("%.2f".format(usdtBal), color = TextWhite, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                    if (activeCurrency == null || activeCurrency == "BDT") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0x70000000),
                            border = BorderStroke(1.dp, GoldMain.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("BDT (৳ Demo)", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("৳$bdtBal", color = TextWhite, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = "= $${"%.2f".format(usdtBal)} USDT (1 = ৳125)",
                                    color = EmeraldBright,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GoldMetallicButton(
                        text = "Deposit",
                        icon = Icons.Filled.AccountBalanceWallet,
                        onClick = onOpenDeposit,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onOpenWithdraw,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldButton),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("account_withdraw_button")
                    ) {
                        Text("Withdraw", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                    }
                }
                if (state.pendingWithdrawCount > 0) {
                    Text(
                        text = "Pending withdraw requests: ${state.pendingWithdrawCount}",
                        color = GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Referral Card: Share invite code & earn ৳5 after friend's first deposit
        GlassPanel(
            borderColor = GoldMain.copy(alpha = 0.58f),
            backgroundColor = Color(0x80000000),
            cornerRadius = 20,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("referral_card")
        ) {
            val myCode = user?.referralCode?.takeIf { it.isNotBlank() } ?: "HZ-PLAYER"
            val myRefs = state.myReferralRecords
            val rewardedCount = state.myReferralRewardedCount
            val earnedBdt = state.myReferralEarnedBdt.toInt()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = GoldLight)
                    Column {
                        Text(
                            text = "Refer & Earn ৳5",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = GoldLight
                        )
                        Text(
                            text = "Friend joins with your code & deposits → you earn ৳5 (≈ $${"%.2f".format(WalletLimits.referralBonusUsdt)} USDT)",
                            color = EmeraldSoftText.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }
                }

                // My Invite Code box with Copy & Share
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x78000000),
                    border = BorderStroke(1.2.dp, GoldMain.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your Invite Code", color = EmeraldSoftText.copy(alpha = 0.78f), fontSize = 10.sp)
                            Text(
                                text = myCode,
                                color = GoldLight,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.testTag("my_referral_code_text")
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(myCode))
                                    onShowToast("Invite code copied: $myCode")
                                },
                                modifier = Modifier.testTag("copy_referral_code_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy invite code", tint = GoldLight)
                            }
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join me on Hazari Pro! Use my invite code $myCode when signing up. Once you make your first deposit, I earn a ৳5 demo bonus!"
                                        )
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Invite Code"))
                                    }.onFailure {
                                        clipboard.setText(AnnotatedString(myCode))
                                        onShowToast("Invite code copied: $myCode")
                                    }
                                },
                                modifier = Modifier.testTag("share_referral_code_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Share invite code", tint = EmeraldBright)
                            }
                        }
                    }
                }

                // Stats row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x66000000),
                        border = BorderStroke(1.dp, EmeraldBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("${myRefs.size}", color = TextWhite, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Text("Invited", color = EmeraldSoftText.copy(alpha = 0.8f), fontSize = 10.sp)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x66000000),
                        border = BorderStroke(1.dp, EmeraldBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("$rewardedCount", color = EmeraldBright, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Text("Deposited", color = EmeraldSoftText.copy(alpha = 0.8f), fontSize = 10.sp)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x66000000),
                        border = BorderStroke(1.dp, GoldMain.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "৳$earnedBdt",
                                color = GoldLight,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                modifier = Modifier.testTag("referral_earned_bdt_text")
                            )
                            Text("Earned", color = EmeraldSoftText.copy(alpha = 0.8f), fontSize = 10.sp)
                        }
                    }
                }

                // Enter friend's invite code OR show linked inviter status
                val linkedInviter = user?.referredByCode
                if (linkedInviter.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Have a friend's invite code?", color = EmeraldSoftText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                state = inviteInputState,
                                placeholder = { Text("e.g. HZ-AB12CD") },
                                inputTransformation = inviteGuard,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters,
                                    autoCorrectEnabled = false,
                                    imeAction = ImeAction.Done
                                ),
                                onKeyboardAction = {
                                    onApplyReferralCode(inviteInputState.text.toString())
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GoldGlow,
                                    unfocusedBorderColor = EmeraldBorder,
                                    focusedTextColor = TextWhite,
                                    unfocusedTextColor = TextWhite,
                                    focusedContainerColor = Color(0x80000000),
                                    unfocusedContainerColor = Color(0x80000000),
                                    cursorColor = GoldGlow
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("referral_code_input")
                            )
                            Button(
                                onClick = {
                                    val code = inviteInputState.text.toString()
                                    onApplyReferralCode(code)
                                    if (code.trim().length >= 5) {
                                        inviteInputState.edit { replace(0, length, "") }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldButton),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("apply_referral_code_button")
                            ) {
                                Text("Apply", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                } else {
                    val myJoinRec = state.referralRecords.firstOrNull {
                        it.referrerCode.equals(linkedInviter, ignoreCase = true) &&
                            it.referredUserName.equals(user.name, ignoreCase = true)
                    }
                    val bonusDone = myJoinRec?.status == ReferralStatus.REWARDED
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (bonusDone) Color(0x3310B981) else Color(0x33F59E0B),
                        border = BorderStroke(1.dp, if (bonusDone) EmeraldBright.copy(alpha = 0.55f) else AmberWarn.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (bonusDone) {
                                "Invited by $linkedInviter • ৳5 bonus credited to inviter!"
                            } else {
                                "Invited by $linkedInviter • Complete your first deposit so they earn ৳5"
                            },
                            color = if (bonusDone) EmeraldBright else GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Invited friends list
                if (myRefs.isNotEmpty()) {
                    HorizontalDivider(color = GoldMain.copy(alpha = 0.18f))
                    Text("Invited Friends", color = EmeraldSoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        myRefs.take(8).forEach { rec ->
                            val isRewarded = rec.status == ReferralStatus.REWARDED
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x55000000))
                                    .border(1.dp, EmeraldBorder.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rec.referredUserName,
                                    color = TextWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (isRewarded) "+৳${rec.bonusBdt.toInt()} Rewarded" else "Pending Deposit",
                                    color = if (isRewarded) EmeraldBright else AmberWarn,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Account Actions (Logout & Delete Data)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onLogout,
                border = BorderStroke(1.dp, GoldMain.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = GoldLight, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Log Out", color = GoldLight, fontWeight = FontWeight.Bold)
            }

            Text(
                text = "Note: No real money or crypto transactions happen in this game; all balances are virtual/demo only.",
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldSoftText.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )

            TextButton(
                onClick = onRequestDeleteAccount,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("delete_account_data_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete Data & Account",
                    tint = UrgentRedLight,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = "Delete Data & Account",
                    color = UrgentRedLight,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (showCountryDialog) {
        Dialog(onDismissRequest = { showCountryDialog = false }) {
            GlassPanel(
                backgroundColor = ModalEmerald,
                borderColor = GoldMain.copy(alpha = 0.65f),
                cornerRadius = 24,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Public, contentDescription = null, tint = GoldLight)
                            Text("Select Country", style = MaterialTheme.typography.titleLarge, color = GoldLight)
                        }
                        IconButton(onClick = { showCountryDialog = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = EmeraldSoftText)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(SUPPORTED_COUNTRIES) { option ->
                            val selected = (user?.country ?: "Bangladesh") == option.name
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) GoldMain.copy(alpha = 0.2f) else Color(0x66000000),
                                border = BorderStroke(1.dp, if (selected) GoldGlow else EmeraldBorder.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdateCountry(option.name, option.flag)
                                        showCountryDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(option.flag, fontSize = 20.sp)
                                        Text(
                                            text = option.name,
                                            color = if (selected) GoldLight else TextWhite,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 14.sp
                                        )
                                    }
                                    if (selected) {
                                        Icon(Icons.Filled.Check, contentDescription = "Selected", tint = GoldLight, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
