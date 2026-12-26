package pt.uptomar.dam2026.flowtask.backend.event

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import pt.uptomar.dam2026.flowtask.backend.user.User

/**
 * Evento do calendário de um utilizador (tabela `events`, ADR-0010). Cada utilizador tem um só
 * calendário, por isso o evento aponta diretamente para o dono.
 */
@Entity
@Table(name = "events")
class Event(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var owner: User,

    /** Até 100 caracteres. */
    var title: String,

    // "date" é uma palavra reservada do SQL, daí o nome event_date.
    @Column(name = "event_date")
    var date: LocalDate,

    var startTime: LocalTime,

    /** Posterior a [startTime] (restrição `events_end_after_start`). */
    var endTime: LocalTime,

    /** Até 100 caracteres. */
    var location: String? = null,

    /** Até 1000 caracteres. */
    var description: String? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @CreationTimestamp
    var createdAt: Instant? = null

    @UpdateTimestamp
    var updatedAt: Instant? = null
}
