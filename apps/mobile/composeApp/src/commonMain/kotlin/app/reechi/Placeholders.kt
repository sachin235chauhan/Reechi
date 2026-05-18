package app.reechi

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.reechi.nav.PaymentComponent
import app.reechi.nav.SplashComponent
import kotlinx.coroutines.delay

/**
 * Tiny placeholders so the navigation graph compiles end-to-end.
 * Real screens land in their respective feature modules in later phases.
 */

@Composable
internal fun SplashPlaceholder(component: SplashComponent) {
    LaunchedEffect(Unit) {
        delay(800)
        component.onReady(authed = false)   // phase 4 will read real auth state
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Reechi")
    }
}

@Composable
internal fun PaymentPlaceholder(component: PaymentComponent) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Payment - to be implemented in Phase 7")
    }
}
