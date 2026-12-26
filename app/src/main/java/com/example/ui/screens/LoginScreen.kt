package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CountryDialCode
import com.example.data.CountryDialCodes
import com.example.game.PlayingCard
import com.example.game.Rank
import com.example.game.Suit
import com.example.ui.components.GlassPanel
import com.example.ui.components.GoldMetallicButton
import com.example.ui.components.PlayingCardView
import com.example.ui.components.feltBackdropBrush
import com.example.ui.components.hazariTextFieldColors
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.GoldGlow
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.ModalEmerald
import com.example.ui.theme.TextWhite

@Composable
fun LoginScreen(
    onLoginWithPhone: (name: String, phone: String, country: CountryDialCode) -> Unit,
    onLoginGuest: () -> Unit,
    onClearError: () -> Unit = {},
    loginError: String? = null
) {
    var nameText by rememberSaveable { mutableStateOf("") }
    var phoneText by rememberSaveable { mutableStateOf("") }
    var selectedDialCode by rememberSaveable { mutableStateOf(CountryDialCodes.DEFAULT.dialCode) }
    var showCountryMenu by remember { mutableStateOf(false) }
    val selectedCountry = remember(selectedDialCode) {
        CountryDialCodes.ALL.firstOrNull { it.dialCode == selectedDialCode } ?: CountryDialCodes.DEFAULT
    }
    val focusManager = LocalFocusManager.current

    val submitLogin = {
        focusManager.clearFocus()
        onLoginWithPhone(nameText, phoneText, selectedCountry)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(feltBackdropBrush())
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassPanel(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(),
                backgroundColor = Color(0x78000000),
                borderColor = GoldMain.copy(alpha = 0.4f),
                cornerRadius = 22,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Fanned Card Logo (A♥, A♠, K♦)
                    Box(
                        modifier = Modifier
                            .height(54.dp)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        PlayingCardView(
                            card = PlayingCard("logo_ah", Suit.HEARTS, Rank.ACE),
                            isCompact = false,
                            rankFontSize = 10.sp,
                            suitFontSize = 11.sp,
                            centerSuitSize = 16.sp,
                            cornerRadius = 5.dp,
                            modifier = Modifier
                                .size(width = 36.dp, height = 48.dp)
                                .offset(x = (-18).dp, y = 2.dp)
                                .rotate(-14f)
                        )
                        PlayingCardView(
                            card = PlayingCard("logo_kd", Suit.DIAMONDS, Rank.KING),
                            isCompact = false,
                            rankFontSize = 10.sp,
                            suitFontSize = 11.sp,
                            centerSuitSize = 16.sp,
                            cornerRadius = 5.dp,
                            modifier = Modifier
                                .size(width = 36.dp, height = 48.dp)
                                .offset(x = 18.dp, y = 2.dp)
                                .rotate(14f)
                        )
                        PlayingCardView(
                            card = PlayingCard("logo_as", Suit.SPADES, Rank.ACE),
                            isCompact = false,
                            isSelected = true,
                            rankFontSize = 11.sp,
                            suitFontSize = 12.sp,
                            centerSuitSize = 18.sp,
                            cornerRadius = 5.dp,
                            modifier = Modifier
                                .size(width = 38.dp, height = 52.dp)
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Hazari Pro",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp, lineHeight = 25.sp),
                        color = GoldLight,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Classic 1000-Point Card Game",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = EmeraldSoftText.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(6.dp))

                    OutlinedTextField(
                        value = nameText,
                        onValueChange = {
                            if (it.length <= 30) nameText = it
                            if (!loginError.isNullOrBlank()) onClearError()
                        },
                        label = { Text("Full Name") },
                        placeholder = { Text("Enter your name") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = GoldLight
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = hazariTextFieldColors(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_name_input")
                    )

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.padding(top = 6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0x80000000),
                                border = BorderStroke(1.dp, EmeraldBorder),
                                modifier = Modifier
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showCountryMenu = true }
                                    .testTag("login_country_code_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp)
                                ) {
                                    Text(
                                        text = selectedCountry.flag,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = selectedCountry.dialCode,
                                        color = GoldLight,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDropDown,
                                        contentDescription = "Select country code",
                                        tint = EmeraldSoftText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showCountryMenu,
                                onDismissRequest = { showCountryMenu = false },
                                modifier = Modifier.background(ModalEmerald)
                            ) {
                                CountryDialCodes.ALL.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(text = option.flag, fontSize = 16.sp)
                                                Text(
                                                    text = option.name,
                                                    color = TextWhite,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (option.dialCode == selectedDialCode) FontWeight.Bold else FontWeight.Normal,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = option.dialCode,
                                                    color = GoldLight,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedDialCode = option.dialCode
                                            showCountryMenu = false
                                            if (!loginError.isNullOrBlank()) onClearError()
                                        },
                                        modifier = Modifier.testTag("country_code_item_${option.dialCode}")
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = phoneText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '+' || it == '-' || it == ' ' }
                                if (filtered.length <= 16) phoneText = filtered
                                if (!loginError.isNullOrBlank()) onClearError()
                            },
                            label = { Text("Phone Number") },
                            placeholder = { Text(selectedCountry.example) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = GoldLight
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = hazariTextFieldColors(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitLogin() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("login_phone_input")
                        )
                    }

                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "No OTP required • 1 phone number = 1 account",
                        color = EmeraldSoftText.copy(alpha = 0.82f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!loginError.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0x33DC2626),
                            border = BorderStroke(1.dp, Color(0x88EF4444)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = loginError,
                                color = Color(0xFFFCA5A5),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("login_error_text")
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    GoldMetallicButton(
                        text = "Login / Register",
                        icon = Icons.AutoMirrored.Filled.Login,
                        onClick = submitLogin,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "phone_login_button"
                    )

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(
                            color = EmeraldBorder.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "OR",
                            color = EmeraldSoftText.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        HorizontalDivider(
                            color = EmeraldBorder.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(4.dp))

                    // Secondary Guest Mode Button
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0x88062B20),
                        border = BorderStroke(1.dp, EmeraldBorder.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = {
                                onClearError()
                                onLoginGuest()
                            })
                            .testTag("guest_login_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonOutline,
                                contentDescription = null,
                                tint = EmeraldSoftText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = "Play as Guest",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 14.sp,
                                    color = TextWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(15.dp))
                            Text("Fair Gameplay", color = EmeraldSoftText.copy(alpha = 0.8f), fontSize = 12.sp)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = GoldGlow, modifier = Modifier.size(15.dp))
                            Text("USDT & BDT (৳) Demo", color = EmeraldSoftText.copy(alpha = 0.8f), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
