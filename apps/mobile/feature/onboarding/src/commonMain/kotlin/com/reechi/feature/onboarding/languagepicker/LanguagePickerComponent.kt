package com.reechi.feature.onboarding.languagepicker

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.mvikotlin.core.instancekeeper.getStore
import com.arkivanov.mvikotlin.core.store.StoreFactory
import com.arkivanov.mvikotlin.extensions.coroutines.labels
import com.arkivanov.mvikotlin.extensions.coroutines.stateFlow
import com.reechi.domain.model.LanguageCode
import com.reechi.domain.usecase.SetLanguageUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Public component for the Language Picker screen. The Composable observes
 * [state] and dispatches [Intent]s; one-shot navigation goes via [onLanguageSelected].
 */
class LanguagePickerComponent internal constructor(
    componentContext: ComponentContext,
    storeFactory: StoreFactory,
    setLanguage: SetLanguageUseCase,
    private val onLanguageSelected: () -> Unit,
) : ComponentContext by componentContext {

    /** Convenience constructor wires DI defaults. Replace via Koin in Phase 5. */
    constructor(
        componentContext: ComponentContext,
        onLanguageSelected: () -> Unit,
    ) : this(
        componentContext = componentContext,
        storeFactory = com.arkivanov.mvikotlin.main.store.DefaultStoreFactory(),
        setLanguage = SetLanguageUseCase(NoopUserRepository),
        onLanguageSelected = onLanguageSelected,
    )

    private val store = instanceKeeper.getStore {
        LanguagePickerStoreFactory(storeFactory, setLanguage).create()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main).also {
        lifecycle.doOnDestroy { it.cancel() }
    }

    val state: StateFlow<LanguagePickerStore.State> = store.stateFlow

    init {
        store.labels
            .onEach { label ->
                if (label is LanguagePickerStore.Label.Done) onLanguageSelected()
            }
            .launchIn(scope)
    }

    fun onLanguageClicked(code: LanguageCode) {
        store.accept(LanguagePickerStore.Intent.SelectLanguage(code))
    }

    fun onContinueClicked() {
        store.accept(LanguagePickerStore.Intent.Confirm)
    }
}
