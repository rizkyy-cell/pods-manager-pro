package io.github.rizkyycell.podsmanager.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.tr
import kotlin.math.roundToInt

@Composable
fun PageTitle(value: String, @DrawableRes icon: Int, detail: String? = null) {
    val palette = LocalPalette.current
    Row(Modifier.appear(), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, 46)
        Column(Modifier.padding(start = 14.dp)) {
            Text(tr(value), color = palette.text, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)
            if (detail != null) Text(tr(detail), color = palette.muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
fun IconBadge(@DrawableRes icon: Int, size: Int = 38) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape((size * 0.34f).dp)
    Box(
        Modifier.size(size.dp).clip(shape).background(palette.glass).border(1.dp, palette.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size((size * 0.56f).dp), palette.text)
    }
}

@Composable
fun Group(title: String?, @DrawableRes icon: Int? = null, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().appear()) {
        if (title != null) {
            Row(
                Modifier.fillMaxWidth().sought(title).padding(start = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (icon != null) Icon(painterResource(icon), null, Modifier.size(18.dp), palette.text)
                Text(tr(title), color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                HorizontalDivider(Modifier.weight(1f), color = palette.divider)
            }
        }
        val shape = RoundedCornerShape(24.dp)
        DividedColumn(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.glass)
                .border(1.dp, palette.line, shape)
                .animateContentSize()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            content,
        )
    }
}

@Composable
private fun DividedColumn(modifier: Modifier, content: @Composable () -> Unit) {
    val tint = LocalPalette.current.divider
    var lines by remember { mutableStateOf(emptyList<Int>()) }
    Layout(
        content,
        modifier.drawBehind {
            lines.forEach { y ->
                drawLine(tint, Offset(0f, y.toFloat()), Offset(size.width, y.toFloat()), 1.dp.toPx())
            }
        },
    ) { items, constraints ->
        val placed = items.map { it.measure(constraints.copy(minHeight = 0)) }
        val edges = ArrayList<Int>()
        var total = 0
        placed.forEach { item ->
            if (item.height > 0 && total > 0) edges.add(total)
            total += item.height
        }
        if (edges != lines) lines = edges
        layout(constraints.maxWidth, total) {
            var y = 0
            placed.forEach { item ->
                item.place(0, y)
                y += item.height
            }
        }
    }
}

@Composable
private fun Rows(content: @Composable () -> Unit) = DividedColumn(Modifier.fillMaxWidth(), content)

@Composable
private fun Labels(title: String, detail: String?, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Column(modifier.sought(title)) {
        Text(tr(title), color = palette.text, fontSize = 16.sp)
        if (detail != null) Shift(tr(detail), palette.muted, 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun RowIcon(@DrawableRes icon: Int?) {
    if (icon == null) return
    Icon(painterResource(icon), null, Modifier.padding(end = 12.dp).size(22.dp), LocalPalette.current.text)
}

@Composable
fun SwitchRow(
    title: String,
    detail: String?,
    checked: Boolean,
    @DrawableRes icon: Int? = null,
    onChange: (Boolean) -> Unit,
) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Labels(title, detail, Modifier.weight(1f).padding(end = 12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = {
                AnimatedContent(
                    checked,
                    transitionSpec = {
                        (fadeIn(tween(160)) + scaleIn(tween(200), 0.3f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(160), 0.3f))
                    },
                    label = "tanda",
                ) { on ->
                    Icon(
                        painterResource(if (on) R.drawable.ic_check else R.drawable.ic_minus),
                        null,
                        Modifier.size(15.dp),
                        if (on) palette.solid else palette.background,
                    )
                }
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onSolid,
                checkedTrackColor = palette.solid,
                uncheckedThumbColor = palette.muted,
                uncheckedTrackColor = palette.glass,
                uncheckedBorderColor = palette.muted,
            ),
        )
    }
}

@Composable
fun ActionRow(
    title: String,
    detail: String?,
    action: String,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Labels(title, detail, Modifier.weight(1f).padding(end = 12.dp))
        Pill(action, enabled, onClick = onClick)
    }
}

@Composable
fun LinkRow(title: String, detail: String?, @DrawableRes icon: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Labels(title, detail, Modifier.weight(1f).padding(end = 8.dp))
        Icon(painterResource(R.drawable.ic_arrow), null, Modifier.size(20.dp).mirrored(), LocalPalette.current.muted)
    }
}

private const val MAX_SEGMENT = 38

private fun textWidth(value: String): Int = value.sumOf { if (it.code >= 0x2E80) 2.toInt() else 1.toInt() }

fun seconds(value: Int): String = tr("{0} dtk", value)

fun minutes(value: Int): String = tr("{0} mnt", value)

@Composable
fun Physical(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)

fun Modifier.mirrored(): Modifier = composed {
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) graphicsLayer { scaleX = -1f } else this
}

fun Modifier.pressable(onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.55f), label = "tekan")
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick)
}

