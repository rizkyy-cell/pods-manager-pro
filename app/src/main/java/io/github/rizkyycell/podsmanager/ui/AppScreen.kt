package io.github.rizkyycell.podsmanager.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.FoldTrack
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab(val label: String, @DrawableRes val icon: Int) {
    HOME("Beranda", R.drawable.ic_home),
    POPUP("Popup", R.drawable.ic_popup),
    SOUND("Suara", R.drawable.ic_sound),
    FIND("Cari", R.drawable.ic_target),
    SETTINGS("Setelan", R.drawable.ic_settings),
}

enum class Page(val title: String, @DrawableRes val icon: Int) {
    THEMES("Tema popup", R.drawable.ic_theme),
    WIDGETS("Widget", R.drawable.ic_widget),
    BUTTONS("Tombol TWS", R.drawable.ic_button),
    CONNECT("Saat tersambung", R.drawable.ic_automatic),
    EQUALIZER("Equalizer", R.drawable.ic_eq),
    SPATIAL("Suara 3D, 8D, 16D", R.drawable.ic_headset),
    AMBIENT("Suara latar", R.drawable.ic_moon),
    ANNOUNCE("Bacakan suara", R.drawable.ic_speak),
    LISTEN("Mikrofon HP ke TWS", R.drawable.ic_mic),
    HISTORY("Riwayat baterai", R.drawable.ic_history),
    DEVICES("Perangkat", R.drawable.ic_device),
    NEARBY("Earbud terdekat", R.drawable.ic_find),
    LID("Kalibrasi buka case", R.drawable.ic_case),
    NOTICE("Notifikasi", R.drawable.ic_bell),
    ALERTS("Peringatan", R.drawable.ic_battery),
    PERMISSIONS("Izin aplikasi", R.drawable.ic_shield),
    KEEP("Tetap berjalan", R.drawable.ic_shield),
    GUIDE("Bantuan", R.drawable.ic_help),
    LOG("Laporan masalah", R.drawable.ic_log),
    CHECK("Cek popup", R.drawable.ic_popup),
    BACKUP("Cadangkan pengaturan", R.drawable.ic_backup),
    TEST("Tes earbud", R.drawable.ic_buds),
    MAP("Lokasi terakhir", R.drawable.ic_map),
    SEARCH("Pencarian", R.drawable.ic_search),
}

class Navigator(val open: (Page) -> Unit, val show: (Tab) -> Unit, val jump: (Found) -> Unit)

val LocalNavigator = staticCompositionLocalOf { Navigator({}, {}, {}) }

@Composable
fun AppScreen() {
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    val memory = rememberSaveableStateHolder()
    val close = {
        page?.let { memory.removeState(it.name) }
        val back = searching && page != Page.SEARCH
        searching = back
        page = if (back) Page.SEARCH else null
    }
    val pager = rememberPagerState { Tab.entries.size }
    val scope = rememberCoroutineScope()
    val navigator = remember {
        Navigator(
            open = {
                searching = false
                page = it
            },
            show = { tab ->
                searching = false
                page = null
                scope.launch { pager.animateScrollToPage(tab.ordinal) }
            },
            jump = { found ->
                Seek.start(found.title.takeIf { !found.whole }, found.deep)
                searching = found.page != null
                page = found.page
                if (found.page == null) memory.removeState(Page.SEARCH.name)
                found.tab?.let { scope.launch { pager.scrollToPage(it.ordinal) } }
            },
        )
    }
    val layer = rememberGraphicsLayer()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val again by Replay.tutorial.collectAsStateWithLifecycle()
    val learning = again || !settings.tutorial
    val guide = remember { Guide() }
    val entrances = remember { Tab.entries.map { Entrance(once = true) } }
    val scrolls = Tab.entries.map { rememberScrollState() }
    var folded by remember { mutableStateOf(false) }
    val step = with(LocalDensity.current) { 56.dp.toPx() }
    val watcher = remember(step) {
        object : NestedScrollConnection {
            private val track = FoldTrack(step)

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (Seek.target == null) track.move(consumed.y)?.let { folded = it }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { scrolls[pager.currentPage].value <= 0 }.collect { if (it) folded = false }
    }
    LaunchedEffect(Seek.target) {
        if (Seek.target == null) return@LaunchedEffect
        delay(4_000)
        Seek.stop()
    }
    CompositionLocalProvider(LocalNavigator provides navigator, LocalGuide provides guide) {
        Backdrop {
            AnimatedContent(
                page,
                transitionSpec = {
                    val returning = targetState == Page.SEARCH && initialState != null
                    if (targetState != null && !returning) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 6 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
                label = "halaman",
            ) { current ->
                memory.SaveableStateProvider(current?.name ?: "utama") {
                    if (current != null) {
                        SubPage(current, close)
                    } else {
                        Box(Modifier.fillMaxSize()) {
                            HorizontalPager(
                                pager,
                                Modifier.fillMaxSize().nestedScroll(watcher).drawWithContent {
                                    layer.record { this@drawWithContent.drawContent() }
                                    drawLayer(layer)
                                },
                            ) { index ->
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                        .verticalScroll(scrolls[index])
                                        .navigationBarsPadding()
                                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 112.dp),
                                    verticalArrangement = Arrangement.spacedBy(24.dp),
                                ) {
                                    CompositionLocalProvider(LocalEntrance provides entrances[index]) {
                                        when (Tab.entries[index]) {
                                            Tab.HOME -> HomeTab()
                                            Tab.POPUP -> PopupTab()
                                            Tab.SOUND -> SoundTab()
                                            Tab.FIND -> FindTab()
                                            Tab.SETTINGS -> SettingsTab()
                                        }
                                    }
                                }
                            }
                            NavigationDock(
                                layer,
                                pager,
                                folded && !learning,
                                settings.glass,
                                Modifier.align(Alignment.BottomCenter),
                                { folded = false },
                                { navigator.open(Page.SEARCH) },
                            ) { scope.launch { pager.animateScrollToPage(it) } }
                        }
                    }
                }
            }
            BackHandler(page == null && pager.currentPage != 0) { scope.launch { pager.animateScrollToPage(0) } }
            if (learning) {
                Tutorial(guide, navigator) {
                    Replay.tutorial.value = false
                    Prefs.update { it.copy(tutorial = true) }
                }
            } else {
                UpdateDialog()
            }
        }
    }
}

