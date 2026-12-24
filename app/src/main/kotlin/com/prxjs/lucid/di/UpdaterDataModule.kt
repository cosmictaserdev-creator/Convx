package com.prxjs.lucid.di

import com.prxjs.lucid.core.updater.ApkVerifier
import com.prxjs.lucid.core.updater.GitHubReleaseSource
import com.prxjs.lucid.core.updater.UpdateInstaller
import com.prxjs.lucid.core.updater.UpdateRepository
import com.prxjs.lucid.core.updater.UpdateStore
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val updaterDataModule = module {
    factoryOf(::ApkVerifier)
    singleOf(::GitHubReleaseSource)
    singleOf(::UpdateStore)
    singleOf(::UpdateInstaller)
    singleOf(::UpdateRepository)
}