@Composable
fun FeatureCard(title: String, detail: String, @DrawableRes icon: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .pressable(onClick)
            .clip(shape)
            .background(palette.glass)
            .border(1.dp, palette.line, shape)
            .padding(16.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(26.dp), palette.text)
        Text(
            tr(title),
            color = palette.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(tr(detail), color = palette.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun InputDialog(title: String, label: String, initial: String, action: String, onClose: () -> Unit, onDone: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = onClose,
        title = { Text(tr(title)) },
        text = {
            OutlinedTextField(value, { value = it.take(400) }, label = { Text(tr(label)) }, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(onClick = { onDone(value) }, enabled = value.isNotBlank()) { Text(tr(action)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Batal")) } },
    )
}

@Composable
fun ColorDialog(initial: Int, onClose: () -> Unit, onDone: (Int) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var fill by remember { mutableFloatStateOf(start[1]) }
    var light by remember { mutableFloatStateOf(start[2]) }
    val value = android.graphics.Color.HSVToColor(floatArrayOf(hue, fill, light))
    val rainbow = remember { (0..6).map { Color.hsv(it * 60f % 360f, 0.75f, 0.9f) } }
    AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = onClose,
        title = { Text(tr("Pilih warna")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(18.dp)).background(Color(value)))
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Brush.horizontalGradient(rainbow)))
                PlainSlider("Warna", hue, 0f..360f) { hue = it }
                Text(tr("Kepekatan"), fontSize = 13.sp)
                PlainSlider("Kepekatan", fill, 0f..1f) { fill = it }
                Text(tr("Kecerahan"), fontSize = 13.sp)
                PlainSlider("Kecerahan", light, 0f..1f) { light = it }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(value) }) { Text(tr("Pakai")) } },
        dismissButton = { TextButton(onClick = onClose) { Text(tr("Batal")) } },
    )
}

@Composable
fun ExpandRow(title: String, detail: String?, open: Boolean, @DrawableRes icon: Int, onClick: () -> Unit) {
    val turn by animateFloatAsState(if (open) 90f else 0f, spring(dampingRatio = 0.8f, stiffness = 400f), label = "buka")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Labels(title, detail, Modifier.weight(1f).padding(end = 8.dp))
        Box(Modifier.graphicsLayer { rotationZ = turn }) {
            Icon(painterResource(R.drawable.ic_arrow), null, Modifier.size(20.dp), LocalPalette.current.muted)
        }
    }
}

@Composable
fun Advanced(content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Seek.deep) { if (Seek.deep) open = true }
    Group(null) {
        ExpandRow("Lanjutan", "Pengaturan yang jarang dipakai", open, R.drawable.ic_settings) { open = !open }
        Reveal(open) { Rows(content) }
    }
}

@Composable
fun PlainSlider(name: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val palette = LocalPalette.current
    Slider(
        value,
        onChange,
        Modifier.semantics { contentDescription = tr(name) },
        valueRange = range,
        colors = SliderDefaults.colors(palette.solid, palette.solid, inactiveTrackColor = palette.divider),
    )
}

@Composable
fun InfoRow(title: String, value: String) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(title), color = palette.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Shift(tr(value), palette.muted, 14.sp)
    }
}

