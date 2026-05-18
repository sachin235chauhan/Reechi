package app.reechi.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.reechi.nav.MainComponent

/**
 * Phase 3 stub of the home tab host. Phase 5 expands this into bottom-bar
 * navigation with Home / Games / Chat / Notifications / Profile.
 */
@Composable
fun HomeScreen(component: MainComponent) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Button(onClick = { component.openRoom("dev-room-1") }) {
            Text("Open dev room")
        }
    }
}
