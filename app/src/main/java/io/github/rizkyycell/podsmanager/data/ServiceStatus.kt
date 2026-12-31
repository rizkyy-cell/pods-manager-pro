package io.github.rizkyycell.podsmanager.data

import android.os.SystemClock
import io.github.rizkyycell.podsmanager.core.LidSample
import io.github.rizkyycell.podsmanager.core.ScanPace
import kotlinx.coroutines.flow.MutableSharedFlow

object ServiceStatus {
    @Volatile
    var running = false

    @Volatile
    var pace = ScanPace.OFF

    @Volatile
    var scanError: String? = null

    @Volatile
    var beaconAt: Long? = null

    @Volatile
    var devices: List<String> = emptyList()

    @Volatile
    var lidOpen: Boolean? = null
    val lid = MutableSharedFlow<LidSample>(extraBufferCapacity = 64)

    fun beaconAge(): Long? = beaconAt?.let { (SystemClock.elapsedRealtime() - it) / 1_000 }
}
