package pt.uptomar.dam2026.flowtask.ui.about

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pt.uptomar.dam2026.flowtask.R
import pt.uptomar.dam2026.flowtask.ui.components.FlowTaskScaffold
import pt.uptomar.dam2026.flowtask.ui.theme.FlowTaskTheme

/** Tag da lista, usada pelos testes de UI para fazer scroll. */
const val ABOUT_LIST_TAG = "about_list"

/**
 * Ecrã Sobre, obrigatório pelas regras de DAM (ADR-0014): curso, unidade curricular, ano letivo,
 * autores (número, nome e fotografia) e todas as bibliotecas, frameworks e serviços usados, com
 * a ligação para a origem de cada um.
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    FlowTaskScaffold(title = stringResource(R.string.about_title), onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.testTag(ABOUT_LIST_TAG),
            contentPadding = padding,
        ) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.about_app_description), style = MaterialTheme.typography.bodyLarge)
                }
            }

            sectionHeader(R.string.about_section_course)
            item { LabeledValue(R.string.about_course_label, R.string.about_course) }
            item { LabeledValue(R.string.about_uc_label, R.string.about_uc) }
            item { LabeledValue(R.string.about_year_label, R.string.about_year) }

            sectionHeader(R.string.about_section_authors)
            items(AboutContent.authors) { AuthorRow(it) }

            creditSection(R.string.about_section_app_libraries, AboutContent.appLibraries)
            creditSection(R.string.about_section_backend, AboutContent.backend)
            creditSection(R.string.about_section_services, AboutContent.services)
        }
    }
}

private fun LazyListScope.sectionHeader(@StringRes title: Int) {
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

private fun LazyListScope.creditSection(@StringRes title: Int, credits: List<Credit>) {
    sectionHeader(title)
    items(credits, key = { it.name }) { CreditRow(it) }
}

@Composable
private fun LabeledValue(@StringRes label: Int, @StringRes value: Int) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
        Text(stringResource(value), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun AuthorRow(author: Author) {
    val name = stringResource(author.name)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(
            painter = painterResource(author.photo),
            contentDescription = stringResource(R.string.about_author_photo, name),
            contentScale = ContentScale.Crop,
            // Só a imagem provisória (vetorial) é pintada; as fotografias reais ficam com as suas cores.
            colorFilter = if (author.photo == R.drawable.ic_author_placeholder) {
                ColorFilter.tint(MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                null
            },
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape),
        )
        Column {
            Text(name, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.about_author_number, stringResource(author.number)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** Uma biblioteca ou serviço; tocar abre a página oficial no navegador. */
@Composable
private fun CreditRow(credit: Credit) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.action_open_link, credit.name),
                role = Role.Button,
            ) { uriHandler.openUri(credit.url) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(credit.name, style = MaterialTheme.typography.titleSmall)
        Text(stringResource(credit.purpose), style = MaterialTheme.typography.bodyMedium)
        Text(
            credit.url,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AboutScreenPreview() {
    FlowTaskTheme { AboutScreen(onBack = {}) }
}
