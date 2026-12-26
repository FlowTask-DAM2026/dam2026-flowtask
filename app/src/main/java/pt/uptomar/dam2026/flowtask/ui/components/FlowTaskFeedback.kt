package pt.uptomar.dam2026.flowtask.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Tags usadas pelos testes de UI dos estados comuns de erro, carregamento e offline (issue #45). */
object FlowTaskFeedbackTags {
    const val LOADING = "feedback_loading"
    const val ERROR = "feedback_error"
    const val RETRY_BUTTON = "feedback_retry_button"
    const val EMPTY = "feedback_empty"
    const val OFFLINE_BANNER = "feedback_offline_banner"
}

/**
 * Estado de carregamento partilhado entre todos os ecrãs. Quando [isServerWaking] é verdadeiro
 * (ex.: primeiro pedido após 15 minutos no plano gratuito do Render, ADR-0004), explica ao
 * utilizador porque pode demorar alguns segundos.
 */
@Composable
fun FlowTaskLoadingState(
    modifier: Modifier = Modifier,
    isServerWaking: Boolean = false,
    message: String = stringResource(
        if (isServerWaking) R.string.feedback_loading_server_waking else R.string.feedback_loading_default,
    ),
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag(FlowTaskFeedbackTags.LOADING),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator()
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            if (isServerWaking) {
                Text(
                    text = stringResource(R.string.feedback_loading_server_waking_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Estado de erro com mensagem clara em português e botão "Tentar de novo" (issue #45). */
@Composable
fun FlowTaskErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.feedback_error_title),
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag(FlowTaskFeedbackTags.ERROR),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag(FlowTaskFeedbackTags.RETRY_BUTTON),
            ) {
                Text(stringResource(R.string.feedback_retry_action))
            }
        }
    }
}

/** Estado vazio para listas sem registos (boards, tarefas ou dias sem eventos), nunca deixando o ecrã em branco. */
@Composable
fun FlowTaskEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag(FlowTaskFeedbackTags.EMPTY),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                OutlinedButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/**
 * Aviso persistente apresentado no topo de um ecrã quando o utilizador está sem ligação à Internet
 * mas a consultar dados guardados na cache local Room (ADR-0008, issue #45).
 */
@Composable
fun OfflineCacheBanner(
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag(FlowTaskFeedbackTags.OFFLINE_BANNER),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.feedback_offline_banner_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.feedback_offline_banner_body),
                style = MaterialTheme.typography.bodySmall,
            )
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag(FlowTaskFeedbackTags.RETRY_BUTTON),
                ) {
                    Text(stringResource(R.string.feedback_retry_action))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OfflineBannerPreview() {
    FlowTaskTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OfflineCacheBanner(onRetry = {})
        }
    }
}
