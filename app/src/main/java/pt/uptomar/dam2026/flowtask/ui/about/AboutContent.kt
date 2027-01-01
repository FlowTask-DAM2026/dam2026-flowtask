package pt.uptomar.dam2026.flowtask.ui.about

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import pt.uptomar.dam2026.flowtask.R

/** Um autor do trabalho, como exigem as regras de DAM: número, nome e fotografia. */
data class Author(
    @StringRes val name: Int,
    @StringRes val number: Int,
    @DrawableRes val photo: Int,
)

/**
 * Uma biblioteca, framework ou serviço usado pela FlowTask, com a sua origem.
 *
 * @param name nome próprio (não se traduz).
 * @param purpose para que é usado, em português.
 * @param url página oficial.
 * @param coordinates prefixos `grupo:artefacto` das dependências Gradle que este crédito cobre;
 *   o teste `AboutLibrariesTest` usa-os para garantir que nenhuma dependência fica de fora.
 */
data class Credit(
    val name: String,
    @StringRes val purpose: Int,
    val url: String,
    val coordinates: List<String> = emptyList(),
)

/**
 * Conteúdo do ecrã Sobre. Sempre que se adiciona uma biblioteca ao `app/build.gradle.kts`,
 * ou uma dependência ou serviço ao backend, acrescenta-se aqui (ADR-0013, ADR-0014).
 */
object AboutContent {

    val authors = listOf(
        Author(R.string.about_author_1_name, R.string.about_author_1_number, R.drawable.ic_author_placeholder),
        Author(R.string.about_author_2_name, R.string.about_author_2_number, R.drawable.ic_author_placeholder),
    )

    val appLibraries = listOf(
        Credit("Jetpack Compose e Material 3", R.string.credit_compose, "https://developer.android.com/compose", listOf("androidx.compose")),
        Credit("AndroidX Activity", R.string.credit_activity, "https://developer.android.com/jetpack/androidx/releases/activity", listOf("androidx.activity")),
        Credit("AndroidX Core KTX", R.string.credit_core_ktx, "https://developer.android.com/kotlin/ktx", listOf("androidx.core")),
        Credit("Lifecycle e ViewModel", R.string.credit_lifecycle, "https://developer.android.com/topic/libraries/architecture/viewmodel", listOf("androidx.lifecycle")),
        Credit("Navigation Compose", R.string.credit_navigation, "https://developer.android.com/develop/ui/compose/navigation", listOf("androidx.navigation")),
        Credit("kotlinx.serialization", R.string.credit_serialization, "https://github.com/Kotlin/kotlinx.serialization", listOf("org.jetbrains.kotlinx:kotlinx-serialization")),
        Credit("Retrofit", R.string.credit_retrofit, "https://square.github.io/retrofit/", listOf("com.squareup.retrofit2")),
        Credit("OkHttp", R.string.credit_okhttp, "https://square.github.io/okhttp/", listOf("com.squareup.okhttp3")),
        Credit("Room", R.string.credit_room, "https://developer.android.com/training/data-storage/room", listOf("androidx.room")),
        Credit("DataStore", R.string.credit_datastore, "https://developer.android.com/topic/libraries/architecture/datastore", listOf("androidx.datastore")),
        Credit("Credential Manager", R.string.credit_credentials, "https://developer.android.com/identity/credential-manager", listOf("androidx.credentials")),
        Credit("Google Identity (Sign in with Google)", R.string.credit_googleid, "https://developer.android.com/identity/sign-in/credential-manager-siwg", listOf("com.google.android.libraries.identity.googleid")),
        Credit("Kotlin Coroutines e Flow", R.string.credit_coroutines, "https://github.com/Kotlin/kotlinx.coroutines", listOf("org.jetbrains.kotlinx:kotlinx-coroutines")),
        Credit("Material Symbols", R.string.credit_material_symbols, "https://fonts.google.com/icons"),
    )

    val backend = listOf(
        Credit("Spring Boot", R.string.credit_spring_boot, "https://spring.io/projects/spring-boot"),
        Credit("Spring Security", R.string.credit_spring_security, "https://spring.io/projects/spring-security"),
        Credit("Spring Data JPA", R.string.credit_spring_data_jpa, "https://spring.io/projects/spring-data-jpa"),
        Credit("Flyway", R.string.credit_flyway, "https://github.com/flyway/flyway"),
        Credit("PostgreSQL", R.string.credit_postgresql, "https://www.postgresql.org"),
        Credit("Testcontainers", R.string.credit_testcontainers, "https://testcontainers.com"),
    )

    val services = listOf(
        Credit("Groq", R.string.credit_groq, "https://console.groq.com/docs/speech-to-text"),
        Credit("Microsoft Azure", R.string.credit_azure, "https://azure.microsoft.com/products/container-apps"),
        Credit("Neon", R.string.credit_neon, "https://neon.com"),
    )

    val allCredits: List<Credit> get() = appLibraries + backend + services
}
