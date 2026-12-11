package com.cuytv.app

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException

internal val Canvas = Color(0xFF1A1A10)
internal val Panel = Color(0xFF25251F)
private val Brown = Color(0xFF8B4513)
private val CuyOrange = Color(0xFFD2691E)
internal val Amber = Color(0xFFFFB678)
internal val Paper = Color(0xFFE8E4DC)
internal val Muted = Color(0xFFC5B8A7)
internal val Outline = Color(0xFF514636)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Amber,
                secondaryContainer = Color(0xFF49351F),
                onSecondaryContainer = Amber,
                background = Canvas,
                onBackground = Paper,
                surface = Panel,
                onSurface = Paper,
                outline = Outline
            )) {
                CuyApp()
            }
        }
    }
}

private enum class Section(val title: String) {
    HOME("Inicio"), LIVE("En vivo"), SEARCH("Buscar"), LIBRARY("Mi lista"), PLUGINS("Plugins"),
    SETTINGS("Ajustes"), PLUGIN_CONTENT("Biblioteca"), DEMOS("Cortos de demostración")
}

private enum class HomeFilter(val title: String) {
    ALL("Para ti"), CINEMA("Cine"), AUDIO("Audio")
}

private val mainSections = listOf(Section.HOME, Section.LIVE, Section.SEARCH, Section.LIBRARY, Section.PLUGINS)

