package com.reechi.feature.room

import kotlinx.datetime.Clock

/** Wall-clock millis. Wrapped so tests can swap a fake [Clock]. */
internal fun epochMillis(): Long = Clock.System.now().toEpochMilliseconds()
