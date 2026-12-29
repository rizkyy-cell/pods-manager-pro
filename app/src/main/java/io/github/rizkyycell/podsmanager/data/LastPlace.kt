package io.github.rizkyycell.podsmanager.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Place(val latitude: Double, val longitude: Double, val accuracy: Int, val time: Long, val name: String)

object LastPlace {
    private const val MAX_AGE = 10 * 60_000L
    private lateinit var store: SharedPreferences
    private val current = MutableStateFlow<Place?>(null)
    val state: StateFlow<Place?> = current.asStateFlow()

    fun init(context: Context) {
        store = context.getSharedPreferences("place", Context.MODE_PRIVATE)
        val time = store.getLong("time", 0L)
        val latitude = store.getString("latitude", null)?.toDoubleOrNull()
        val longitude = store.getString("longitude", null)?.toDoubleOrNull()
        if (time > 0L && latitude != null && longitude != null) {
            current.value = Place(latitude, longitude, store.getInt("accuracy", 0), time, store.getString("name", "TWS")!!)
        }
    }

    @SuppressLint("MissingPermission")
    fun capture(context: Context, name: String) {
        if (!Prefs.settings.value.savePlace || !Access.location(context)) return
        val manager = context.getSystemService(LocationManager::class.java) ?: return
        val time = System.currentTimeMillis()
        val providers = runCatching { manager.getProviders(true) }.getOrDefault(emptyList())
        val recent = providers
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .filter { time - it.time < MAX_AGE }
            .maxByOrNull { it.time }
        if (recent != null) save(recent, time, name)
        val wanted = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }.firstOrNull { it in providers }
        if (wanted == null) {
            PodsRepository.log("lokasi HP mati")
            return
        }
        val signal: CancellationSignal? = null
        runCatching {
            LocationManagerCompat.getCurrentLocation(manager, wanted, signal, context.mainExecutorCompat()) { found: Location? ->
                if (found != null) save(found, time, name) else PodsRepository.log("lokasi baru tidak didapat")
            }
        }.onFailure { PodsRepository.log("lokasi ditolak: ${it.message}") }
    }

    fun clear() {
        store.edit().clear().apply()
        current.value = null
    }

    private fun Context.mainExecutorCompat() = ContextCompat.getMainExecutor(this)

    private fun save(location: Location, time: Long, name: String) {
        if (!Prefs.settings.value.savePlace) return
        val place = Place(location.latitude, location.longitude, location.accuracy.toInt(), time, name)
        current.value = place
        store.edit()
            .putString("latitude", place.latitude.toString())
            .putString("longitude", place.longitude.toString())
            .putInt("accuracy", place.accuracy)
            .putLong("time", place.time)
            .putString("name", place.name)
            .apply()
    }
}
