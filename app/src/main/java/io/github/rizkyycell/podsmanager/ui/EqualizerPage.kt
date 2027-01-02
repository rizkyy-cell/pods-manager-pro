package io.github.rizkyycell.podsmanager.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.EqCurve
import io.github.rizkyycell.podsmanager.core.EqEffect
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Reverb
import io.github.rizkyycell.podsmanager.service.EffectState
import io.github.rizkyycell.podsmanager.service.SoundEffects
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class Shelf(val label: String) { MUSIC("Musik"), HEADSET("Headset"), MINE("Milikku") }

private fun saved(text: String): List<EqEffect> = text.split("\n").mapNotNull { EqCurve.decode(it) }

private fun store(effects: List<EqEffect>) = Prefs.update { it.copy(myEffects = effects.joinToString("\n") { item -> EqCurve.encode(item) }) }

@Composable
fun EqualizerPage() {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val effect by SoundEffects.state.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }
    val mine = remember(settings.myEffects) { saved(settings.myEffects) }
    Group(null) {
        val detail = when {
            !settings.equalizer -> "Aktif hanya saat TWS tersambung"
            effect == EffectState.ACTIVE -> "Aktif, 10 band"
            effect == EffectState.SIMPLE -> "Aktif, HP ini hanya mendukung band bawaan"
            effect == EffectState.UNSUPPORTED -> "Ditolak HP ini atau dipakai aplikasi lain"
            else -> "Menunggu TWS tersambung"
        }
        SwitchRow("Equalizer", detail, settings.equalizer, R.drawable.ic_eq) { value ->
            Prefs.update { it.copy(equalizer = value) }
        }
    }
    PlayerCard()
    Group(settings.eqName, R.drawable.ic_sound) {
        Physical { Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            EqCurve.frequencies.forEachIndexed { index, frequency ->
                Band(frequency, settings.eqBands[index], Modifier.weight(1f)) { value ->
                    Prefs.update {
                        it.copy(eqBands = it.eqBands.toMutableList().apply { set(index, value) }, eqName = "Kustom")
                    }
                }
            }
        } }
        ActionRow("Simpan efek ini", "Masuk ke rak Milikku", "Simpan", icon = R.drawable.ic_check) { naming = true }
    }
    Group("Penguat", R.drawable.ic_spark) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Knob("Bass", settings.bassBoost) { value -> Prefs.update { it.copy(bassBoost = value) } }
            Knob("Treble", settings.treble) { value -> Prefs.update { it.copy(treble = value) } }
            Knob("Surround", settings.surround) { value -> Prefs.update { it.copy(surround = value) } }
            Knob("Keras", settings.loudness) { value -> Prefs.update { it.copy(loudness = value) } }
        }
        Note("Geser kenop ke atas atau bawah.")
        Physical {
            SliderRow(
                "Keseimbangan kiri dan kanan",
                settings.balance,
                -100..100,
                5,
                { if (it == 0) "Seimbang" else if (it < 0) tr("Kiri +{0}%", -it) else tr("Kanan +{0}%", it) },
            ) { value -> Prefs.update { it.copy(balance = value, equalizer = it.equalizer || value != 0) } }
        }
        if (settings.balance != 0 && effect == EffectState.SIMPLE) Note("Keseimbangan tidak didukung HP ini.")
    }
    Group("Reverb", R.drawable.ic_moon) {
        val rooms by SoundEffects.reverbs.collectAsStateWithLifecycle()
        Choice("Suasana ruangan", Reverb.entries.map { it to it.label }, settings.reverb) { value ->
            Prefs.update { it.copy(reverb = value, equalizer = it.equalizer || value != Reverb.OFF) }
        }
        Reveal(settings.reverb != Reverb.OFF) {
            Note(if (rooms > 0) "Aktif di pemutar yang sedang dibuka." else "Menunggu pemutar musik. Tutup lalu buka lagi pemutarnya.")
        }
    }
    Library(settings.eqName, mine)
    Note("Sebagian pemutar musik tidak meneruskan suaranya ke equalizer Android, jadi efeknya bisa tidak terasa di sana.")
    if (naming) {
        InputDialog("Simpan efek", "Nama", tr("Efekku") + " ${mine.size + 1}", "Simpan", { naming = false }) { name ->
            val item = EqEffect(EqCurve.clean(name).ifEmpty { "Efekku" }, settings.eqBands)
            store(mine.filter { it.name != item.name } + item)
            Prefs.update { it.copy(eqName = item.name) }
            naming = false
        }
    }
}

@Composable
private fun Library(active: String, mine: List<EqEffect>) {
    val context = LocalContext.current
    var shelf by remember { mutableStateOf(Shelf.MUSIC) }
    var importing by remember { mutableStateOf(false) }
    val effects = when (shelf) {
        Shelf.MUSIC -> EqCurve.music
        Shelf.HEADSET -> EqCurve.headsets
        Shelf.MINE -> mine
    }
    Group("Pustaka efek", R.drawable.ic_music) {
        Choice("Rak", Shelf.entries.map { it to it.label }, shelf) { shelf = it }
        effects.forEach { effect ->
            EffectRow(
                effect,
                effect.name == active,
                onShare = if (shelf != Shelf.MINE) null else {
                    {
                        val clip = ClipData.newPlainText("Efek", EqCurve.encode(effect))
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                        Toast.makeText(context, tr("Kode efek tersalin"), Toast.LENGTH_SHORT).show()
                    }
                },
                onDelete = if (shelf != Shelf.MINE) null else ({ store(mine - effect) }),
            ) { Prefs.update { it.copy(eqBands = effect.gains, eqName = effect.name, equalizer = true) } }
        }
        if (shelf == Shelf.MINE) {
            if (mine.isEmpty()) Note("Belum ada. Atur slider di atas lalu simpan.")
            ActionRow("Impor efek", "Tempel kode dari teman", "Impor", icon = R.drawable.ic_update) { importing = true }
        }
    }
    if (importing) {
        InputDialog("Impor efek", "Kode efek", "", "Impor", { importing = false }) { text ->
            val item = EqCurve.decode(text)
            if (item == null) {
                Toast.makeText(context, tr("Kode tidak dikenali"), Toast.LENGTH_SHORT).show()
            } else {
                store(mine.filter { it.name != item.name } + item)
                importing = false
            }
        }
    }
}

