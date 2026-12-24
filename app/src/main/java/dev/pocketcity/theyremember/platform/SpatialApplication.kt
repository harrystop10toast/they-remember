package dev.pocketcity.theyremember.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import dev.pocketcity.theyremember.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
