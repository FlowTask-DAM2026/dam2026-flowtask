package pt.uptomar.dam2026.flowtask

import android.app.Application
import pt.uptomar.dam2026.flowtask.di.AppContainer

/**
 * Ponto de entrada da app, criado pelo Android antes de qualquer ecrã.
 *
 * Constrói o [AppContainer] uma única vez, para que todos os ViewModels partilhem as mesmas
 * dependências (ADR-0013). Está registada no `AndroidManifest.xml` (`android:name`).
 */
class FlowTaskApplication : Application() {

    /** Dependências partilhadas pela app inteira. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
