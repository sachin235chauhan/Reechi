package app.reechi.nav

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.pop
import com.arkivanov.decompose.router.stack.pushNew
import com.arkivanov.decompose.router.stack.replaceAll
import com.arkivanov.decompose.value.Value
import kotlinx.serialization.Serializable

/**
 * Top-level navigation. Children are coarse-grained "screens" that may
 * themselves contain further navigation (e.g. Main hosts the bottom-bar
 * tabs, Room hosts seat / gift / report bottom sheets).
 *
 * Persisted across process death via Decompose's StateKeeper - no extra
 * code needed because Config is @Serializable.
 */
interface RootComponent {
    val stack: Value<ChildStack<*, Child>>
    fun onBack()

    sealed interface Child {
        class Splash(val component: SplashComponent) : Child
        class Onboarding(val component: OnboardingComponent) : Child
        class Main(val component: MainComponent) : Child
        class Room(val component: RoomComponent) : Child
        class Payment(val component: PaymentComponent) : Child
    }
}

class DefaultRootComponent(
    componentContext: ComponentContext,
) : RootComponent, ComponentContext by componentContext {

    @Serializable
    private sealed interface Config {
        @Serializable data object Splash : Config
        @Serializable data object Onboarding : Config
        @Serializable data object Main : Config
        @Serializable data class Room(val roomId: String) : Config
        @Serializable data class Payment(val orderId: String) : Config
    }

    private val nav = StackNavigation<Config>()

    override val stack: Value<ChildStack<*, RootComponent.Child>> = childStack(
        source = nav,
        serializer = Config.serializer(),
        initialConfiguration = Config.Splash,
        handleBackButton = true,
        childFactory = ::createChild,
    )

    private fun createChild(config: Config, ctx: ComponentContext): RootComponent.Child = when (config) {
        Config.Splash      -> RootComponent.Child.Splash(
            DefaultSplashComponent(ctx, ::onSplashDone)
        )
        Config.Onboarding  -> RootComponent.Child.Onboarding(
            DefaultOnboardingComponent(ctx, ::onOnboardingDone)
        )
        Config.Main        -> RootComponent.Child.Main(
            DefaultMainComponent(ctx, ::openRoom, ::openPayment)
        )
        is Config.Room     -> RootComponent.Child.Room(
            DefaultRoomComponent(ctx, config.roomId, ::closeRoom)
        )
        is Config.Payment  -> RootComponent.Child.Payment(
            DefaultPaymentComponent(ctx, config.orderId, ::closePayment)
        )
    }

    private fun onSplashDone(authed: Boolean) =
        nav.replaceAll(if (authed) Config.Main else Config.Onboarding)

    private fun onOnboardingDone() = nav.replaceAll(Config.Main)
    private fun openRoom(id: String) = nav.pushNew(Config.Room(id))
    private fun closeRoom() = nav.pop()
    private fun openPayment(orderId: String) = nav.pushNew(Config.Payment(orderId))
    private fun closePayment() = nav.pop()

    override fun onBack() { nav.pop() }
}
