package io.github.rizkyycell.podsmanager.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.system.BatteryWidget

@Composable
fun LanguageDialog(onClose: () -> Unit) {
    val activity = LocalActivity.current
    val palette = LocalPalette.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = onClose,
        title = { Text(tr("Bahasa")) },
        confirmButton = { TextButton(onClick = onClose) { Text(tr("Tutup")) } },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                items(listOf("" to tr("Ikuti bahasa HP")) + Languages.all) { (code, name) ->
                    val selected = settings.language == code
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected, role = Role.RadioButton) {
                                onClose()
                                if (activity != null) {
                                    Languages.apply(activity, code)
                                    Prefs.update { it.copy(language = code) }
                                    BatteryWidget.refresh(activity)
                                    activity.recreate()
                                }
                            }
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, color = palette.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        RadioButton(selected, onClick = null)
                    }
                }
            }
        },
    )
}
