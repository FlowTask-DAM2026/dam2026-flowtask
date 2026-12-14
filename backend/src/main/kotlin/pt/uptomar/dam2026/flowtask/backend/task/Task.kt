package pt.uptomar.dam2026.flowtask.backend.task

import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import java.time.LocalDate
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import pt.uptomar.dam2026.flowtask.backend.board.Board

/** Prioridade de uma tarefa (ADR-0010). Os nomes são os valores guardados e enviados em JSON. */
enum class Priority { BAIXA, MEDIA, ALTA }

/** As três colunas fixas de um board Kanban (ADR-0010). */
enum class KanbanColumn { A_FAZER, EM_CURSO, CONCLUIDO }

/** Tarefa de um board (tabela `tasks`, ADR-0010). O dono é o dono do board. */
@Entity
@Table(name = "tasks")
class Task(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "board_id")
    var board: Board,

    /** Até 100 caracteres. */
    var title: String,

    /** Até 1000 caracteres. */
    var description: String? = null,

    // EnumType.STRING guarda o nome ("MEDIA"), como pede a restrição CHECK do esquema.
    @Enumerated(EnumType.STRING)
    var priority: Priority = Priority.MEDIA,

    @Enumerated(EnumType.STRING)
    var kanbanColumn: KanbanColumn = KanbanColumn.A_FAZER,

    /** Data limite opcional. */
    var dueDate: LocalDate? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @CreationTimestamp
    var createdAt: Instant? = null

    @UpdateTimestamp
    var updatedAt: Instant? = null
}
