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
import kotlinx.coroutines.launch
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

private val DefaultPalette = Color(0xFF101C1B) to Color(0xFF182A27)
private val PluginPalette = compositionLocalOf { DefaultPalette }
internal val Canvas: Color @Composable get() = PluginPalette.current.first
internal val Panel: Color @Composable get() = PluginPalette.current.second
private val Brown = Color(0xFF95613B)
private val CuyOrange = Color(0xFFE8A85E)
internal val Amber = Color(0xFFF7C575)
internal val Paper = Color(0xFFF4EDE0)
internal val Muted = Color(0xFFB7C9BE)
internal val Outline = Color(0xFF3C5650)
private val Selected = Color(0xFF294940)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val model: CuyViewModel = viewModel()
            var theme by remember { mutableStateOf(model.themeName()) }
            val installed by model.plugins.collectAsState()
            val palette = remember(installed, theme) {
                val colors = model.pluginAction("cuy-theme", "theme.getCurrent", mapOf("name" to theme))
                if (colors == null) DefaultPalette else runCatching {
                    Color(android.graphics.Color.parseColor(colors.getString("background"))) to
                        Color(android.graphics.Color.parseColor(colors.getString("surface")))
                }.getOrDefault(DefaultPalette)
            }
            CompositionLocalProvider(PluginPalette provides palette) {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Amber,
                secondaryContainer = Selected,
                onSecondaryContainer = Amber,
                background = Canvas,
                onBackground = Paper,
                surface = Panel,
                onSurface = Paper,
                outline = Outline
            )) {
                CuyApp(model, theme = theme, onTheme = { if (model.selectTheme(it)) theme = it })
            }
            }
        }
    }
}

private enum class Section(val title: String) {
    HOME("Inicio"), LIVE("En vivo"), SEARCH("Buscar"), LIBRARY("Mi lista"), PLUGINS("Plugins"),
    SETTINGS("Ajustes"), PLUGIN_CONTENT("Biblioteca")
}

private enum class HomeFilter(val title: String) {
    ALL("Para ti"), CINEMA("Cine"), AUDIO("Audio")
}

private val mainSections = listOf(Section.HOME, Section.LIVE, Section.SEARCH, Section.LIBRARY, Section.PLUGINS)

