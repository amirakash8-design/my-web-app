package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.GameMode
import com.example.data.RoomChatMessage
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldButton
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMain
import com.example.ui.theme.GoldTextDark
import com.example.ui.theme.ModalEmerald
import com.example.ui.theme.TextWhite
import com.example.ui.theme.UrgentRedLight

private val QUICK_CHAT_MESSAGES = listOf(
    "Good luck!",
    "Nice hand!",
    "Hurry up!",
    "GG!"
)

@Composable
fun RoomChatModal(
    gameMode: GameMode,
    messages: List<RoomChatMessage>,
    localUid: String,
    isSending: Boolean,
    errorMessage: String?,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val messageState = rememberTextFieldState("")
    val messageGuard = remember { DeduplicatingInputTransformation(maxLength = 160) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val sendCurrent = {
        val text = messageState.text.toString().trim()
        if (text.isNotEmpty() && !isSending) {
            onSendMessage(text)
            messageState.edit { replace(0, length, "") }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp)
                .heightIn(min = 240.dp, max = 470.dp)
                .testTag("room_chat_modal"),
            backgroundColor = ModalEmerald,
            borderColor = GoldMain.copy(alpha = 0.7f),
            cornerRadius = 22,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = GoldLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Table Chat",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = GoldLight
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0x66000000),
                            border = BorderStroke(1.dp, EmeraldBorder.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = if (gameMode == GameMode.ONLINE_BET) "Betting" else "Online",
                                color = EmeraldBright,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("room_chat_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Chat",
                            tint = EmeraldSoftText
                        )
                    }
                }

                // Messages Area
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0x66000000),
                    border = BorderStroke(1.dp, EmeraldBorder.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true)
                        .heightIn(min = 120.dp, max = 260.dp)
                ) {
                    if (messages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No messages yet.\nSay hello to everyone at the table!",
                                color = EmeraldSoftText.copy(alpha = 0.8f),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("room_chat_message_list"),
                            contentPadding = PaddingValues(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = messages,
                                key = { it.id.ifBlank { "${it.senderUid}_${it.text}_${it.createdAt?.nanoseconds ?: 0}" } }
                            ) { msg ->
                                val isMine = localUid.isNotBlank() && msg.senderUid == localUid
                                ChatBubbleRow(message = msg, isMine = isMine)
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = UrgentRedLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("room_chat_error_text")
                    )
                }

                // Quick Reply Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUICK_CHAT_MESSAGES.forEach { preset ->
                        Surface(
                            onClick = { if (!isSending) onSendMessage(preset) },
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0x66000000),
                            border = BorderStroke(1.dp, GoldMain.copy(alpha = 0.45f)),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = preset,
                                color = GoldLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Composer Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        state = messageState,
                        placeholder = { Text("Write a message...", fontSize = 13.sp) },
                        inputTransformation = messageGuard,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Send
                        ),
                        onKeyboardAction = { sendCurrent() },
                        shape = RoundedCornerShape(14.dp),
                        colors = hazariTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("room_chat_input")
                    )
                    Surface(
                        onClick = sendCurrent,
                        enabled = !isSending,
                        shape = RoundedCornerShape(14.dp),
                        color = GoldMain,
                        border = BorderStroke(1.dp, GoldLight),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("room_chat_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    color = GoldTextDark,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send Message",
                                    tint = GoldTextDark,
                                    modifier = Modifier.size(20.dp)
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
private fun ChatBubbleRow(
    message: RoomChatMessage,
    isMine: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 12.dp,
                topEnd = 12.dp,
                bottomStart = if (isMine) 12.dp else 3.dp,
                bottomEnd = if (isMine) 3.dp else 12.dp
            ),
            color = if (isMine) EmeraldButton.copy(alpha = 0.72f) else Color(0xCC06281C),
            border = BorderStroke(
                1.dp,
                if (isMine) EmeraldBright.copy(alpha = 0.65f) else GoldMain.copy(alpha = 0.35f)
            ),
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = if (isMine) "You" else message.senderName.ifBlank { "Player" },
                    color = if (isMine) EmeraldBright else GoldLight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = message.text,
                    color = TextWhite,
                    fontSize = 13.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}