@Composable
private fun CuyApp(model: CuyViewModel = viewModel(), store: ExtensionStoreModel = viewModel()) {
    val state by model.catalog.collectAsState()
    val extensions by store.state.collectAsState()
    var section by rememberSaveable { mutableStateOf(Section.HOME) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var playing by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var homeFilter by rememberSaveable { mutableStateOf(HomeFilter.ALL) }
    var liveQuery by rememberSaveable { mutableStateOf("") }
    var liveFilter by rememberSaveable { mutableStateOf("Todos") }
    var directAddress by rememberSaveable { mutableStateOf<String?>(null) }
    var librarySource by rememberSaveable { mutableStateOf<ExtensionKind?>(null) }
    var libraryReturn by rememberSaveable { mutableStateOf(Section.PLUGINS) }
    var searchResults by remember(query, section) { mutableStateOf<List<Film>?>(null) }
    var searchFailed by remember(query, section) { mutableStateOf(false) }
    LaunchedEffect(query, section, state.loading, state.error) {
        if (section == Section.SEARCH && !state.loading && !state.error) {
            try {
                searchResults = model.search(query)
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (_: Exception) {
                searchFailed = true
            }
        }
    }
    val imported = extensions.films
    val live = imported.filter(Film::live)
    val allFilms = state.films + imported
    val source = librarySource?.let { extensions.installed[it] }
    val film = allFilms.firstOrNull { it.id == selected }
    val direct = remember(directAddress) { directAddress?.let(::directFilm) }
    val isTv = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK ==
        Configuration.UI_MODE_TYPE_TELEVISION
    val gutter = if (isTv) 56.dp else 20.dp
    val firstAction = remember { FocusRequester() }

    BackHandler(enabled = direct != null || selected != null || section != Section.HOME) {
        when {
            direct != null -> directAddress = null
            playing -> playing = false
            selected != null -> selected = null
            section == Section.PLUGIN_CONTENT -> section = libraryReturn
            section == Section.DEMOS -> section = Section.SETTINGS
            else -> section = Section.HOME
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Canvas) {
        when {
            direct != null -> PlayerScreen(direct, 0L, onBack = { directAddress = null }, savePosition = {})
            film != null && playing -> {
                PlayerScreen(
                    film,
                    if (film.live) 0L else state.library[film.id]?.position ?: 0L,
                    onBack = { playing = false },
                    savePosition = { if (!film.live) model.savePosition(film.id, it) }
                )
            }
            film != null -> {
                val saved = state.library[film.id] ?: FilmState()
                LazyColumn(contentPadding = PaddingValues(gutter), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    item { CuyButton("‹  Volver", { selected = null }, Modifier.focusRequester(firstAction)) }
                    item { Feature(film, saved.position, isTv) { playing = true } }
                    item {
                        CuyButton(if (saved.favorite) "Quitar de Mi lista" else "Añadir a Mi lista",
                            { model.toggleFavorite(film.id) }, primary = false)
                    }
                    if (film.demo) {
                        item { Text("Película abierta de Blender Studio · Creative Commons Atribución", color = Muted) }
                    }
                }
                LaunchedEffect(film.id, isTv) { if (isTv) firstAction.requestFocus() }
            }
            else -> Column {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(painterResource(R.drawable.cuy_logo), null, Modifier.size(38.dp))
                    Text("Cuy TV", fontWeight = FontWeight.ExtraBold, fontSize = 25.sp,
                        letterSpacing = (-0.7).sp, color = Paper)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { section = Section.SETTINGS }) { Text("Ajustes") }
                }
                if (isTv) Row(
                    Modifier.fillMaxWidth().padding(horizontal = gutter).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    mainSections.forEach { destination ->
                        val modifier = Modifier.weight(1f).then(
                            if (destination == Section.HOME) Modifier.focusRequester(firstAction) else Modifier
                        )
                        CatalogTab(destination.title, section == destination ||
                            (destination == libraryReturn && section == Section.PLUGIN_CONTENT), modifier) {
                            section = destination
                        }
                    }
                }
                LaunchedEffect(isTv) { if (isTv) firstAction.requestFocus() }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    state = remember(section) { LazyListState() },
                    contentPadding = PaddingValues(start = gutter, end = gutter, top = 18.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (section == Section.SEARCH) {
                        item {
                            OutlinedTextField(query, { query = it }, label = { Text("Título o género") },
                                singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    when {
                        section == Section.LIVE -> {
                            item {
                                OutlinedTextField(liveQuery, { liveQuery = it },
                                    label = { Text("Buscar canal, emisora o grupo") },
                                    singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Todos", "TV", "Radio").forEach { type ->
                                        FilterChip(selected = liveFilter == type, onClick = { liveFilter = type },
                                            label = { Text(type) })
                                    }
                                }
                            }
                            val channels = live.filter { channel ->
                                (liveFilter == "Todos" || channel.radio == (liveFilter == "Radio")) &&
                                    (channel.title.contains(liveQuery.trim(), ignoreCase = true) ||
                                        channel.genre.contains(liveQuery.trim(), ignoreCase = true))
                            }
                            if (channels.isEmpty()) item {
                                if (live.isEmpty()) {
                                    EmptyLibrary("TV y radio", "Activa Radio pública de Colombia o añade tus canales con Mi servidor.",
                                        "Explorar plugins") { section = Section.PLUGINS }
                                } else Text("Sin resultados.", color = Muted)
                            }
                            channels.groupBy(Film::genre).forEach { (group, stations) ->
                                item { Heading(group) }
                                items(stations, key = { it.id }) { station ->
                                    FilmCard(station, state.library[station.id]) { selected = station.id }
                                }
                            }
                        }
                        section == Section.PLUGINS -> extensionStore(extensions, store, onPlayLink = {
                            directAddress = it
                        }, onOpenCatalog = {
                            librarySource = it
                            libraryReturn = Section.PLUGINS
                            section = Section.PLUGIN_CONTENT
                        })
                        section == Section.PLUGIN_CONTENT -> {
                            item { CuyButton("‹  ${libraryReturn.title}", { section = libraryReturn }, primary = false) }
                            item { Heading(source?.extension?.name ?: "Biblioteca") }
                            if (source?.items.isNullOrEmpty()) item { Text("Esta biblioteca está vacía.", color = Muted) }
                            items(source?.items.orEmpty(), key = { it.id }) { movie ->
                                FilmCard(movie, state.library[movie.id]) { selected = movie.id }
                            }
                        }
                        section == Section.SETTINGS -> {
                            item { Heading("Ajustes") }
                            item { Text("Perfil invitado", fontWeight = FontWeight.Bold) }
                            item { Text("Tu lista y tu progreso se guardan en este dispositivo.", color = Muted) }
                            item { Text("Cuy TV ${BuildConfig.VERSION_NAME}", color = Muted) }
                            item { CuyButton("Cortos de demostración", { section = Section.DEMOS }, primary = false) }
                            item { Credits() }
                        }
                        section == Section.DEMOS -> {
                            item { CuyButton("‹  Ajustes", { section = Section.SETTINGS }, primary = false) }
                            item { Heading(Section.DEMOS.title) }
                            items(state.films, key = { it.id }) { movie ->
                                FilmCard(movie, state.library[movie.id]) { selected = movie.id }
                            }
                        }
                        state.loading && section == Section.SEARCH -> item { CircularProgressIndicator() }
                        state.error && section == Section.SEARCH -> item {
                            Text("No se pudo abrir el catálogo.")
                            CuyButton("Reintentar", { model.refresh() })
                        }
                        section == Section.SEARCH && searchFailed ->
                            item { Text("No se pudo completar la búsqueda.", color = Muted) }
                        section == Section.SEARCH && searchResults == null ->
                            item { CircularProgressIndicator() }
                        section == Section.HOME -> {
                            homeCatalog(homeFilter, { homeFilter = it }, extensions, state.library,
                                onFind = { section = Section.SEARCH }, onPlugins = { section = Section.PLUGINS },
                                onLive = { section = Section.LIVE },
                                onOpen = {
                                    librarySource = it
                                    libraryReturn = Section.HOME
                                    section = Section.PLUGIN_CONTENT
                                },
                                onSelect = { movie, resume -> selected = movie.id; playing = resume })
                        }
                        else -> {
                            val films = when (section) {
                                Section.SEARCH -> searchResults.orEmpty() + imported.filter {
                                    it.title.contains(query.trim(), ignoreCase = true) ||
                                        it.genre.contains(query.trim(), ignoreCase = true)
                                }
                                else -> allFilms.filter { state.library[it.id]?.favorite == true }
                            }
                            if (films.isEmpty()) {
                                item {
                                    if (section == Section.SEARCH) Text("Sin resultados", color = Muted)
                                    else EmptyLibrary("Tu lista está vacía", "Guarda películas o emisoras desde su ficha.",
                                        "Explorar catálogo") { section = Section.HOME }
                                }
                            }
                            items(films, key = { it.id }) { movie ->
                                FilmCard(movie, state.library[movie.id]) { selected = movie.id }
                            }
                        }
                    }
                }
                if (!isTv) CatalogNavigation(if (section == Section.PLUGIN_CONTENT) libraryReturn else section) {
                    section = it
                }
            }
        }
    }
}

private fun LazyListScope.homeCatalog(
    filter: HomeFilter,
    onFilter: (HomeFilter) -> Unit,
    store: ExtensionStoreState,
    library: Map<String, FilmState>,
    onFind: () -> Unit,
    onPlugins: () -> Unit,
    onLive: () -> Unit,
    onOpen: (ExtensionKind) -> Unit,
    onSelect: (Film, Boolean) -> Unit
) {
    item("home-search") {
        OutlinedButton(onClick = onFind, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(9.dp))
            Text("Buscar películas, audio y canales", modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeFilter.entries.forEach { tab ->
                FilterChip(filter == tab, { onFilter(tab) }, label = { Text(tab.title) })
            }
        }
    }
    val matching: (Film) -> Boolean = { film ->
        !film.live && (filter == HomeFilter.ALL || film.audio == (filter == HomeFilter.AUDIO))
    }
    val sources = store.installed.values.mapNotNull { plugin ->
        plugin.items.filter(matching).takeIf { it.isNotEmpty() }?.let { plugin.extension to it }
    }
    val recent = sources.flatMap { (_, films) -> films }.filter { (library[it.id]?.position ?: 0L) > 0L }
    if (recent.isNotEmpty()) {
        item("home-resume-title") { Heading("Seguir viendo y escuchando") }
        items(recent, key = { "resume-${it.id}" }) { film ->
            FilmCard(film, library[film.id]) { onSelect(film, true) }
        }
    }
    if (sources.isEmpty()) item("home-empty") {
        EmptyLibrary("Tu catálogo empieza aquí", "Activa Archivo de video, Archivo de audio o Biblia en audio desde la tienda.",
            "Explorar plugins", onPlugins)
    }
    sources.forEach { (extension, films) ->
        item("home-source-${extension.kind.id}") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Heading(extension.name) }
                TextButton(onClick = { onOpen(extension.kind) }) { Text("Ver todo") }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(films.take(10), key = { it.id }) { film ->
                    GalleryCard(film, Modifier.width(176.dp)) { onSelect(film, false) }
                }
            }
        }
    }
    item("home-navigation") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onLive, modifier = Modifier.weight(1f)) { Text("TV y radio") }
            OutlinedButton(onClick = onPlugins, modifier = Modifier.weight(1f)) { Text("Tienda de plugins") }
        }
    }
}