@Composable
fun Pill(label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val touch = if (enabled) Modifier.pressable(onClick) else Modifier
    Box(
        modifier
            .heightIn(min = 44.dp)
            .then(touch)
            .clip(CircleShape)
            .background(if (enabled) palette.solid else palette.glass)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            tr(label),
            color = if (enabled) palette.onSolid else palette.muted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val palette = LocalPalette.current
    if (options.maxOf { textWidth(tr(it.second)) } * options.size > MAX_SEGMENT) {
        Chips(title, options, selected, onSelect)
        return
    }
    val labelSize = with(LocalDensity.current) {
        ((if (options.size > 4) 13.dp else 14.dp) * fontScale.coerceAtMost(1f)).toSp()
    }
    Column(Modifier.fillMaxWidth().sought(title).padding(vertical = 10.dp)) {
        Text(tr(title), color = palette.text, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
        BoxWithConstraints(
            Modifier.fillMaxWidth().clip(CircleShape).background(palette.glass).padding(4.dp),
        ) {
            val part = maxWidth / options.size
            val place = options.indexOfFirst { it.first == selected }
            if (place >= 0) {
                val x by animateDpAsState(part * place, spring(dampingRatio = 0.75f, stiffness = 500f), label = "pilihan")
                Box(Modifier.offset(x = x).width(part).height(42.dp).clip(CircleShape).background(palette.solid))
            }
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                options.forEachIndexed { index, (value, label) ->
                    val active = index == place
                    val tint by animateColorAsState(if (active) palette.onSolid else palette.muted, label = "teks")
                    Box(
                        Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .selectable(active, role = Role.RadioButton, onClick = { onSelect(value) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(tr(label), color = tint, fontSize = labelSize, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().sought(title).padding(vertical = 10.dp)) {
        Text(tr(title), color = palette.text, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, label) ->
                val active = value == selected
                val fill by animateColorAsState(if (active) palette.solid else palette.glass, tween(220), label = "isi")
                val tint by animateColorAsState(if (active) palette.onSolid else palette.muted, tween(220), label = "teks")
                Box(
                    Modifier
                        .heightIn(min = 42.dp)
                        .clip(CircleShape)
                        .background(fill)
                        .selectable(active, role = Role.RadioButton, onClick = { onSelect(value) })
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(tr(label), color = tint, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun SliderRow(
    title: String,
    value: Int,
    range: IntRange,
    step: Int,
    label: (Int) -> String,
    onChange: (Int) -> Unit,
) {
    val palette = LocalPalette.current
    var draft by remember(value) { mutableIntStateOf(value) }
    Column(Modifier.fillMaxWidth().sought(title).padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr(title), color = palette.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Shift(tr(label(draft)), palette.muted, 14.sp)
        }
        Slider(
            value = draft.toFloat(),
            onValueChange = { draft = (it / step).roundToInt() * step },
            onValueChangeFinished = { onChange(draft) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            modifier = Modifier.semantics { contentDescription = tr(title) },
            colors = SliderDefaults.colors(
                thumbColor = palette.solid,
                activeTrackColor = palette.solid,
                inactiveTrackColor = palette.divider,
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Swatches(title: String, colors: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val palette = LocalPalette.current
    var picking by remember { mutableStateOf(false) }
    val custom = colors.none { it.first == selected }
    Column(Modifier.fillMaxWidth().sought(title).padding(vertical = 10.dp)) {
        Text(tr(title), color = palette.text, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            colors.forEach { (value, name) ->
                Swatch(name, value == selected, Brush.linearGradient(listOf(Color(value), Color(value)))) { onSelect(value) }
            }
            val wheel = if (custom) listOf(Color(selected), Color(selected)) else (0..6).map { Color.hsv(it * 60f % 360f, 0.55f, 0.85f) }
            Swatch("Warna lain", custom, if (custom) Brush.linearGradient(wheel) else Brush.sweepGradient(wheel)) { picking = true }
        }
    }
    if (picking) {
        ColorDialog(selected, { picking = false }) {
            picking = false
            onSelect(it)
        }
    }
}

@Composable
private fun Swatch(name: String, active: Boolean, fill: Brush, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .border(if (active) 2.dp else 1.dp, if (active) palette.text else palette.divider, CircleShape)
            .selectable(active, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = tr(name) }
            .padding(5.dp)
            .clip(CircleShape)
            .background(fill),
    )
}

@Composable
fun Note(value: String) {
    Shift(tr(value), LocalPalette.current.muted, 13.sp, Modifier.padding(vertical = 8.dp), 18.sp)
}
