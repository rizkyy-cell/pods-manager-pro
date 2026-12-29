package io.github.rizkyycell.podsmanager.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Build
import android.os.Handler
import io.github.rizkyycell.podsmanager.core.AapCodec
import io.github.rizkyycell.podsmanager.core.AapDecoder
import io.github.rizkyycell.podsmanager.core.NoiseMode
import io.github.rizkyycell.podsmanager.core.PodsReading
import io.github.rizkyycell.podsmanager.data.PodsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.io.IOException
import kotlin.concurrent.thread

enum class LinkPhase { OFF, CONNECTING, CONNECTED, FAILED }

data class LinkState(
    val phase: LinkPhase = LinkPhase.OFF,
    val noise: NoiseMode? = null,
    val message: String? = null,
)

@SuppressLint("MissingPermission")
class DirectLink(private val handler: Handler, private val onReading: (PodsReading) -> Unit) {
    private var socket: BluetoothSocket? = null
    @Volatile
    private var session = 0
    private var answered = false
    var hasBattery = false
        private set

    fun open(device: BluetoothDevice) {
        close()
        val id = session
        state.value = LinkState(LinkPhase.CONNECTING)
        current = this
        thread(name = "direct-link") { run(id, device) }
        handler.postDelayed({
            if (id == session && !answered) fail(id, "TWS tidak menjawab")
        }, ANSWER_TIMEOUT)
    }

    fun close() {
        session++
        answered = false
        hasBattery = false
        val old = socket
        socket = null
        if (old != null) thread { runCatching { old.close() } }
        if (current === this) current = null
        state.value = LinkState()
    }

    private fun run(id: Int, device: BluetoothDevice) {
        val decoder = AapDecoder()
        var opened: BluetoothSocket? = null
        try {
            Thread.sleep(SETTLE_TIME)
            if (id != session) return
            val link = create(device)
            opened = link
            handler.post { if (id == session) socket = link else runCatching { link.close() } }
            link.connect()
            val output = link.outputStream
            for (packet in listOf(AapCodec.handshake, AapCodec.features, AapCodec.notifications)) {
                output.write(packet)
                output.flush()
                Thread.sleep(PACKET_GAP)
            }
            val buffer = ByteArray(2_048)
            while (true) {
                val count = link.inputStream.read(buffer)
                if (count < 0) throw IOException("sambungan ditutup")
                val packets = AapCodec.split(buffer.copyOf(count))
                val readings = packets.mapNotNull { packet -> decoder.accept(packet) }
                val noise = decoder.noiseMode
                val dump = buffer.copyOf(minOf(count, LOGGED_BYTES)).joinToString("") { "%02X".format(it) }
                handler.post { if (id == session) deliver(dump, readings, noise) }
            }
        } catch (error: Throwable) {
            runCatching { opened?.close() }
            val reason = error.cause?.message ?: error.message ?: error.javaClass.simpleName
            handler.post { fail(id, reason) }
        }
    }

    private fun deliver(dump: String, readings: List<PodsReading>, noise: NoiseMode?) {
        if (!answered) {
            answered = true
            PodsRepository.log("sambungan langsung aktif")
        }
        PodsRepository.log("langsung $dump")
        state.update { LinkState(LinkPhase.CONNECTED, noise ?: it.noise) }
        readings.lastOrNull()?.let {
            hasBattery = true
            onReading(it)
        }
    }

    private fun fail(id: Int, reason: String) {
        if (id != session) return
        close()
        PodsRepository.log("sambungan langsung gagal: $reason")
        state.value = LinkState(LinkPhase.FAILED, message = "TWS atau HP ini belum mendukung")
    }

    private fun send(packet: ByteArray) {
        val link = socket ?: return
        thread(name = "direct-send") {
            runCatching {
                link.outputStream.write(packet)
                link.outputStream.flush()
            }.onFailure { error -> handler.post { PodsRepository.log("perintah gagal: ${error.message}") } }
        }
    }

    private fun create(device: BluetoothDevice): BluetoothSocket {
        var last: Throwable? = null
        for (name in listOf("createInsecureL2capSocket", "createL2capSocket")) {
            try {
                val made = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    HiddenApiBypass.invoke(BluetoothDevice::class.java, device, name, AapCodec.PSM)
                } else {
                    BluetoothDevice::class.java.getMethod(name, Int::class.javaPrimitiveType).invoke(device, AapCodec.PSM)
                }
                return made as BluetoothSocket
            } catch (error: Throwable) {
                last = error
            }
        }
        throw IOException("soket tidak tersedia", last)
    }

    companion object {
        private const val ANSWER_TIMEOUT = 12_000L
        private const val SETTLE_TIME = 1_500L
        private const val PACKET_GAP = 250L
        private const val LOGGED_BYTES = 32
        private var current: DirectLink? = null
        private val state = MutableStateFlow(LinkState())
        val status: StateFlow<LinkState> = state.asStateFlow()
        val retries = MutableStateFlow(0)

        fun setNoise(mode: NoiseMode) {
            current?.send(AapCodec.noise(mode))
        }

        fun retry() = retries.update { it + 1 }
    }
}
