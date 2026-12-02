package dev.neoneon.btlb

import android.app.Application

/**
 * BTLB's application, which owns the [AppContainer] (ADR 0004).
 */
class BtlbApplication : Application() {

    /** The app's dependencies, made on first use, so starting the process stays quick */
    val container: AppContainer by lazy { AppContainer(this) }
}
