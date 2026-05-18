package com.reechi.app

import androidx.compose.ui.window.ComposeUIViewController
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.resume

/**
 * iOS entry point. The Swift side calls [MainViewController] from
 * `iosApp/iosApp/iOSApp.swift`:
 *
 *   ContentView { MainViewControllerKt.MainViewController() }
 */
@Suppress("FunctionName")
fun MainViewController() = ComposeUIViewController {
    val lifecycle = LifecycleRegistry()
    lifecycle.resume()

    val root = RootComponent(
        componentContext = DefaultComponentContext(lifecycle = lifecycle),
    )

    App(root = root)
}