@Composable
private fun EffectRow(
    effect: EqEffect,
    active: Boolean,
    onShare: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().pressable(onClick).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            Modifier.size(46.dp, 34.dp).clip(RoundedCornerShape(10.dp)).background(palette.glass).padding(6.dp),
        ) {
            val path = Path()
            effect.gains.forEachIndexed { index, gain ->
                val x = size.width * index / effect.gains.lastIndex
                val y = size.height * (0.5f - gain / (EqCurve.MAX_GAIN * 2f))
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, palette.text, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
        }
        Text(
            effect.name,
            color = palette.text,
            fontSize = 15.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        if (onShare != null) RoundButton(R.drawable.ic_share, "Bagikan efek", onShare)
        if (onDelete != null) RoundButton(R.drawable.ic_trash, "Hapus efek", onDelete)
        if (active) Icon(painterResource(R.drawable.ic_check), "Dipakai", Modifier.size(22.dp), palette.accent)
    }
}

@Composable
private fun Band(frequency: Int, gain: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    val palette = LocalPalette.current
    val limit = EqCurve.MAX_GAIN
    var drag by remember { mutableStateOf<Float?>(null) }
    val change by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(gain)
    LaunchedEffect(gain) { drag = null }
    val shown by animateFloatAsState(drag ?: gain.toFloat(), if (drag != null) snap() else spring(), label = "band")
    val value = drag ?: shown
    val name = if (frequency >= 1_000) "${frequency / 1_000}k" else "$frequency"
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${value.roundToInt()}", color = palette.muted, fontSize = 10.sp)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(170.dp)
                .semantics {
                    contentDescription = "$name hertz"
                    progressBarRangeInfo = ProgressBarRangeInfo(gain.toFloat(), -limit.toFloat()..limit.toFloat())
                    setProgress {
                        change(it.roundToInt().coerceIn(-limit, limit))
                        true
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val thumb = size.height * (0.5f - current / (limit * 2f))
                        if (abs(down.position.y - thumb) > 30.dp.toPx()) return@awaitEachGesture
                        val first = awaitVerticalTouchSlopOrCancellation(down.id) { event, _ -> event.consume() }
                            ?: return@awaitEachGesture
                        var level = current.toFloat()
                        var last = down.position.y
                        fun move(y: Float) {
                            level = (level - (y - last) / size.height * limit * 2).coerceIn(-limit.toFloat(), limit.toFloat())
                            last = y
                            drag = level
                        }
                        move(first.position.y)
                        val finished = verticalDrag(first.id) {
                            it.consume()
                            move(it.position.y)
                        }
                        val result = level.roundToInt()
                        if (!finished || result == current) {
                            drag = null
                        } else {
                            drag = result.toFloat()
                            change(result)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { change((limit - it.y / size.height * limit * 2).roundToInt().coerceIn(-limit, limit)) }
                },
        ) {
            val wide = 5.dp.toPx()
            val middle = size.width / 2
            val round = CornerRadius(wide / 2)
            val y = size.height * (0.5f - value / (limit * 2))
            drawRoundRect(palette.divider, Offset(middle - wide / 2, 0f), Size(wide, size.height), round)
            val top = minOf(y, size.height / 2)
            val tall = abs(y - size.height / 2)
            drawRoundRect(palette.accent, Offset(middle - wide / 2, top), Size(wide, tall), round)
            val radius = 8.dp.toPx()
            drawCircle(palette.solid, radius, Offset(middle, y.coerceIn(radius, size.height - radius)))
        }
        Text(name, color = palette.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Knob(name: String, value: Int, onChange: (Int) -> Unit) {
    val palette = LocalPalette.current
    var drag by remember { mutableStateOf<Float?>(null) }
    var start by remember { mutableFloatStateOf(0f) }
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(value) { drag = null }
    val shown = drag ?: value.toFloat()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(68.dp)
                .semantics {
                    contentDescription = name
                    progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..100f)
                    setProgress {
                        change(it.roundToInt().coerceIn(0, 100))
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            start = current.toFloat()
                            drag = start
                        },
                        onDragEnd = {
                            drag?.let {
                                val result = (it / 5).roundToInt() * 5
                                if (result == current) {
                                    drag = null
                                } else {
                                    drag = result.toFloat()
                                    change(result)
                                }
                            }
                        },
                        onDragCancel = { drag = null },
                    ) { event, amount ->
                        event.consume()
                        start -= amount / 1.dp.toPx() * 0.7f
                        drag = start.coerceIn(0f, 100f)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.matchParentSize()) {
                val line = 5.dp.toPx()
                val box = Size(size.width - line, size.height - line)
                val from = Offset(line / 2, line / 2)
                val style = Stroke(line, cap = StrokeCap.Round)
                drawArc(palette.divider, 135f, 270f, false, from, box, style = style)
                if (shown > 0f) drawArc(palette.accent, 135f, 2.7f * shown, false, from, box, style = style)
            }
            Text(if (shown < 1f) tr("Mati") else "${shown.roundToInt()}", color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Text(tr(name), color = palette.muted, fontSize = 12.sp)
    }
}
