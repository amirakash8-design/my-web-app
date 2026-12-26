package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ProRoom
import com.example.data.WalletLimits
import com.example.data.formatUsdt
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldButton
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.GoldGlow
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.GoldTextDark
import com.example.ui.theme.ModalEmerald
import com.example.ui.theme.TextWhite
import com.example.ui.theme.UrgentRedLight

@Composable
fun BetTablesModal(
    openRooms: List<ProRoom>,
    selectedBetUsdt: Double,
    userUsdtBalance: Double,
    isLoading: Boolean,
    errorMessage: String?,
    isFreeMode: Boolean = false,
    onJoinRoom: (ProRoom) -> Unit,
    onCreateRoom: (Double) -> Unit,
    onAutoMatch: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val searchState = rememberTextFieldState("")
    var stakeFilter by remember { mutableStateOf<Double?>(null) } // null = All stakes
    val queryText = searchState.text.toString().trim().lowercase()

    val filteredRooms = remember(openRooms, stakeFilter, queryText, isFreeMode) {
        openRooms.filter { room ->
            val stakeMatch = isFreeMode || stakeFilter == null || kotlin.math.abs(room.betUsdt - stakeFilter!!) < 0.01
            val searchMatch = queryText.isEmpty() ||
                room.id.lowercase().contains(queryText) ||
                (!isFreeMode && room.betUsdt.toString().contains(queryText)) ||
                room.playerNames.values.any { it.lowercase().contains(queryText) }
            stakeMatch && searchMatch
        }
    }

    val accentColor = if (isFreeMode) Color(0xFF38BDF8) else GoldLight

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true, usePlatformDefaultWidth = false)
    ) {
        GlassPanel(
            backgroundColor = ModalEmerald,
            borderColor = if (isFreeMode) accentColor.copy(alpha = 0.7f) else GoldMain.copy(alpha = 0.7f),
            cornerRadius = 26,
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 620.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
                        Column {
                            Text(
                                if (isFreeMode) "Open Free Tables" else "Open Bet Tables",
                                style = MaterialTheme.typography.titleLarge,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isFreeMode) {
                                    "Free 4-player online tables • No deposit required"
                                } else {
                                    "Balance: $${"%.2f".format(userUsdtBalance)} USDT (≈ ৳${kotlin.math.round(WalletLimits.usdtToBdt(userUsdtBalance)).toInt()})"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBright
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("bet_tables_close_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = EmeraldSoftText)
                    }
                }

                // Search players / tables
                OutlinedTextField(
                    state = searchState,
                    placeholder = {
                        Text(
                            if (isFreeMode) "Search player name or room ID..." else "Search player name, room ID, or stake...",
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = "Search", tint = GoldLight, modifier = Modifier.size(20.dp))
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldGlow,
                        unfocusedBorderColor = EmeraldBorder,
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedContainerColor = Color(0x80000000),
                        unfocusedContainerColor = Color(0x80000000),
                        cursorColor = GoldGlow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bet_tables_search_input")
                )

                // Stake filter chips (Bet mode only): All, $0.25, $0.50, $1, $2
                if (!isFreeMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val chips = listOf(
                            null to "All",
                            0.25 to "$0.25",
                            0.50 to "$0.50",
                            1.0 to "$1",
                            2.0 to "$2"
                        )
                        chips.forEach { (stake, label) ->
                            val active = (stake == null && stakeFilter == null) ||
                                (stake != null && stakeFilter != null && kotlin.math.abs(stake - stakeFilter!!) < 0.01)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) GoldMain else Color(0x66000000),
                                border = BorderStroke(1.dp, if (active) GoldGlow else EmeraldBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { stakeFilter = stake }
                                    .testTag("bet_filter_${label.replace("$", "").replace(".", "_").lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        color = if (active) GoldTextDark else TextWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Live room list
                when {
                    isLoading && openRooms.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = GoldLight, strokeWidth = 2.5.dp)
                                Text("Searching live bet tables...", color = EmeraldSoftText, fontSize = 13.sp)
                            }
                        }
                    }
                    errorMessage != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = errorMessage,
                                color = UrgentRedLight,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    filteredRooms.isEmpty() -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x55000000),
                            border = BorderStroke(1.dp, EmeraldBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    if (isFreeMode) "No open free tables right now" else "No matching bet tables right now",
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    if (isFreeMode) {
                                        "Tap Auto-Match or Create Table to open a free 4-player table for others to join!"
                                    } else {
                                        "Tap Auto-Match or Create Table to open a $${formatUsdt(stakeFilter ?: selectedBetUsdt)} USDT table for others to join!"
                                    },
                                    color = EmeraldSoftText.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 270.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredRooms, key = { it.id }) { room ->
                                OpenBetRoomCard(
                                    room = room,
                                    isFreeMode = isFreeMode,
                                    canAfford = isFreeMode || (userUsdtBalance + 1e-9 >= room.betUsdt),
                                    onJoin = { onJoinRoom(room) }
                                )
                            }
                        }
                    }
                }

                // Action Row: Create Table + Auto-Match
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCreateRoom(if (isFreeMode) 0.0 else (stakeFilter ?: selectedBetUsdt)) },
                        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.75f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("create_bet_table_button")
                    ) {
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = accentColor, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (isFreeMode) "Create Table" else "Create $${formatUsdt(stakeFilter ?: selectedBetUsdt)}",
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = { onAutoMatch(if (isFreeMode) 0.0 else (stakeFilter ?: selectedBetUsdt)) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldButton),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("auto_match_bet_button")
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = GoldLight, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "Auto-Match",
                            color = TextWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }

                Text(
                    if (isFreeMode) {
                        "Join any open table (e.g. 3/4) to start instantly when 4 players are seated."
                    } else {
                        "Note: Virtual/demo USDT only. Stake is refunded if you cancel before 4 players join."
                    },
                    color = EmeraldSoftText.copy(alpha = 0.75f),
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun OpenBetRoomCard(
    room: ProRoom,
    isFreeMode: Boolean = false,
    canAfford: Boolean,
    onJoin: () -> Unit
) {
    val count = room.playerUids.size
    val spotsLeft = (4 - count).coerceAtLeast(0)
    val stake = room.betUsdt
    val bdtStake = kotlin.math.round(WalletLimits.usdtToBdt(stake)).toInt()
    val playerNames = room.playerUids.map { uid -> room.playerNames[uid] ?: "Player" }
    val cyan = Color(0xFF38BDF8)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0x88041D14),
        border = BorderStroke(
            1.2.dp,
            if (count == 3) {
                if (isFreeMode) cyan.copy(alpha = 0.85f) else GoldGlow.copy(alpha = 0.85f)
            } else EmeraldBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bet_room_card_${room.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (isFreeMode) {
                        Text(
                            "FREE ONLINE TABLE",
                            color = cyan,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        Text(
                            "4 Players • 1000-Point Match • Room #${room.id.takeLast(5).uppercase()}",
                            color = EmeraldBright,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "$${formatUsdt(stake)} USDT",
                                color = GoldLight,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                            Text(
                                "(≈ ৳$bdtStake)",
                                color = EmeraldSoftText,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            "Win: $${"%.2f".format(WalletLimits.netBetPrizeUsdt(stake))} (৳10 fee) • Room #${room.id.takeLast(5).uppercase()}",
                            color = EmeraldBright,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (count == 3) GoldMain.copy(alpha = 0.25f) else EmeraldButton.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, if (count == 3) GoldGlow else EmeraldBright.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "$count/4 • $spotsLeft left",
                        color = if (count == 3) GoldLight else EmeraldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // 4 Seat Slots preview + Join button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    for (slot in 0..3) {
                        val name = playerNames.getOrNull(slot)
                        val filled = name != null
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(if (filled) GoldMain.copy(alpha = 0.28f) else Color(0x551F2937))
                                .border(1.dp, if (filled) GoldLight else Color.Gray.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (filled) name.take(1).uppercase() else "+",
                                color = if (filled) GoldLight else Color.Gray,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = playerNames.joinToString(", "),
                        color = TextWhite.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                Button(
                    onClick = onJoin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (canAfford) GoldMain else Color(0x664B5563)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("join_bet_room_${room.id}")
                ) {
                    Text(
                        text = if (count == 3) "Join & Play" else "Join",
                        color = if (canAfford) GoldTextDark else TextWhite.copy(alpha = 0.7f),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
