package app.reechi.feature.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.reechi.core.designsystem.ReechiTheme
import app.reechi.domain.room.MicSeat
import app.reechi.domain.room.RoomMessage
import app.reechi.domain.user.UserSummary
import app.reechi.nav.RoomComponent

/**
 * Room screen scaffold. Consumed by both the Android and iOS hosts via
 * the navigation graph in core/navigation. Sub-sheets (gifts, members,
 * settings, report) will be wired in Phase 5.
 *
 * NOTE: Phase 3 ships the layout shell only. RoomPresenter is wired by
 * the DI graph in Phase 5 once :data:room is implemented.
 */
@Composable
fun RoomScreen(component: RoomComponent) {
    val snackbar = remember { SnackbarHostState() }

    Box(
        Modifier
            .fillMaxSize()
            .background(ReechiTheme.colors.roomBg)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            RoomTopBar(
                title = "Room ${component.roomId.take(8)}",
                onMinimize = component::minimize,
                onMore = component::openSettings,
            )

            // Mic seats - 4-column grid feels right for 8-seat rooms; we'll
            // adapt to maxSeats once the presenter feeds real data.
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(emptyList<MicSeat>()) { seat ->
                    MicSeatCell(seat)
                }
            }

            AudienceStrip(emptyList())

            ChatColumn(
                messages = emptyList(),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            )

            RoomBottomBar(
                isMuted = true,
                coins = 0,
                onSendText = { /* presenter.send(RoomIntent.Send(it)) when wired */ },
                onOpenGifts = { /* component.openGiftSheet() in Phase 5 */ },
                onLeave = component::minimize,
            )
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun RoomTopBar(title: String, onMinimize: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("v", Modifier.padding(end = 12.dp))   // minimise glyph; replace with icon in Phase 4
        Text(title, Modifier.weight(1f), color = ReechiTheme.colors.onSurface)
        Text("...", Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun MicSeatCell(seat: MicSeat) {
    val tokens = ReechiTheme.colors
    Box(
        Modifier
            .clip(CircleShape)
            .background(tokens.surfaceElevated)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = seat.user?.username ?: "+${seat.no}",
            color = tokens.onSurfaceMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AudienceStrip(audience: List<UserSummary>, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier.fillMaxWidth().height(72.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(audience) { user ->
            Text(user.username, color = ReechiTheme.colors.onSurfaceMuted)
        }
    }
}

@Composable
private fun ChatColumn(messages: List<RoomMessage>, modifier: Modifier = Modifier) {
    LazyColumn(modifier) {
        items(messages, key = { it.id }) { msg ->
            Text(
                "${msg.sender.username}: ${msg.body.orEmpty()}",
                color = ReechiTheme.colors.onSurface,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun RoomBottomBar(
    isMuted: Boolean,
    coins: Long,
    onSendText: (String) -> Unit,
    onOpenGifts: () -> Unit,
    onLeave: () -> Unit,
) {
    // Phase 3 ships a bare placeholder. Phase 5 wires:
    //   - chat input (-> onSendText)
    //   - gift picker trigger (-> onOpenGifts)
    //   - leave room (-> onLeave)
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (isMuted) "muted" else "live", color = ReechiTheme.colors.onSurfaceMuted)
        Text("$coins coins", Modifier.weight(1f), color = ReechiTheme.colors.onSurface)
        Text("gift",   Modifier.padding(horizontal = 8.dp))
        Text("leave",  color = ReechiTheme.colors.danger)
    }
    @Suppress("UNUSED_PARAMETER", "UNUSED_EXPRESSION")
    fun _refs() { onSendText; onOpenGifts; onLeave }
}