@Composable
private fun CuyApp(model: CuyViewModel = viewModel(), store: ExtensionStoreModel = viewModel(), theme: String, onTheme: (String) -> Unit) {
    val library by model.library.collectAsState()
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
    var libraryQuery by rememberSaveable(librarySource?.id) { mutableStateOf("") }
    var libraryReturn by rememberSaveable { mutableStateOf(Section.PLUGINS) }
    val official by model.plugins.collectAsState()
    var showSettingsTelegram by remember { mutableStateOf(false) }

    val settingsIdentity by model.identity.collectAsState()
    val scope = rememberCoroutineScope()
    val pluginFilms by model.catalog.collectAsState()
    val appContext = androidx.compose.ui.platform.LocalContext.current
    var searchTerm by remember(librarySource) { mutableStateOf("") }
    var remoteFilms by remember(librarySource) { mutableStateOf(emptyList<Film>()) }
    var remoteStatus by remember(librarySource) { mutableStateOf("") }
    LaunchedEffect(searchTerm, libraryQuery, librarySource) {
        remoteFilms = emptyList()
        remoteStatus = ""
        if (librarySource?.wireName != "verpelis" || searchTerm.isBlank() || searchTerm != libraryQuery.trim()) return@LaunchedEffect
        remoteStatus = "Buscando en VerPelis…"
        try {
            remoteFilms = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { searchVerPelis(appContext, searchTerm) }
            remoteStatus = if (remoteFilms.isEmpty()) "El sitio no devolvió películas." else ""
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { remoteStatus = "No se pudo consultar VerPelis." }
    }
    val imported = extensions.films + pluginFilms + remoteFilms.filter { extra -> extensions.films.none { it.id == extra.id } }
    val live = imported.filter(Film::live)
    val source = librarySource?.let { extensions.installed[it] }
    val film = imported.firstOrNull { it.id == selected }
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
            else -> section = Section.HOME
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Canvas) {
        when {
            direct != null -> PlayerScreen(direct, 0L, onBack = { directAddress = null }, savePosition = {})
            film != null && playing -> {
                if (film.id.startsWith("cuytv-plugin-verpelis:")) VerPelisPlayer(
                    film, extensions.installed.containsKey(ExtensionKind.RESOLVER), extensions.busy,
                    install = { store.install(ExtensionKind.RESOLVER) }, onBack = { playing = false }
                ) else PlayerScreen(
                    film,
                    if (film.live) 0L else library[film.id]?.position ?: 0L,
                    onBack = { playing = false },
                    savePosition = { if (!film.live) model.savePosition(film.id, it) }
                )
            }
            film != null -> {
                val saved = library[film.id] ?: FilmState()
                LazyColumn(contentPadding = PaddingValues(gutter), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    item { CuyButton("‹  Volver", { selected = null }, Modifier.focusRequester(firstAction)) }
                    item { Feature(film, saved.position, isTv) { playing = true } }
                    if (official.any { it.id == "cuy-social" }) item { SocialCard(model, film) }
                    item {
                        CuyButton(if (saved.favorite) "Quitar de Mi lista" else "Añadir a Mi lista",
                            { model.toggleFavorite(film.id) }, primary = false)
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
                    Image(painterResource(R.drawable.cuy_logo), null, Modifier.size(52.dp))
                    Text("Cuy TV", fontWeight = FontWeight.ExtraBold, fontSize = 29.sp,
                        letterSpacing = (-1).sp, color = Paper)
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
                            item { WorldChannels(extensions, store) }
                            val channels = live.filter { channel ->
                                (liveFilter == "Todos" || channel.radio == (liveFilter == "Radio")) &&
                                    (channel.title.contains(liveQuery.trim(), ignoreCase = true) ||
                                        channel.genre.contains(liveQuery.trim(), ignoreCase = true))
                            }
                            if (channels.isEmpty()) item {
                                if (live.isEmpty()) {
                                    EmptyLibrary("TV y radio", "Elige un país para añadir sus canales y emisoras.",
                                        "Explorar plugins") { section = Section.PLUGINS }
                                } else Text("Sin resultados.", color = Muted)
                            }
                            channels.groupBy(Film::genre).forEach { (group, stations) ->
                                item { Heading(group) }
                                items(stations, key = { it.id }) { station ->
                                    FilmCard(station, library[station.id]) { selected = station.id }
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

                            item { OutlinedTextField(libraryQuery, { libraryQuery = it }, singleLine = true,
                                label = { Text("Buscar en esta biblioteca") }, modifier = Modifier.fillMaxWidth()) }
                            if (source?.extension?.kind?.wireName == "verpelis" && libraryQuery.isNotBlank()) item {
                                TextButton(onClick = { searchTerm = libraryQuery.trim() }) { Text("Buscar también en VerPelis") }
                                if (remoteStatus.isNotBlank()) Text(remoteStatus, color = Muted)
                            }
                            val matches = source?.items.orEmpty().filter { normalized(it.title).contains(normalized(libraryQuery)) }
                            items((matches + remoteFilms).distinctBy { it.id }, key = { it.id }) { movie ->
                                FilmCard(movie, library[movie.id]) { selected = movie.id }
                            }
                        }
                        section == Section.SETTINGS -> {
                            item { Heading("Ajustes") }
                            item { DnsSettings() }
                            if (official.any { it.id == "cuy-theme" }) item {
                                Column {
                                    Text("Cuy Tema · $theme")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Andino", "Noche").forEach { name ->
                                            FilterChip(theme == name, { onTheme(name) }, label = { Text(name) })
                                        }
                                    }
                                }
                            }
                            item {
                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(if (settingsIdentity.isAuthenticated) "Cuenta vinculada" else "Perfil",
                                        fontWeight = FontWeight.Bold)
                                    Text(when {
                                        settingsIdentity.type == "telegram" ->
                                            "Telegram: ${settingsIdentity.telegramUsername ?: settingsIdentity.telegramId ?: "..."}"
                                        settingsIdentity.type == "email" -> settingsIdentity.userId ?: "..."
                                        settingsIdentity.userId != null -> "Invitado en este dispositivo"
                                        else -> "Sin perfil local"
                                    }, color = Muted, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            item { Text("Tu lista y tu progreso se guardan en este dispositivo.", color = Muted) }
                            item { Text("Cuy TV ${BuildConfig.VERSION_NAME}", color = Muted) }
                            if (settingsIdentity.userId == null) {
                                item { CuyButton("Entrar como invitado",
                                    { scope.launch { model.registerAnonymous() } }, primary = false) }
                            }
                            if (settingsIdentity.type == "anonymous" && !settingsIdentity.isAuthenticated) {
                                item { CuyButton("Vincular Telegram", { showSettingsTelegram = true }, primary = false) }
                            }
                            if (settingsIdentity.userId != null) {
                                item { CuyButton("Cerrar sesión", { scope.launch { model.logout() } }, primary = false) }
                            }
                            item { DonationSection() }
                            if (showSettingsTelegram && !settingsIdentity.isAuthenticated) {
                                item { TelegramPanel(model) { showSettingsTelegram = false } }
                            }
                        }
                        section == Section.HOME -> {
                            homeCatalog(homeFilter, { homeFilter = it }, extensions, library,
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
                                Section.SEARCH -> {
                                    val search = normalized(query)
                                    imported.filter { film -> normalized("${film.title} ${film.genre}").contains(search) }
                                }
                                else -> imported.filter { library[it.id]?.favorite == true }
                            }
                            if (films.isEmpty()) {
                                item {
                                    if (section == Section.SEARCH) Text("Sin resultados", color = Muted)
                                    else EmptyLibrary("Tu lista está vacía", "Guarda películas o emisoras desde su ficha.",
                                        "Explorar catálogo") { section = Section.HOME }
                                }
                            }
                            items(films, key = { it.id }) { movie ->
                                FilmCard(movie, library[movie.id]) { selected = movie.id }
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
                    indicatorColor = Selected, selectedIconColor = Amber,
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
private fun DonationSection() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading("Apoyar Cuy TV")
        Text("Las donaciones aún no están disponibles.", color = Muted, style = MaterialTheme.typography.bodyMedium)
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
            Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(Panel, Selected)))) {
                Text(film.symbol, color = Amber.copy(alpha = 0.2f), fontSize = 100.sp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(22.dp))
            }
        }
        if (film.poster.isNotBlank()) FilmPoster(film, Modifier.matchParentSize())
        val scrim = if (maxWidth > 640.dp) {
            Brush.horizontalGradient(0f to Canvas, 0.31f to Canvas.copy(alpha = 0.95f), 0.72f to Color.Transparent)
        } else {
            Brush.verticalGradient(0.18f to Color.Transparent, 0.44f to Canvas.copy(alpha = 0.4f),
                0.74f to Canvas.copy(alpha = 0.95f), 1f to Canvas)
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
        Box(modifier.background(Brush.linearGradient(listOf(Selected, Panel))),
            contentAlignment = Alignment.Center) {
            val cc = film.id.substringBefore(':').removePrefix("cuytv-plugin-mundo-").substringBefore('-')
            if (cc.matches(Regex("[a-z]{2}"))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(cc.uppercase(), color = Paper, fontWeight = FontWeight.Bold, fontSize = 23.sp)
                    Text(if (film.radio) "RADIO" else "TV", color = Amber, fontSize = 10.sp)
                }
            } else Text(film.symbol, color = Amber, fontSize = 28.sp)
            if (film.poster.isNotBlank()) FilmPoster(film, Modifier.matchParentSize())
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

@Composable
private fun TelegramPanel(model: CuyViewModel, close: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var bot by remember { mutableStateOf<String?>(null) }
    var checked by remember { mutableStateOf(false) }
    var proof by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        bot = runCatching { model.telegramBot() }.getOrNull()
        checked = true
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Vinculación con Telegram", fontWeight = FontWeight.Bold)
        if (bot != null) CuyButton("Abrir bot de Cuy TV", {
            val challenge = model.telegramChallenge()
            val native = android.net.Uri.Builder().scheme("tg").authority("resolve")
                .appendQueryParameter("domain", bot).appendQueryParameter("start", challenge).build()
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, native)
            try {
                context.startActivity(intent)
            } catch (_: android.content.ActivityNotFoundException) {
                val web = android.net.Uri.parse("https://t.me/$bot?start=$challenge")
                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, web))
            }
        }) else if (checked) Text("El bot aún no está disponible. Si ya lo administras, envíale el comando de vinculación.")
        CuyButton("Copiar comando /linkaccount", {
            clipboard.setText(androidx.compose.ui.text.AnnotatedString("/linkaccount " + model.telegramChallenge()))
        }, primary = false)
        OutlinedTextField(proof, { proof = it.take(4096); error = false }, label = { Text("Comprobante del bot") })
        if (error) Text("Comprobante inválido o caducado. Solicita uno nuevo desde este teléfono.")
        CuyButton("Verificar cuenta", { if (model.confirmTelegram(proof)) close() else error = true }, enabled = proof.isNotBlank())
    }
}

@Composable
private fun SocialCard(model: CuyViewModel, film: Film) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var draft by rememberSaveable(film.id) { mutableStateOf(model.socialText(film.id)) }
    var stored by remember(film.id) { mutableStateOf(model.socialText(film.id)) }
    var liked by remember(film.id) { mutableStateOf(model.liked(film.id)) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Cuy Social", fontWeight = FontWeight.Bold)
        OutlinedTextField(draft, { if (it.length <= 500) draft = it }, label = { Text("Comentario en este dispositivo") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CuyButton("Guardar", { if (model.saveComment(film.id, draft)) stored = draft.trim() },
                enabled = draft.isNotBlank() && draft.trim() != stored)
            CuyButton(if (liked) "Te gusta" else "Me gusta", { liked = model.toggleLike(film.id) }, primary = false)
        }
        CuyButton("Compartir", {
            val share = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_TEXT, listOf(film.title, draft.trim()).filter(String::isNotEmpty).joinToString("\n"))
            context.startActivity(android.content.Intent.createChooser(share, "Compartir desde Cuy TV"))
        }, primary = false)
    }
}
