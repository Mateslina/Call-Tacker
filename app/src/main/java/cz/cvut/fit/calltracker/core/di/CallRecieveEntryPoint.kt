package cz.cvut.fit.calltracker.core.di

import cz.cvut.fit.calltracker.features.telecom.controller.CallController
import cz.cvut.fit.calltracker.features.telecom.notification.CallNotification
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CallReceiverEntryPoint {

    fun callController(): CallController

    fun callNotification(): CallNotification
}