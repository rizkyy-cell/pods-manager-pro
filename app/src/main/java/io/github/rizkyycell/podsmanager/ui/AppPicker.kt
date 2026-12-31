package io.github.rizkyycell.podsmanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Apps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppPicker(title: String, selected: Set<String>, onPick: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val apps by produceState<List<Pair<String, String>>>(emptyList()) {
        value = withContext(Dispatchers.IO) { Apps.launchable(context) }
    }
    AlertDialog(
        modifier = Modifier.popIn(),
        onDismissRequest = onClose,
        title = { Text(tr(title)) },
        confirmButton = { TextButton(onClick = onClose) { Text(tr("Selesai")) } },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(apps, key = { it.first }) { (name, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(name) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = palette.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Checkbox(checked = name in selected, onCheckedChange = null)
                    }
                }
            }
        },
    )
}
