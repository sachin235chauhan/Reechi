package app.reechi

import androidx.compose.ui.window.ComposeUIViewController
import app.reechi.di.appModule
import app.reechi.nav.DefaultRootComponent
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import org.koin.core.context.startKoin

private val koinStarted by lazy {
    startKoin { modules(appModule) }
    true
}

/**
 * Called from Swift in iosApp/iosApp/iOSApp.swift:
 *   ComposeView { MainViewControllerKt.MainViewController() }
 */
fun MainViewController() = ComposeUIViewController {
    @Suppress("UNUSED_EXPRESSION") koinStarted
    val lifecycle = remember { LifecycleRegistry() }
    val root = remember {
        DefaultRootComponent(
            componentContext = DefaultComponentContext(lifecycle = lifecycle),
        )
    }
    ReechiApp(root)
}