@Composable
private fun EmptyLibrary(title: String, message: String, action: String, onAction: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Heading(title)
            Text(message, color = Muted)
            CuyButton(action, onAction)
        }
    }
}

@Composable
private fun CatalogNavigation(section: Section, onSection: (Section) -> Unit) {
    NavigationBar(containerColor = Panel, windowInsets = WindowInsets(0, 0, 0, 0)) {
        mainSections.forEach { destination ->
            val icon = when (destination) {
                Section.HOME -> Icons.Filled.Home
                Section.LIVE -> Icons.Filled.PlayArrow
                Section.SEARCH -> Icons.Filled.Search
                Section.LIBRARY -> Icons.Filled.Favorite
                else -> Icons.AutoMirrored.Filled.List
            }
            NavigationBarItem(
                selected = section == destination,
                onClick = { onSection(destination) },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(destination.title, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = Color(0xFF473421), selectedIconColor = Amber,
                    selectedTextColor = Paper, unselectedIconColor = Muted, unselectedTextColor = Muted
                )
            )
        }
    }
}

@Composable
private fun CatalogTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier.heightIn(min = 48.dp).clip(shape)
            .background(if (selected) Panel else Color.Transparent)
            .border(1.dp, if (focused) Amber else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            .selectable(selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(label, color = if (selected) Paper else Muted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.width(16.dp).height(2.dp).clip(RoundedCornerShape(1.dp))
            .background(if (selected) CuyOrange else Color.Transparent))
    }
}

