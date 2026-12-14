package pt.uptomar.dam2026.flowtask.backend.board

import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import pt.uptomar.dam2026.flowtask.backend.user.User

/**
 * Board Kanban de um utilizador (tabela `boards`, ADR-0010). As colunas são fixas e as tarefas
 * apontam para o board, por isso o board não tem lista de tarefas: apagá-lo apaga as tarefas na
 * base de dados (`on delete cascade`).
 */
@Entity
@Table(name = "boards")
class Board(
    /** Dono do board; só ele o vê e altera. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var owner: User,

    /** Até 50 caracteres, único por utilizador sem distinguir maiúsculas. */
    var name: String,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @CreationTimestamp
    var createdAt: Instant? = null

    @UpdateTimestamp
    var updatedAt: Instant? = null
}
