package pt.uptomar.dam2026.flowtask.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import pt.uptomar.dam2026.flowtask.FlowTaskApplication

/** Issue 0.1: a app arranca com a FlowTaskApplication e os ViewModels chegam ao AppContainer. */
@RunWith(AndroidJUnit4::class)
class AppContainerTest {

    private class ProbeViewModel(val container: AppContainer) : ViewModel()

    @Test
    fun applicationCreatesTheContainerOnStartup() {
        val application = ApplicationProvider.getApplicationContext<FlowTaskApplication>()

        assertSame(application, application.container.applicationContext)
    }

    @Test
    fun appViewModelFactoryGivesTheViewModelTheApplicationContainer() {
        val application = ApplicationProvider.getApplicationContext<FlowTaskApplication>()
        val extras = MutableCreationExtras().apply {
            set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, application)
        }

        val viewModel = appViewModelFactory { ProbeViewModel(it) }
            .create(ProbeViewModel::class.java, extras)

        assertSame(application.container, viewModel.container)
    }

    @Test
    fun containerProvidesASingleRoomDatabaseInstance() {
        val application = ApplicationProvider.getApplicationContext<FlowTaskApplication>()

        assertSame(application.container.database, application.container.database)
    }
}