@Composable
fun Backdrop(content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .drawBehind { glows(palette, size) },
    ) { content() }
}

fun DrawScope.glows(palette: Palette, area: Size) {
    fun glow(center: Offset, radius: Float) = drawCircle(
        Brush.radialGradient(listOf(palette.glow.copy(alpha = 0.7f), Color.Transparent), center, radius),
        radius,
        center,
    )
    glow(Offset(area.width * 0.95f, area.height * 0.14f), area.width * 0.65f)
    glow(Offset(0f, area.height * 0.72f), area.width * 0.6f)
}

@Composable
private fun SubPage(page: Page, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    PageFrame(tr(page.title), page.icon) {
        when (page) {
            Page.THEMES -> ThemesPage()
            Page.WIDGETS -> WidgetsPage()
            Page.BUTTONS -> ButtonsPage()
            Page.CONNECT -> ConnectPage()
            Page.NEARBY -> NearbyPage()
            Page.LID -> LidPage()
            Page.EQUALIZER -> EqualizerPage()
            Page.SPATIAL -> SpatialPage()
            Page.AMBIENT -> AmbientPage()
            Page.ANNOUNCE -> AnnouncePage()
            Page.LISTEN -> ListenPage()
            Page.HISTORY -> HistoryPage()
            Page.DEVICES -> DevicesPage()
            Page.NOTICE -> NoticePage()
            Page.ALERTS -> AlertsPage()
            Page.PERMISSIONS -> PermissionsPage()
            Page.KEEP -> KeepPage()
            Page.GUIDE -> GuidePage()
            Page.LOG -> LogPage()
            Page.CHECK -> CheckPage()
            Page.BACKUP -> BackupPage()
            Page.TEST -> EarTestPage()
            Page.MAP -> MapPage()
            Page.SEARCH -> SearchPage()
        }
    }
}

@Composable
fun PageFrame(title: String, @DrawableRes icon: Int, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    val back = rememberBack()
    val scroll = rememberScrollState()
    val entrance = remember { Entrance() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .pressable(back)
                    .clip(CircleShape)
                    .background(palette.glass)
                    .border(1.dp, palette.line, CircleShape)
                    .semantics { contentDescription = tr("Kembali") },
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(R.drawable.ic_back), null, Modifier.size(22.dp).mirrored(), palette.text) }
            Icon(painterResource(icon), null, Modifier.size(24.dp), palette.text)
            Text(tr(title), color = palette.text, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) { CompositionLocalProvider(LocalEntrance provides entrance, LocalPageScroll provides scroll) { content() } }
    }
}
