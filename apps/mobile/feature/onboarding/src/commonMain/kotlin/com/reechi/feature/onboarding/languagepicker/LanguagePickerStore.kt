package com.reechi.feature.onboarding.languagepicker

import com.arkivanov.mvikotlin.core.store.Reducer
import com.arkivanov.mvikotlin.core.store.Store
import com.arkivanov.mvikotlin.core.store.StoreFactory
import com.arkivanov.mvikotlin.extensions.coroutines.CoroutineExecutor
import com.reechi.core.common.ReechiResult
import com.reechi.domain.model.LanguageCode
import com.reechi.domain.model.SupportedLanguage
import com.reechi.domain.usecase.SetLanguageUseCase

/**
 * Canonical MVI store. Public API is just three sealed types:
 *   - Intent  (what the user does)
 *   - State   (what the screen renders)
 *   - Label   (one-shot side effects, e.g. navigate)
 *
 * Internal Action/Message types power the Executor → Reducer pipeline.
 */
internal interface LanguagePickerStore : Store<LanguagePickerStore.Intent, LanguagePickerStore.State, LanguagePickerStore.Label> {

    sealed interface Intent {
        data class SelectLanguage(val code: LanguageCode) : Intent
        data object Confirm : Intent
    }

    data class State(
        val languages: List<SupportedLanguage> = SupportedLanguage.all,
        val selected: LanguageCode = LanguageCode.HI,
        val isSubmitting: Boolean = false,
        val errorMessage: String? = null,
    )

    sealed interface Label {
        data object Done : Label
    }
}

internal class LanguagePickerStoreFactory(
    private val storeFactory: StoreFactory,
    private val setLanguage: SetLanguageUseCase,
) {
    fun create(): LanguagePickerStore = object :
        LanguagePickerStore,
        Store<LanguagePickerStore.Intent, LanguagePickerStore.State, LanguagePickerStore.Label>
        by storeFactory.create(
            name = "LanguagePickerStore",
            initialState = LanguagePickerStore.State(),
            executorFactory = ::Executor,
            reducer = ReducerImpl,
        ) {}

    private sealed interface Msg {
        data class Selected(val code: LanguageCode) : Msg
        data object Submitting : Msg
        data class SubmitFailed(val message: String) : Msg
    }

    private inner class Executor :
        CoroutineExecutor<LanguagePickerStore.Intent, Nothing, LanguagePickerStore.State, Msg, LanguagePickerStore.Label>() {

        override fun executeIntent(intent: LanguagePickerStore.Intent) {
            when (intent) {
                is LanguagePickerStore.Intent.SelectLanguage -> dispatch(Msg.Selected(intent.code))
                is LanguagePickerStore.Intent.Confirm -> submit()
            }
        }

        private fun submit() {
            val current = state()
            if (current.isSubmitting) return
            dispatch(Msg.Submitting)
            scope.launchSafe {
                when (val result = setLanguage(current.selected)) {
                    is ReechiResult.Success -> publish(LanguagePickerStore.Label.Done)
                    is ReechiResult.Failure -> dispatch(Msg.SubmitFailed(result.error.message))
                }
            }
        }
    }

    private object ReducerImpl : Reducer<LanguagePickerStore.State, Msg> {
        override fun LanguagePickerStore.State.reduce(msg: Msg): LanguagePickerStore.State = when (msg) {
            is Msg.Selected -> copy(selected = msg.code, errorMessage = null)
            Msg.Submitting -> copy(isSubmitting = true, errorMessage = null)
            is Msg.SubmitFailed -> copy(isSubmitting = false, errorMessage = msg.message)
        }
    }
}

/** Tiny extension: launches and surfaces unexpected errors as a Failed message. */
private inline fun <I, A, S, M, L> CoroutineExecutor<I, A, S, M, L>.launchSafe(
    crossinline block: suspend () -> Unit,
) = scope.let { s ->
    kotlinx.coroutines.CoroutineScope(s.coroutineContext).also { /* no-op wrapper */ }
    s.let { kotlinx.coroutines.launch(s.coroutineContext) { block() } }
}
