package com.reechi.app

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.value.Value
import com.reechi.feature.onboarding.OnboardingComponent
import kotlinx.serialization.Serializable

/**
 * Top-level navigation host. Maps to the navigation graph defined in
 * docs/architecture.md (Phase 3).
 *
 * For MVP, a single Decompose stack drives Splash → Onboarding → Main.
 * Per-feature components manage their own internal sub-stacks.
 */
class RootComponent(
    componentContext: ComponentContext,
) : ComponentContext by componentContext {

    private val nav = StackNavigation<Config>()

    val stack: Value<ChildStack<*, Child>> = childStack(
        source = nav,
        serializer = Config.serializer(),
        initialConfiguration = Config.Splash,
        handleBackButton = true,
        childFactory = ::createChild,
    )

    private fun createChild(config: Config, ctx: ComponentContext): Child = when (config) {
        Config.Splash -> Child.Splash
        Config.Onboarding -> Child.Onboarding(
            OnboardingComponent(componentContext = ctx),
        )
        Config.Main -> Child.Main
    }

    @Serializable
    private sealed interface Config {
        @Serializable data object Splash : Config
        @Serializable data object Onboarding : Config
        @Serializable data object Main : Config
    }

    sealed interface Child {
        data object Splash : Child
        data class Onboarding(val component: OnboardingComponent) : Child
        data object Main : Child
    }
}
