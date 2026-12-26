package pt.uptomar.dam2026.flowtask.ui.voice

import androidx.annotation.StringRes
import pt.uptomar.dam2026.flowtask.R

/**
 * Conteúdo estruturado do ecrã de ajuda dos comandos de voz (ADR-0011, issue #44).
 *
 * Mantém a tabela de ações, as 9 palavras-chave e os exemplos prontos a dizer num único sítio para
 * poderem ser verificados automaticamente nos testes unitários contra a gramática do ADR-0011.
 */
object HelpContent {

    val actions = listOf(
        VoiceActionGuide(
            title = R.string.help_action_task_title,
            acceptedPhrases = R.string.help_action_task_phrases,
        ),
        VoiceActionGuide(
            title = R.string.help_action_event_title,
            acceptedPhrases = R.string.help_action_event_phrases,
        ),
    )

    val keywords = listOf(
        VoiceKeywordGuide(
            keyword = "board:",
            description = R.string.help_keyword_board_desc,
            appliesTo = R.string.help_scope_task_or_event,
        ),
        VoiceKeywordGuide(
            keyword = "titulo:",
            description = R.string.help_keyword_titulo_desc,
            appliesTo = R.string.help_scope_task_or_event,
        ),
        VoiceKeywordGuide(
            keyword = "descricao:",
            description = R.string.help_keyword_descricao_desc,
            appliesTo = R.string.help_scope_task_or_event,
        ),
        VoiceKeywordGuide(
            keyword = "prioridade:",
            description = R.string.help_keyword_prioridade_desc,
            appliesTo = R.string.help_scope_task,
        ),
        VoiceKeywordGuide(
            keyword = "coluna:",
            description = R.string.help_keyword_coluna_desc,
            appliesTo = R.string.help_scope_task,
        ),
        VoiceKeywordGuide(
            keyword = "data:",
            description = R.string.help_keyword_data_desc,
            appliesTo = R.string.help_scope_task_or_event,
        ),
        VoiceKeywordGuide(
            keyword = "hora:",
            description = R.string.help_keyword_hora_desc,
            appliesTo = R.string.help_scope_event,
        ),
        VoiceKeywordGuide(
            keyword = "fim:",
            description = R.string.help_keyword_fim_desc,
            appliesTo = R.string.help_scope_event,
        ),
        VoiceKeywordGuide(
            keyword = "local:",
            description = R.string.help_keyword_local_desc,
            appliesTo = R.string.help_scope_event,
        ),
    )

    /**
     * Exemplos prontos a dizer que seguem exatamente a gramática do ADR-0011 e os passos do
     * walkthrough da Fase 5 (FlowTask-Plan-1).
     */
    val examples = listOf(
        VoiceCommandExample(
            label = R.string.help_example_1_label,
            spokenCommand = "Cria uma tarefa, board: Pessoal, titulo: estudar arquitetura de software.",
            expectedResult = R.string.help_example_1_result,
        ),
        VoiceCommandExample(
            label = R.string.help_example_2_label,
            spokenCommand = "Cria uma tarefa, board: Kanban, titulo: preparar relatório de DAM, prioridade: alta, data: amanhã.",
            expectedResult = R.string.help_example_2_result,
        ),
        VoiceCommandExample(
            label = R.string.help_example_3_label,
            spokenCommand = "Agenda uma reunião para amanhã às 15 horas, titulo: reunião de equipa, board: calendario.",
            expectedResult = R.string.help_example_3_result,
        ),
        VoiceCommandExample(
            label = R.string.help_example_4_label,
            spokenCommand = "Marca um evento, data: 15/12, hora: 14:30, fim: 16:00, local: Sala O203, titulo: defesa do projeto.",
            expectedResult = R.string.help_example_4_result,
        ),
    )
}

data class VoiceActionGuide(
    @StringRes val title: Int,
    @StringRes val acceptedPhrases: Int,
)

data class VoiceKeywordGuide(
    val keyword: String,
    @StringRes val description: Int,
    @StringRes val appliesTo: Int,
)

data class VoiceCommandExample(
    @StringRes val label: Int,
    val spokenCommand: String,
    @StringRes val expectedResult: Int,
)
