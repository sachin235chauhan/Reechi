package app.reechi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import app.reechi.core.designsystem.ReechiTheme
import app.reechi.feature.home.HomeScreen
import app.reechi.feature.onboarding.OnboardingScreen
import app.reechi.feature.room.RoomScreen
import app.reechi.nav.RootComponent
import com.arkivanov.decompose.extensions.compose.stack.Children
import com.arkivanov.decompose.extensions.compose.stack.animation.fade
import com.arkivanov.decompose.extensions.compose.stack.animation.slide
import com.arkivanov.decompose.extensions.compose.stack.animation.stackAnimation
import com.arkivanov.decompose.extensions.compose.subscribeAsState

/**
 * Top-level composable. Hosts the Decompose navigation stack and applies
 * the Reechi theme. Mode (dark/light) is sourced from settings; for now
 * we default to dark since voice rooms are evening-time use cases.
 */
@Composable
fun ReechiApp(root: RootComponent) {
    ReechiTheme(darkTheme = true) {
        val stack by root.stack.subscribeAsState()
        Children(
            stack = stack,
            animation = stackAnimation { child, otherChild, direction ->
                when (child.instance) {
                    is RootComponent.Child.Room    -> slide()
                    is RootComponent.Child.Payment -> slide()
                    else                           -> fade()
                }
            },
        ) {
            when (val child = it.instance) {
                is RootComponent.Child.Splash      -> SplashPlaceholder(child.component)
                is RootComponent.Child.Onboarding  -> OnboardingScreen(child.component)
                is RootComponent.Child.Main        -> HomeScreen(child.component)
                is RootComponent.Child.Room        -> RoomScreen(child.component)
                is RootComponent.Child.Payment     -> PaymentPlaceholder(child.component)
            }
        }
    }
}
