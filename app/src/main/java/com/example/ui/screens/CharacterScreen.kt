package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.UserSettings
import com.example.ui.components.GlassCard
import com.example.ui.components.GlowPillChip
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.NodeCharacterRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

private val ALL_TRAITS = listOf(
    "Intelligent", "Calm", "Professional", "Helpful",
    "Natural", "Respectful", "Concise", "Analytical",
    "Warm", "Creative", "Honest", "Focused"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onSaveCharacter: (List<String>, String, String) -> Unit
) {
    var selectedTraits by remember(settings.personalityTraits) {
        mutableStateOf(settings.personalityTraits.toSet())
    }
    var customInstructions by remember(settings.customInstructions) {
        mutableStateOf(settings.customInstructions)
    }
    var languageCode by remember(settings.languageCode) {
        mutableStateOf(settings.languageCode)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Character & Persona",
            subtitle = "Define FRIDAY's voice tone, traits, and instructions",
            accentColor = NodeCharacterRed,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GlassCard(borderColor = NodeCharacterRed.copy(alpha = 0.4f)) {
                    Text("Primary Language", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Controls speech recognition, response language, and voice synthesis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlowPillChip(
                            label = "English",
                            accent = NodeCharacterRed,
                            selected = languageCode == "en",
                            onClick = { languageCode = "en" }
                        )
                        GlowPillChip(
                            label = "हिन्दी (Hindi)",
                            accent = NodeCharacterRed,
                            selected = languageCode == "hi",
                            onClick = { languageCode = "hi" }
                        )
                    }
                }
            }

            item {
                GlassCard {
                    Text("Personality Traits", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ALL_TRAITS.forEach { trait ->
                            val active = trait in selectedTraits
                            GlowPillChip(
                                label = trait,
                                accent = NodeCharacterRed,
                                selected = active,
                                onClick = {
                                    selectedTraits = if (active) selectedTraits - trait else selectedTraits + trait
                                }
                            )
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Text("Custom Instructions", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Optional guidance injected into every FRIDAY conversation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customInstructions,
                        onValueChange = { customInstructions = it },
                        placeholder = { Text("e.g., Always explain Android code cleanly step by step.") },
                        minLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("character_instructions_input")
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        onSaveCharacter(selectedTraits.toList(), customInstructions, languageCode)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NodeCharacterRed,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_character_button")
                ) {
                    Text("Save Persona", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
