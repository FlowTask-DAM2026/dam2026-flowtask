plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // Gera os serializadores de JSON das classes @Serializable (DTOs da API e rotas da navegação).
    alias(libs.plugins.kotlin.serialization)
    // Processador de anotações usado pelo compilador do Room.
    alias(libs.plugins.ksp)
    // Exporta o esquema da base de dados Room para app/schemas, para versionar as migrações.
    alias(libs.plugins.androidx.room)
}

android {
    namespace = "pt.uptomar.dam2026.flowtask"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "pt.uptomar.dam2026.flowtask"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            val debugApiUrl = (providers.gradleProperty("FLOWTASK_API_URL").orNull ?: "http://10.0.2.2:8080/")
                .trimEnd('/') + "/"
            buildConfigField("String", "API_BASE_URL", "\"$debugApiUrl\"")
        }
        release {
            // Ainda não há backend publicado (ADR-0016): ".invalid" nunca resolve. A tarefa 7.1 põe aqui o URL do Azure.
            val releaseApiUrl = (providers.gradleProperty("FLOWTASK_API_URL").orNull ?: "https://flowtask-backend.invalid/")
                .trimEnd('/') + "/"
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiUrl\"")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        // Anotações como @StringRes em parâmetros de construtores aplicam-se também à propriedade,
        // que será o comportamento por omissão em versões futuras do Kotlin.
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

// Cada biblioteca aqui tem de aparecer também no ecrã Sobre (ui/about/AboutContent.kt);
// o teste AboutLibrariesTest falha se faltar alguma.
dependencies {
    // Jetpack Compose + Material 3: interface declarativa (ADR-0002).
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    // Activity Compose: liga a MainActivity ao Compose (setContent).
    implementation(libs.androidx.activity.compose)
    // Core KTX: extensões Kotlin para as APIs base do Android.
    implementation(libs.androidx.core.ktx)
    // Lifecycle: ViewModels ligados aos ecrãs e recolha de StateFlow respeitando o ciclo de vida (ADR-0013).
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // Navigation Compose: navegação entre ecrãs com rotas tipadas (ADR-0013).
    implementation(libs.androidx.navigation.compose)
    // kotlinx.serialization: conversão de JSON da API e argumentos das rotas.
    implementation(libs.kotlinx.serialization.json)
    // Retrofit + OkHttp: chamadas à API REST do backend e interceptor do token (ADR-0003, ADR-0007).
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    // Room: cache local dos boards, tarefas e eventos (ADR-0008).
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    // DataStore: tokens e preferências, como o último board usado (ADR-0007, ADR-0012).
    implementation(libs.androidx.datastore.preferences)
    // Credential Manager + Google Identity: "Entrar com Google" (ADR-0007).
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
