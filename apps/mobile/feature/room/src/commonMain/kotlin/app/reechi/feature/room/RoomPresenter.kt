package app.reechi.feature.room

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.cash.molecule.RecompositionMode
import app.cash.molecule.launchMolecule
import app.reechi.core.common.DomainResult
import app.reechi.domain.gift.GiftFlight
import app.reechi.domain.gift.GiftRepository
import app.reechi.domain.gift.toFlight
import app.reechi.domain.room.MicSeat
import app.reechi.domain.room.RoomMessage
import app.reechi.domain.room.RoomRepository
import app.reechi.domain.room.RoomRole
import app.reechi.domain.user.UserSummary
import app.reechi.domain.wallet.WalletRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * MVI for the Room screen. We use Molecule so the reducer is plain Compose
 * code: every state derivation is a normal Composable, and recomposition
 * gives us flow combine for free.
 *
 * The presenter is NOT Android-specific. Android wires it via a Decompose
 * RoomComponent; iOS wires it the same way through MainViewController.
 */
data class RoomUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val seats: List<MicSeat> = emptyList(),
    val audience: List<UserSummary> = emptyList(),
    val messages: List<RoomMessage> = emptyList(),
    val giftFlight: GiftFlight? = null,
    val coinsBalance: Long = 0,
    val myRole: RoomRole = RoomRole.Audience,
    val error: String? = null,
)

sealed interface RoomIntent {
    data class Send(val text: String)                         : RoomIntent
    data class SendGift(val giftCode: String, val toUserId: String) : RoomIntent
    data class TakeSeat(val seatNo: Int)                      : RoomIntent
    data class ToggleMute(val enable: Boolean)                : RoomIntent
    data class Kick(val userId: String)                       : RoomIntent
    data object Leave                                         : RoomIntent
    data object DismissError                                  : RoomIntent
}

sealed interface RoomEffect {
    data class ShowError(val message: String)        : RoomEffect
    data class PlayGiftAnimation(val asset: String)  : RoomEffect
    data object Navigated                            : RoomEffect
}

class RoomPresenter(
    scope: CoroutineScope,
    private val roomId: String,
    private val rooms: RoomRepository,
    private val gifts: GiftRepository,
    private val wallet: WalletRepository,
) {
    private val intents = MutableSharedFlow<RoomIntent>(extraBufferCapacity = 16)
    private val _effects = MutableSharedFlow<RoomEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<RoomEffect> = _effects.asSharedFlow()

    fun send(intent: RoomIntent) { intents.tryEmit(intent) }

    val state: StateFlow<RoomUiState> =
        scope.launchMolecule(RecompositionMode.ContextClock) { present() }

    @androidx.compose.runtime.Composable
    private fun present(): RoomUiState {
        val snapshot by rooms.observeRoom(roomId).collectAsState(initial = null)
        val balance by wallet.observeCoinsBalance().collectAsState(initial = 0L)
        val msgs by rooms.observeMessages(roomId).collectAsState(initial = emptyList())

        var flight by remember { mutableStateOf<GiftFlight?>(null) }
        var error by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) {
            intents.collect { intent ->
                when (intent) {
                    is RoomIntent.Send -> handle(rooms.sendMessage(roomId, intent.text)) { error = it }
                    is RoomIntent.SendGift -> {
                        when (val r = gifts.send(roomId, intent.giftCode, intent.toUserId)) {
                            is DomainResult.Ok  -> flight = r.value.toFlight()
                            is DomainResult.Err -> error = r.error.message
                        }
                    }
                    is RoomIntent.TakeSeat -> handle(rooms.takeSeat(roomId, intent.seatNo)) { error = it }
                    is RoomIntent.ToggleMute -> handle(rooms.setMute(roomId, intent.enable)) { error = it }
                    is RoomIntent.Kick -> handle(rooms.kick(roomId, intent.userId)) { error = it }
                    RoomIntent.Leave -> {
                        rooms.leave(roomId)
                        _effects.emit(RoomEffect.Navigated)
                    }
                    RoomIntent.DismissError -> error = null
                }
            }
        }

        // Auto-clear gift flight after the lottie duration so the overlay
        // unmounts cleanly. Effects fire as well, in case something wants
        // to play sound on top.
        LaunchedEffect(flight) {
            flight?.let {
                _effects.emit(RoomEffect.PlayGiftAnimation(it.lottieUrl))
                delay(it.durationMs)
                flight = null
            }
        }

        return RoomUiState(
            isLoading    = snapshot == null,
            title        = snapshot?.title.orEmpty(),
            seats        = snapshot?.seats.orEmpty(),
            audience     = snapshot?.audience.orEmpty(),
            messages     = msgs,
            giftFlight   = flight,
            coinsBalance = balance,
            myRole       = snapshot?.myRole ?: RoomRole.Audience,
            error        = error,
        )
    }

    private inline fun <T> handle(result: DomainResult<T>, onErr: (String) -> Unit) {
        if (result is DomainResult.Err) onErr(result.error.message)
    }
}
