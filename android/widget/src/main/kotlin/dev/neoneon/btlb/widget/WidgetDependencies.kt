package dev.neoneon.btlb.widget

import dev.neoneon.btlb.core.data.AccountRepository
import java.time.Clock

/**
 * What the widgets need from the app's container (manual dependency injection, ADR 0004). The
 * app's `AppContainer` implements it; tests pass their own with fakes.
 */
interface WidgetDependencies {

    /** The accounts with their loans, which widgets are built from */
    val accountRepository: AccountRepository

    /** The clock that says which day it is */
    val clock: Clock
}

/**
 * Implemented by the app's `Application`, which widgets find through their context: Android makes
 * widgets, so they can't be given their dependencies.
 */
interface WidgetDependenciesProvider {

    val widgetDependencies: WidgetDependencies
}
