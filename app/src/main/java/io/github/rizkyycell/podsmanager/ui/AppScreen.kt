package io.github.rizkyycell.podsmanager.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.Prefs
import kotlinx.coroutines.launch

enum class Tab(val label: String, @DrawableRes val icon: Int) {
    HOME("Beranda", R.drawable.ic_home),
    POPUP("Popup", R.drawable.ic_popup),
    SOUND("Suara", R.drawable.ic_sound),
    FIND("Cari", R.drawable.ic_find),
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
}

class Navigator(val open: (Page) -> Unit, val show: (Tab) -> Unit)

val LocalNavigator = staticCompositionLocalOf { Navigator({}, {}) }

@Composable
fun AppScreen() {
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    val memory = rememberSaveableStateHolder()
    val close = {
        page?.let { memory.removeState(it.name) }
        page = null
    }
    val pager = rememberPagerState { Tab.entries.size }
    val scope = rememberCoroutineScope()
    val navigator = remember {
        Navigator(
            open = { page = it },
            show = { tab ->
                page = null
                scope.launch { pager.animateScrollToPage(tab.ordinal) }
            },
        )
    }
    val layer = rememberGraphicsLayer()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val again by Replay.tutorial.collectAsStateWithLifecycle()
    val learning = again || !settings.tutorial
    val guide = remember { Guide() }
    val entrances = remember { Tab.entries.map { Entrance(once = true) } }
    CompositionLocalProvider(LocalNavigator provides navigator, LocalGuide provides guide) {
        Backdrop {
            AnimatedContent(
                page,
                transitionSpec = {
                    if (targetState != null) {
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
                                Modifier.fillMaxSize().drawWithContent {
                                    layer.record { this@drawWithContent.drawContent() }
                                    drawLayer(layer)
                                },
                            ) { index ->
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                        .verticalScroll(rememberScrollState())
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
                            NavigationBar(
                                layer,
                                pager.currentPage + pager.currentPageOffsetFraction,
                                pager.targetPage,
                                Modifier.align(Alignment.BottomCenter),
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
            .drawBehind {
                fun glow(center: Offset, radius: Float) = drawCircle(
                    Brush.radialGradient(listOf(palette.glow.copy(alpha = 0.7f), Color.Transparent), center, radius),
                    radius,
                    center,
                )
                glow(Offset(size.width * 0.95f, size.height * 0.14f), size.width * 0.65f)
                glow(Offset(0f, size.height * 0.72f), size.width * 0.6f)
            },
    ) { content() }
}

@Composable
private fun NavigationBar(layer: GraphicsLayer, place: Float, target: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    val palette = LocalPalette.current
    val labelSize = with(LocalDensity.current) { 11.dp.toSp() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val guide = LocalGuide.current
    val blur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Box(
        modifier
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .fillMaxWidth()
            .height(66.dp)
            .onGloballyPositioned {
                origin = it.positionInRoot()
                guide?.places?.set(Spot.MENU, it)
            }
            .clip(CircleShape)
            .border(1.dp, palette.line, CircleShape),
    ) {
        if (blur) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { renderEffect = BlurEffect(52f, 52f, TileMode.Clamp) }
                    .drawBehind {
                        drawRect(palette.background)
                        translate(-origin.x, -origin.y) { drawLayer(layer) }
                    },
            )
        }
        Box(Modifier.matchParentSize().background(palette.bar.copy(alpha = if (blur) 0.55f else 0.96f)))
        BoxWithConstraints(Modifier.matchParentSize().padding(6.dp)) {
            val part = maxWidth / Tab.entries.size
            Box(
                Modifier
                    .offset(x = part * place)
                    .width(part)
                    .height(54.dp)
                    .clip(CircleShape)
                    .background(palette.solid.copy(alpha = 0.13f))
                    .border(1.dp, palette.line, CircleShape),
            )
            Row(Modifier.fillMaxSize().selectableGroup()) {
                Tab.entries.forEachIndexed { index, item ->
                    val active = index == target
                    val tint by animateColorAsState(if (active) palette.text else palette.muted, label = "warna")
                    val scale by animateFloatAsState(if (active) 1.14f else 1f, spring(dampingRatio = 0.45f), label = "ikon")
                    Column(
                        Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(CircleShape)
                            .selectable(active, role = Role.Tab, onClick = { onSelect(index) }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painterResource(item.icon),
                            null,
                            Modifier.size(22.dp).graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            },
                            tint,
                        )
                        Text(tr(item.label), color = tint, fontSize = labelSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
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
