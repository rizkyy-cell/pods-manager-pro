package io.github.rizkyycell.podsmanager.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.Report
import io.github.rizkyycell.podsmanager.core.ReportKind
import io.github.rizkyycell.podsmanager.core.SenderName
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.ReportSender
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReportForm() {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var kind by rememberSaveable { mutableStateOf<ReportKind?>(null) }
    var details by rememberSaveable { mutableStateOf("") }
    var sender by rememberSaveable { mutableStateOf(SenderName.NONE) }
    var name by rememberSaveable { mutableStateOf("") }
    var contact by rememberSaveable { mutableStateOf("") }
    var device by rememberSaveable { mutableStateOf(true) }
    var images by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var sending by remember { mutableStateOf(false) }
    var sent by rememberSaveable { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    fun add(found: List<Uri>) {
        images = (images + found.map { it.toString() }).distinct().take(Report.MAX_IMAGES)
    }
    val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(Report.MAX_IMAGES)) { add(it) }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { add(listOfNotNull(it)) }
    val pick = {
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (images.size == Report.MAX_IMAGES - 1) single.launch(request) else many.launch(request)
    }

    fun submit(byMail: Boolean) {
        val chosen = kind ?: return
        val report = Report(chosen, details, sender, name, contact, if (device) ReportSender.device() else null)
        focus.clearFocus()
        sending = true
        problem = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val packed = images.map { ReportSender.shrink(context, Uri.parse(it)) ?: throw IOException(tr("Satu gambar tidak bisa dibuka. Hapus lalu pilih lagi.")) }
                    if (byMail) ReportSender.mail(context, report, packed) else ReportSender.send(report, packed).let { null }
                }
            }
            sending = false
            result.onSuccess { intent ->
                if (intent != null) {
                    runCatching { context.startActivity(if (ReportSender.direct) intent else Intent.createChooser(intent, tr("Kirim laporan masalah"))) }
                        .onFailure { Toast.makeText(context, tr("Aplikasi email tidak ditemukan"), Toast.LENGTH_LONG).show() }
                } else {
                    sent = true
                    kind = null
                    details = ""
                    images = emptyList()
                }
            }.onFailure { error ->
                problem = if (error is java.net.UnknownHostException) tr("Tidak ada koneksi internet") else error.message ?: tr("Gagal mengirim")
            }
        }
    }

    Reveal(sent) {
        Group("Laporan terkirim", R.drawable.ic_check) {
            Note("Terima kasih. Laporanmu sudah dikirim ke pengembang.")
            ActionRow("Ada yang lain?", null, "Tulis lagi") { sent = false }
        }
    }
    Reveal(!sent) {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Group("Kirim laporan", R.drawable.ic_log) {
                Chips("Jenis laporan *", ReportKind.entries.map { it to it.label }, kind) { kind = it }
                Column(Modifier.padding(vertical = 10.dp)) {
                    OutlinedTextField(
                        details,
                        { details = it.take(Report.MAX_DETAILS) },
                        label = { Text(tr("Detail *")) },
                        placeholder = { Text(tr("Jelaskan masalah atau saranmu")) },
                        minLines = 5,
                        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "${details.length}/${Report.MAX_DETAILS}",
                        color = palette.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.End).padding(top = 4.dp),
                    )
                }
            }
            Group("Gambar", R.drawable.ic_image) {
                InfoRow("Unggah screenshot", "${images.size}/${Report.MAX_IMAGES}")
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(Report.MAX_IMAGES) { index ->
                        val uri = images.getOrNull(index)
                        Box(Modifier.weight(1f).aspectRatio(1f)) {
                            if (uri != null) {
                                Shot(uri) { images = images - uri }
                            } else if (index == images.size) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .pressable(pick)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.glass)
                                        .border(1.dp, palette.line, RoundedCornerShape(16.dp))
                                        .semantics { contentDescription = tr("Tambah gambar") },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(painterResource(R.drawable.ic_add), null, Modifier.size(24.dp), palette.text) }
                            }
                        }
                    }
                }
                Note("Gambar dikecilkan otomatis sebelum dikirim. Aslinya tidak berubah.")
            }
            Group("Pengirim", R.drawable.ic_edit) {
                Choice("Nama pengirim", SenderName.entries.map { it to it.label }, sender) { sender = it }
                Reveal(sender == SenderName.TYPED) {
                    OutlinedTextField(
                        name,
                        { name = it.take(40) },
                        label = { Text(tr("Nama")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                }
                OutlinedTextField(
                    contact,
                    { contact = it.take(80) },
                    label = { Text(tr("WhatsApp atau email (opsional)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
                SwitchRow("Sertakan info HP", "Versi aplikasi, merek HP, dan versi Android", device) { device = it }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val ready = Report.ready(kind, details, sender, name) && !sending
                if (sending) {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(22.dp), palette.text, 2.dp)
                        Text(tr("Mengirim"), color = palette.text, fontSize = 15.sp)
                    }
                } else {
                    Pill("Kirim", ready, Modifier.fillMaxWidth()) { submit(!ReportSender.direct) }
                }
                problem?.let {
                    Text(tr("Belum terkirim: {0}", it), color = palette.low, fontSize = 13.sp, lineHeight = 18.sp)
                    Pill("Kirim lewat aplikasi email", ready, Modifier.fillMaxWidth()) { submit(true) }
                }
                Note(if (ReportSender.direct) "Dikirim ke email pengembang lewat layanan FormSubmit." else "Dikirim lewat aplikasi pilihanmu.")
            }
        }
    }
}

@Composable
private fun Shot(uri: String, onRemove: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val picture by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) { MediaFiles.photo(context, Uri.parse(uri), 320)?.asImageBitmap() }
    }
    Box(Modifier.fillMaxSize().popIn()) {
        picture?.let {
            Image(it, null, Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(30.dp)
                .pressable(onRemove)
                .padding(3.dp)
                .clip(CircleShape)
                .background(palette.background.copy(alpha = 0.8f))
                .semantics { contentDescription = tr("Hapus gambar") },
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_close), null, Modifier.size(14.dp), palette.text) }
    }
}
