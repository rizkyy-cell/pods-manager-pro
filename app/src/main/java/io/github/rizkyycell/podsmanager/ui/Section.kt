package io.github.rizkyycell.podsmanager.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rizkyycell.podsmanager.core.tr

@Composable
fun Section(title: String, @DrawableRes icon: Int, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.appear(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(icon), null, Modifier.size(18.dp), palette.text)
            Text(tr(title), color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            HorizontalDivider(Modifier.weight(1f), color = palette.divider)
        }
        content()
    }
}
