package app.reechi.di

import org.koin.dsl.module

/**
 * Master Koin module. Each bounded context contributes its own module;
 * we just aggregate them here so the entrypoints (Application / iOS) can
 * call `startKoin { modules(appModule) }` once.
 *
 * Real bindings land alongside their feature implementations in later phases.
 */
val appModule = module {
    // includes(authModule, roomModule, walletModule, ...)
}
