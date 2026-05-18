package com.reechi.feature.onboarding

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.pop
import com.arkivanov.decompose.router.stack.push
import com.arkivanov.decompose.value.Value
import com.reechi.feature.onboarding.languagepicker.LanguagePickerComponent
import kotlinx.serialization.Serializable

/**
 * Onboarding sub-graph: language → phone → otp → profile → interests → done.
 *
 * Only LanguagePicker is wired in this skeleton; the rest are placeholders to
 * keep the navigation graph compiling. Phase 5 fills them in.
 */
class OnboardingComponent(
    componentContext: ComponentContext,
    private val onFinished: () -> Unit = {},
) : ComponentContext by componentContext {

    private val nav = StackNavigation<Config>()

    val stack: Value<ChildStack<*, Child>> = childStack(
        source = nav,
        serializer = Config.serializer(),
        initialConfiguration = Config.LanguagePicker,
        handleBackButton = true,
        childFactory = ::createChild,
    )

    private fun createChild(config: Config, ctx: ComponentContext): Child = when (config) {
        Config.LanguagePicker -> Child.LanguagePicker(
            LanguagePickerComponent(
                componentContext = ctx,
                onLanguageSelected = { nav.push(Config.PhoneAuth) },
            ),
        )
        Config.PhoneAuth -> Child.PhoneAuth        // TODO Phase 5
        Config.Otp -> Child.Otp                    // TODO Phase 5
        Config.ProfileSetup -> Child.ProfileSetup  // TODO Phase 5
        Config.Interests -> Child.Interests        // TODO Phase 5
    }

    fun onBack() = nav.pop()

    @Serializable
    private sealed interface Config {
        @Serializable data object LanguagePicker : Config
        @Serializable data object PhoneAuth : Config
        @Serializable data object Otp : Config
        @Serializable data object ProfileSetup : Config
        @Serializable data object Interests : Config
    }

    sealed interface Child {
        data class LanguagePicker(val component: LanguagePickerComponent) : Child
        data object PhoneAuth : Child
        data object Otp : Child
        data object ProfileSetup : Child
        data object Interests : Child
    }
}
