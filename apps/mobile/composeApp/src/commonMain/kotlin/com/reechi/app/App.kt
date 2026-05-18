package com.reechi.app

import androidx.compose.runtime.Composable
import com.arkivanov.decompose.extensions.compose.stack.Children
import com.reechi.core.designsystem.ReechiTheme

/**
 * Root composable. The platform entry point passes a [RootComponent] which
 * owns the navigation graph (see [RootComponent.Child]).
 */
@Composable
fun App(root: RootComponent) {
    ReechiTheme {
        Children(stack = root.stack) { child ->
            when (val instance = child.instance) {
                is RootComponent.Child.Splash -> SplashScreen()
                is RootComponent.Child.Onboarding -> OnboardingHost(instance.component)
                is RootComponent.Child.Main -> MainHost()
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    // TODO: branded splash; routes to onboarding or main based on auth state
}

@Composable
private fun OnboardingHost(@Suppress("UNUSED_PARAMETER") component: Any) {
    // TODO: wire OnboardingComponent → screens (language → phone → otp → profile)
}

@Composable
private fun MainHost() {
    // TODO: bottom-nav host (Home / Games / Create / Friends / Profile)
}
