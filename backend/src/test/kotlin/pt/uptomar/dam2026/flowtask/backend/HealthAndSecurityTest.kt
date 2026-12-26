package pt.uptomar.dam2026.flowtask.backend

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get

/**
 * Issue 0.5: o backend arranca contra um PostgreSQL real, o `/actuator/health` responde UP e
 * tudo o resto está protegido pelo Spring Security.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class HealthAndSecurityTest(@Autowired private val mockMvc: MockMvc) {

    @Test
    fun `health endpoint is public and reports UP with the database`() {
        mockMvc.get("/actuator/health").andExpect {
            status { isOk() }
            jsonPath("$.status") { value("UP") }
        }
    }

    @Test
    fun `other endpoints are refused without authentication`() {
        mockMvc.get("/api/boards").andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }

    @Test
    fun `other actuator endpoints are not exposed publicly`() {
        mockMvc.get("/actuator/env").andExpect {
            status { isUnauthorized() }
            jsonPath("$.codigo") { value("NAO_AUTENTICADO") }
        }
    }
}
