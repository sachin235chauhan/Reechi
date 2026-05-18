package app.reechi.nav

import com.arkivanov.decompose.ComponentContext

/**
 * Navigation contracts for top-level destinations. Each feature module
 * provides its own UI implementation that consumes the matching component.
 *
 * Default implementations live here so the navigation graph in
 * core/navigation is self-contained - features wire only the UI.
 */

// ── Splash ──────────────────────────────────────────────────────────────────
interface SplashComponent {
    fun onReady(authed: Boolean)
}

class DefaultSplashComponent(
    componentContext: ComponentContext,
    private val onDone: (authed: Boolean) -> Unit,
) : SplashComponent, ComponentContext by componentContext {
    override fun onReady(authed: Boolean) = onDone(authed)
}

// ── Onboarding ──────────────────────────────────────────────────────────────
interface OnboardingComponent {
    fun onCompleted()
}

class DefaultOnboardingComponent(
    componentContext: ComponentContext,
    private val onDone: () -> Unit,
) : OnboardingComponent, ComponentContext by componentContext {
    override fun onCompleted() = onDone()
}

// ── Main (bottom bar host) ─────────────────────────────────────────────────
interface MainComponent {
    fun openRoom(id: String)
    fun openPayment(orderId: String)
}

class DefaultMainComponent(
    componentContext: ComponentContext,
    private val openRoomCb: (String) -> Unit,
    private val openPaymentCb: (String) -> Unit,
) : MainComponent, ComponentContext by componentContext {
    override fun openRoom(id: String) = openRoomCb(id)
    override fun openPayment(orderId: String) = openPaymentCb(orderId)
}

// ── Room (modal full-screen voice room) ────────────────────────────────────
interface RoomComponent {
    val roomId: String
    fun minimize()
    fun openSettings()
}

class DefaultRoomComponent(
    componentContext: ComponentContext,
    override val roomId: String,
    private val onClose: () -> Unit,
) : RoomComponent, ComponentContext by componentContext {
    override fun minimize() = onClose()
    override fun openSettings() { /* opens RoomSettingsSheet in Phase 5 */ }
}

// ── Payment (Razorpay checkout host) ───────────────────────────────────────
interface PaymentComponent {
    val orderId: String
    fun onResult(success: Boolean)
}

class DefaultPaymentComponent(
    componentContext: ComponentContext,
    override val orderId: String,
    private val onClose: () -> Unit,
) : PaymentComponent, ComponentContext by componentContext {
    override fun onResult(success: Boolean) = onClose()
}
