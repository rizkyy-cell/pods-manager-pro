package io.github.rizkyycell.podsmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun Group(title: String?, content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                title,
                color = palette.muted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
            )
        }
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.glass)
                .border(1.dp, palette.line, shape)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            content = content,
        )
    }
}

@Composable
private fun Labels(title: String, detail: String?, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Column(modifier) {
        Text(title, color = palette.text, fontSize = 16.sp)
        if (detail != null) Text(detail, color = palette.muted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
fun SwitchRow(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Labels(title, detail, Modifier.weight(1f).padding(end = 12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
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
fun ActionRow(title: String, detail: String?, action: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Labels(title, detail, Modifier.weight(1f).padding(end = 12.dp))
        Pill(action, enabled, onClick = onClick)
    }
}

@Composable
fun InfoRow(title: String, value: String) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = palette.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(value, color = palette.muted, fontSize = 14.sp)
    }
}

@Composable
fun Pill(label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(if (enabled) palette.solid else palette.glass)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (enabled) palette.onSolid else palette.muted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val palette = LocalPalette.current
    val labelSize = with(LocalDensity.current) {
        ((if (options.size > 4) 13.dp else 14.dp) * fontScale.coerceAtMost(1f)).toSp()
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(title, color = palette.text, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(palette.glass)
                .padding(4.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (value, label) ->
                val active = value == selected
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(CircleShape)
                        .background(if (active) palette.solid else Color.Transparent)
                        .selectable(active, role = Role.RadioButton, onClick = { onSelect(value) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (active) palette.onSolid else palette.muted,
                        fontSize = labelSize,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(title, color = palette.text, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
        FlowRow(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, label) ->
                val active = value == selected
                Box(
                    Modifier
                        .heightIn(min = 42.dp)
                        .clip(CircleShape)
                        .background(if (active) palette.solid else palette.glass)
                        .selectable(active, role = Role.RadioButton, onClick = { onSelect(value) })
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (active) palette.onSolid else palette.muted, fontSize = 14.sp)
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
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = palette.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(label(draft), color = palette.muted, fontSize = 14.sp)
        }
        Slider(
            value = draft.toFloat(),
            onValueChange = { draft = (it / step).roundToInt() * step },
            onValueChangeFinished = { onChange(draft) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            modifier = Modifier.semantics { contentDescription = title },
            colors = SliderDefaults.colors(
                thumbColor = palette.solid,
                activeTrackColor = palette.solid,
                inactiveTrackColor = palette.line,
            ),
        )
    }
}

@Composable
fun Swatches(title: String, colors: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(title, color = palette.text, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            colors.forEach { (value, name) ->
                val active = value == selected
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(if (active) 2.dp else 1.dp, if (active) palette.text else palette.line, CircleShape)
                        .selectable(active, role = Role.RadioButton, onClick = { onSelect(value) })
                        .semantics { contentDescription = name }
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(Color(value)),
                )
            }
        }
    }
}

@Composable
fun Note(value: String) {
    Text(
        value,
        color = LocalPalette.current.muted,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}