@Composable
private fun Credits() {
    val uriHandler = LocalUriHandler.current
    var showAddress by rememberSaveable { mutableStateOf(false) }
    val license = "https://creativecommons.org/licenses/by/3.0/"
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("Créditos de los fragmentos")
        Text("Sintel © Blender Foundation / durian.blender.org")
        Text("Big Buck Bunny © 2008 Blender Foundation / www.bigbuckbunny.org")
        Text("Tears of Steel (CC) Blender Foundation / mango.blender.org")
        Text("Fragmentos recortados y redimensionados. Las portadas son fotogramas de esos fragmentos.", color = Muted)
        CuyButton("Licencia CC BY 3.0", {
            try {
                uriHandler.openUri(license)
            } catch (_: IllegalArgumentException) {
                showAddress = true
            }
        }, primary = false)
        if (showAddress) Text(license, color = Muted)
    }
}

@Composable
private fun Feature(film: Film, position: Long, isTv: Boolean, onPlay: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = if (isTv) 304.dp else 320.dp)
        .clip(shape).border(1.dp, Outline, shape).background(Panel)) {
        if (film.artwork != R.drawable.cuy_logo) {
            Image(painterResource(film.artwork), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter)
        } else {
            Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(Panel, Color(0xFF593A21))))) {
                Text(film.symbol, color = Amber.copy(alpha = 0.2f), fontSize = 100.sp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(22.dp))
            }
        }
        val scrim = if (maxWidth > 640.dp) {
            Brush.horizontalGradient(0f to Canvas, 0.31f to Color(0xF21A1A10), 0.72f to Color.Transparent)
        } else {
            Brush.verticalGradient(0.18f to Color.Transparent, 0.44f to Color(0x661A1A10),
                0.74f to Color(0xF21A1A10), 1f to Canvas)
        }
        Box(Modifier.matchParentSize().background(scrim))
        val copyWidth = if (maxWidth > 640.dp) 400.dp else 500.dp
        Column(
            Modifier.align(Alignment.BottomStart).widthIn(max = copyWidth)
                .padding(if (isTv) 30.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(film.label, color = Amber, style = MaterialTheme.typography.labelLarge)
            Text(film.title, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                fontSize = if (isTv) 50.sp else 37.sp, lineHeight = if (isTv) 55.sp else 42.sp,
                letterSpacing = (-1).sp, color = Paper)
            Text(film.overview, color = Paper, style = MaterialTheme.typography.bodyMedium)
            CuyButton(if (!film.live && position > 0L) "▶  Reanudar" else "▶  Reproducir", onPlay)
        }
    }
}

@Composable
private fun GalleryCard(film: Film, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier.clip(shape).background(Panel)
            .border(if (focused) 2.dp else 1.dp, if (focused) Amber else Outline, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        FilmArtwork(film, Modifier.fillMaxWidth().aspectRatio(1.6f))
        Column(Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(film.title, color = Paper, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(film.genre, color = Muted, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FilmCard(film: Film, saved: FilmState?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Panel)
            .border(if (focused) 2.dp else 1.dp, if (focused) CuyOrange else Outline, shape)
            .onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilmArtwork(film, Modifier.size(width = 108.dp, height = 65.dp).clip(RoundedCornerShape(7.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(film.title, color = Paper, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(film.label, color = Muted, style = MaterialTheme.typography.bodySmall)
            if (saved?.favorite == true) {
                Text("En Mi lista", color = Amber, style = MaterialTheme.typography.labelSmall)
            }
        }
        Text("›", color = Amber, fontSize = 24.sp, modifier = Modifier.padding(end = 6.dp))
    }
}

@Composable
private fun FilmArtwork(film: Film, modifier: Modifier) {
    if (film.artwork != R.drawable.cuy_logo) {
        Image(painterResource(film.artwork), null, modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF56311D), Panel))),
            contentAlignment = Alignment.Center) {
            Text(film.symbol, color = Amber, fontSize = 28.sp)
        }
    }
}

private val Film.symbol: String get() = if (audio || radio) "♫" else "▶"

@Composable
private fun Heading(text: String) {
    Text(text, fontSize = 23.sp, lineHeight = 28.sp, color = Paper, fontWeight = FontWeight.Bold)
}

private val Film.label: String get() = when {
    live -> "$genre  ·  En vivo"
    year > 0 -> "$genre  ·  $year"
    else -> genre
}

@Composable
internal fun CuyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(9.dp)
    var focused by remember { mutableStateOf(false) }
    Button(
        onClick,
        modifier.onFocusChanged { focused = it.isFocused },
        enabled = enabled,
        shape = shape,
        border = if (focused) androidx.compose.foundation.BorderStroke(2.dp, Amber) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) Brown else Panel,
            contentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 9.dp)
    ) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
