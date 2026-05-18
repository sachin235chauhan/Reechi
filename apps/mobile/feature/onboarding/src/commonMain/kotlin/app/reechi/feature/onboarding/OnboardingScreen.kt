package app.reechi.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.reechi.nav.OnboardingComponent

/**
 * Phase 3 stub. Real welcome -> phone OTP -> profile -> interests flow
 * lands in Phase 4.
 */
@Composable
fun OnboardingScreen(component: OnboardingComponent) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Welcome to Reechi")
        Button(onClick = component::onCompleted, modifier = Modifier.padding(top = 16.dp)) {
            Text("Skip onboarding (dev)")
        }
    }
}
