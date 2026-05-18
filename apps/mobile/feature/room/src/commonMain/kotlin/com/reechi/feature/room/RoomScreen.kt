package com.reechi.feature.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.reechi.core.designsystem.LocalReechiSpacing
import com.reechi.data.room.dto.ChatBroadcastDto
import com.reechi.data.room.dto.RoomMemberDto

/**
 * Stateless room UI. Composition order top-to-bottom:
 *   - Header (title + member count + leave button)
 *   - Seat grid (host + speakers)
 *   - Chat scroll
 *   - Composer + bottom controls (mic, speaker, leave)
 */
@Composable
fun RoomScreen(component: RoomComponent) {
    val state by component.state.collectAsState()
    val spacing = LocalReechiSpacing.current

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(spacing.l)) {
            Header(
                memberCount = state.members.size,
                onLeave = component::onLeaveClicked,
            )
            Spacer(Modifier.height(spacing.l))

            SeatStrip(members = state.members)
            Spacer(Modifier.height(spacing.l))

            ChatLog(
                messages = state.chat,
                modifier = Modifier.weight(1f),
            )

            Spacer(Modifier.height(spacing.s))
            Composer(
                draft = state.draft,
                canSend = state.canSendChat,
                onDraftChange = component::onChatDraftChanged,
                onSend = component::onChatSubmit,
            )
            Spacer(Modifier.height(spacing.s))
            BottomControls(
                isMicOn = state.isMicEnabled,
                isSpeakerOn = state.isSpeakerEnabled,
                onMic = component::onMicToggled,
                onSpeaker = component::onSpeakerToggled,
                onLeave = component::onLeaveClicked,
            )

            state.errorMessage?.let {
                Text(text = it, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = spacing.s))
            }
        }
    }
}

// ─── Sub-composables ────────────────────────────────────────

@Composable
private fun Header(memberCount: Int, onLeave: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text = "Live Room", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "$memberCount listening",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            )
        }
        Button(onClick = onLeave) { Text("Leave") }
    }
}

@Composable
private fun SeatStrip(members: List<RoomMemberDto>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(members.filter { it.seatIndex != null }) { m ->
            Seat(member = m)
        }
    }
}

@Composable
private fun Seat(member: RoomMemberDto) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = member.displayName.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = member.displayName.take(8),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
        Text(
            text = if (member.role == "HOST") "Host" else "Speaker",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
        )
    }
}

@Composable
private fun ChatLog(messages: List<ChatBroadcastDto>, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    LazyColumn(state = listState, modifier = modifier.fillMaxWidth()) {
        items(messages, key = { it.msgId }) { msg ->
            Row(modifier = Modifier.padding(vertical = 4.dp)) {
                Text(
                    text = msg.userId.take(8),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Text(text = msg.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Composer(
    draft: String,
    canSend: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (draft.isEmpty()) {
                Text(
                    text = "Say something nice…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Button(onClick = onSend, enabled = canSend) { Text("Send") }
    }
}

@Composable
private fun BottomControls(
    isMicOn: Boolean,
    isSpeakerOn: Boolean,
    onMic: () -> Unit,
    onSpeaker: () -> Unit,
    onLeave: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        ControlPill(label = if (isMicOn) "Mic ON" else "Mic OFF", onClick = onMic, accent = isMicOn)
        ControlPill(
            label = if (isSpeakerOn) "Speaker" else "Earpiece",
            onClick = onSpeaker,
            accent = isSpeakerOn,
        )
        ControlPill(label = "Leave", onClick = onLeave, accent = false)
    }
}

@Composable
private fun ControlPill(label: String, onClick: () -> Unit, accent: Boolean) {
    val bg = if (accent) MaterialTheme.colorScheme.primary
             else MaterialTheme.colorScheme.surface
    val fg = if (accent) MaterialTheme.colorScheme.onPrimary
             else MaterialTheme.colorScheme.onSurface
    IconButton(onClick = onClick) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(bg)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
}
