package pt.uptomar.dam2026.flowtask.backend.config

import java.time.Clock
import java.time.ZoneId
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Relógio usado para saber que dia é hoje (`LocalDate.now(clock)`).
 *
 * O servidor de produção está em UTC; com a hora de Portugal, "hoje" é o mesmo dia para o backend e
 * para quem usa a app, também perto da meia-noite. Nos testes troca-se por um relógio fixo.
 */
@Configuration
class TimeConfig {

    @Bean
    fun clock(): Clock = Clock.system(ZoneId.of("Europe/Lisbon"))
}
