package com.example.easybooks

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import com.example.easybooks.data.LibraryRepository
import com.example.easybooks.data.SettingsRepository
import com.example.easybooks.ui.theme.Textures
import com.example.easybooks.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EasyBooksApp : Application() {
    /** Für Schreibvorgänge, die auch nach dem Schließen eines Bildschirms fertig werden sollen. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings by lazy { SettingsRepository(this) }
    val library by lazy { LibraryRepository(this, settings) }
    val updates by lazy { UpdateManager(this, appScope) }

    override fun onCreate() {
        super.onCreate()
        // Papier-, Leder- und Holzstrukturen im Hintergrund erzeugen, bevor sie gebraucht werden.
        appScope.launch { Textures.warmUp() }
        registerActivityLifecycleCallbacks(VisibleActivities())
    }

    /**
     * Ist gerade eine Seite von Easy Books zu sehen (Bibliothek, Reader oder Einstellungen)?
     * Automatische Updates werden erst installiert, wenn keine mehr zu sehen ist.
     */
    private inner class VisibleActivities : ActivityLifecycleCallbacks {
        private var started = 0

        override fun onActivityStarted(activity: Activity) {
            if (started++ == 0) updates.setForeground(true)
        }

        override fun onActivityStopped(activity: Activity) {
            started = (started - 1).coerceAtLeast(0)
            // Beim Drehen oder Wechsel des Designs startet die Activity gleich neu.
            if (started == 0 && !activity.isChangingConfigurations) updates.setForeground(false)
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }
}

val Context.easyBooksApp: EasyBooksApp get() = applicationContext as EasyBooksApp
