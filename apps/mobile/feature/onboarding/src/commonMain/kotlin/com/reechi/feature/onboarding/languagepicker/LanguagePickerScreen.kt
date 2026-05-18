package com.reechi.feature.onboarding.languagepicker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.reechi.core.designsystem.LocalReechiSpacing
import com.reechi.domain.model.SupportedLanguage
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.collectAsState

/**
 * Stateless rendering. Only depends on a [StateFlow] of state and lambda
 * callbacks — fully testable in isolation. The Component owns lifecycle.
 */
@Composable
fun LanguagePickerScreen(component: LanguagePickerComponent) {
    val state by component.state.collectAsState()
    val spacing = LocalReechiSpacing.current

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(spacing.l)) {
            Text(
                text = "Choose your language",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(bottom = spacing.s),
            )
            Text(
                text = "You can change this later in Settings",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                modifier = Modifier.padding(bottom = spacing.l),
            )

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(state.languages) { lang ->
                    LanguageRow(
                        language = lang,
                        isSelected = lang.code == state.selected,
                        onClick = { component.onLanguageClicked(lang.code) },
                    )
                }
            }

            state.errorMessage?.let { msg ->
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = spacing.s),
                )
            }

            Button(
                onClick = { component.onContinueClicked() },
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth().padding(top = spacing.m),
            ) {
                Text(if (state.isSubmitting) "Saving..." else "Continue")
            }
        }
    }
}

@Composable
private fun LanguageRow(
    language: SupportedLanguage,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = LocalReechiSpacing.current
    val bg = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
             else MaterialTheme.colorScheme.surface
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = spacing.xs)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(enabled = language.isLaunchSupported, onClick = onClick)
            .padding(spacing.l),
    ) {
        Column {
            Text(
                text = language.nativeName,
                style = MaterialTheme.typography.titleMedium,
                color = if (language.isLaunchSupported) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            )
            Text(
                text = if (language.isLaunchSupported) language.englishName
                       else "${language.englishName} — coming soon",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
        if (isSelected) {
            Text(
                text = "✓",
                modifier = Modifier.align(Alignment.CenterEnd),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
