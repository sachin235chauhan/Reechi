package com.reechi.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.CanvasBasedWindow
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.resume

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val lifecycle = LifecycleRegistry()
    lifecycle.resume()

    val root = RootComponent(
        componentContext = DefaultComponentContext(lifecycle = lifecycle),
    )

    CanvasBasedWindow(canvasElementId = "ComposeTarget") {
        App(root = root)
    }
}
