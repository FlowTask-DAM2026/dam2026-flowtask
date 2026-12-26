package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskScaffold
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Tag da lista do ecrã de ajuda, usada pelos testes de UI para fazer scroll. */
const val HELP_LIST_TAG = "help_list"

/**
 * Ecrã de ajuda com o formato, as palavras-chave e os exemplos prontos a dizer dos comandos de voz
 * (ADR-0011, issue #44), acessível a partir do ecrã de gravação de voz.
 */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    FlowTaskScaffold(title = stringResource(R.string.help_title), onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.testTag(HELP_LIST_TAG),
            contentPadding = padding,
        ) {
            item {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.help_intro),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.help_tip_colon),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            helpSectionHeader(R.string.help_section_examples)
            items(HelpContent.examples, key = { it.spokenCommand }) { example ->
                ExampleCommandCard(example)
            }

            helpSectionHeader(R.string.help_section_actions)
            items(HelpContent.actions, key = { it.title }) { action ->
                ActionGuideRow(action)
            }

            helpSectionHeader(R.string.help_section_keywords)
            items(HelpContent.keywords, key = { it.keyword }) { keywordGuide ->
                KeywordGuideRow(keywordGuide)
            }

            helpSectionHeader(R.string.help_section_dates_times)
            item {
                DateTimeFormatRow(
                    title = R.string.help_dates_title,
                    examples = R.string.help_dates_examples,
                )
            }
            item {
                DateTimeFormatRow(
                    title = R.string.help_times_title,
                    examples = R.string.help_times_examples,
                )
            }
        }
    }
}

private fun LazyListScope.helpSectionHeader(@StringRes title: Int) {
    item {
        Column {
            HorizontalDivider(Modifier.padding(top = 8.dp))
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun ExampleCommandCard(example: VoiceCommandExample) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(example.label),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = example.spokenCommand,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(example.expectedResult),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActionGuideRow(action: VoiceActionGuide) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(action.title),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(action.acceptedPhrases),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun KeywordGuideRow(guide: VoiceKeywordGuide) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = guide.keyword,
            style = MaterialTheme.typography.titleSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(guide.description),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(R.string.help_applies_to_format, stringResource(guide.appliesTo)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DateTimeFormatRow(@StringRes title: Int, @StringRes examples: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(examples),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HelpScreenPreview() {
    FlowTaskTheme { HelpScreen(onBack = {}) }
}
