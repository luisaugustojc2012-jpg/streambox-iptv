package com.streambox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.streambox.app.MainViewModel
import com.streambox.app.data.Config
import com.streambox.app.data.Item
import com.streambox.app.data.Section

private fun openItem(vm: MainViewModel, item: Item) {
    if (item.section == Section.LIVE) vm.playItem(item) else vm.open(item)
}

private fun playOrOpen(vm: MainViewModel, item: Item) {
    if (item.isSeries) vm.open(item) else vm.playItem(item)
}

private fun buildRows(items: List<Item>, tab: Section): List<Pair<String, List<Item>>> {
    val rows = mutableListOf<Pair<String, List<Item>>>()
    if (tab == Section.HOME) {
        val news = items
            .filter { it.section != Section.LIVE && it.addedAt > 0 }
            .sortedByDescending { it.addedAt }
            .take(40)
        if (news.isNotEmpty()) rows += "Lançamentos e novidades" to news
        for (s in listOf(Section.MOVIES, Section.SERIES, Section.DOCS, Section.LIVE)) {
            val list = items.filter { it.section == s }
            if (list.isNotEmpty()) rows += s.label to list.take(40)
        }
        return rows
    }
    val sec = items.filter { it.section == tab }
    val news = sec.filter { it.addedAt > 0 }.sortedByDescending { it.addedAt }.take(40)
    if (news.isNotEmpty() && tab != Section.LIVE) rows += "Novidades" to news
    sec.groupBy { it.category }.forEach { (cat, list) -> rows += cat to list.take(60) }
    return rows
}

@Composable
fun HomeScreen(vm: MainViewModel) {
    val items = vm.items
    val tab = vm.tab
    val searching = vm.searchOpen && vm.query.isNotBlank()

    Box(Modifier.fillMaxSize().background(Bg)) {
        when {
            vm.loading && items.isEmpty() -> {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Accent)
            }
            items.isEmpty() -> {
                Column(
                    Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(vm.error ?: "Nada por aqui ainda.", color = Muted)
                    Button(onClick = { vm.reload() }) { Text("Tentar de novo") }
                    TextButton(onClick = { vm.openSettings() }) { Text("Abrir configurações") }
                }
            }
            searching -> {
                val q = vm.query.trim()
                val results = remember(items, q) {
                    items.filter { it.title.contains(q, ignoreCase = true) }.take(300)
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(165.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 190.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results) { item -> PosterCard(item) { openItem(vm, item) } }
                }
            }
            else -> {
                val rows = remember(items, tab) { buildRows(items, tab) }
                val featured = remember(items, tab) {
                    val pool = items.filter {
                        (tab == Section.HOME || it.section == tab) &&
                            (it.section != Section.LIVE || tab == Section.LIVE) &&
                            (it.backdrop != null || it.poster != null)
                    }
                    pool.maxByOrNull { it.addedAt }
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 40.dp)
                ) {
                    item { Hero(featured, onPlay = { playOrOpen(vm, it) }, onInfo = { vm.open(it) }) }
                    items(rows) { (title, list) ->
                        ContentRow(title, list) { openItem(vm, it) }
                    }
                }
            }
        }
        TopBar(vm, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun TopBar(vm: MainViewModel, modifier: Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xF00B0B0F), Color.Transparent)))
            .statusBarsPadding()
            .padding(top = 6.dp, bottom = 18.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "STREAMBOX",
                color = Accent,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { vm.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Atualizar", tint = Color.White)
            }
            IconButton(onClick = {
                vm.searchOpen = !vm.searchOpen
                if (!vm.searchOpen) vm.query = ""
            }) {
                Icon(Icons.Default.Search, contentDescription = "Buscar", tint = Color.White)
            }
            IconButton(onClick = { vm.openSettings() }) {
                Icon(Icons.Default.Settings, contentDescription = "Configurações", tint = Color.White)
            }
        }
        if (vm.searchOpen) {
            OutlinedTextField(
                value = vm.query,
                onValueChange = { vm.query = it },
                singleLine = true,
                placeholder = { Text("Buscar filmes, séries, canais…") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(Section.values().toList()) { s ->
                TabChip(s.label, selected = vm.tab == s) { vm.tab = s }
            }
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Text(
        label,
        color = if (selected) Color.Black else Color.White,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        fontSize = 14.sp,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Color.White else Color(0x66000000))
            .border(if (focused) 2.dp else 1.dp, if (focused) Accent else Color(0x44FFFFFF), shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    )
}

@Composable
fun DetailScreen(vm: MainViewModel) {
    val item = vm.selected ?: return
    var pickedSeason by remember(item.id) { mutableIntStateOf(-1) }
    val seasons = remember(vm.episodes) { vm.episodes.map { it.season }.distinct().sorted() }
    val season = if (pickedSeason in seasons) pickedSeason else (seasons.firstOrNull() ?: 1)
    val seasonEpisodes = remember(vm.episodes, season) { vm.episodes.filter { it.season == season } }

    LazyColumn(Modifier.fillMaxSize().background(Bg), contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(400.dp)) {
                AsyncImage(
                    model = item.backdrop ?: item.poster,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier.fillMaxSize()
                        .background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Bg))
                )
                IconButton(
                    onClick = { vm.back() },
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color.White)
                }
                Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Text(
                        item.title,
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOfNotNull(item.section.label, item.year, item.rating?.let { "★ $it" }, item.category)
                            .joinToString("  •  "),
                        color = Muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                    Button(
                        onClick = {
                            if (item.isSeries) {
                                seasonEpisodes.firstOrNull()?.let { vm.playEpisode(it) }
                            } else vm.playItem(item)
                        },
                        enabled = !item.isSeries || seasonEpisodes.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("Assistir", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Text(
                item.plot ?: "Sem sinopse disponível.",
                color = Color(0xFFDDDDE3),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        if (item.isSeries) {
            if (vm.episodesLoading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Accent)
                    }
                }
            } else if (vm.episodes.isEmpty()) {
                item {
                    Text(
                        "Não foi possível carregar os episódios.",
                        color = Muted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(seasons) { s -> TabChip("Temporada $s", selected = s == season) { pickedSeason = s } }
                    }
                }
                items(seasonEpisodes) { ep ->
                    var focused by remember { mutableStateOf(false) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (focused) Color(0xFF2A2A33) else CardColor)
                            .onFocusChanged { focused = it.isFocused }
                            .clickable { vm.playEpisode(ep) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(width = 120.dp, height = 68.dp).clip(RoundedCornerShape(6.dp)).background(Bg)) {
                            if (ep.image != null) {
                                AsyncImage(
                                    model = ep.image,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(
                                "${ep.number}. ${ep.title}",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (ep.plot != null) {
                                Text(
                                    ep.plot,
                                    color = Muted,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SetupScreen(vm: MainViewModel) {
    val c = vm.config
    var host by remember { mutableStateOf(c.xtreamHost) }
    var user by remember { mutableStateOf(c.xtreamUser) }
    var pass by remember { mutableStateOf(c.xtreamPass) }
    var m3u by remember { mutableStateOf(c.m3uUrl) }
    var free by remember { mutableStateOf(c.freeChannels) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("STREAMBOX", color = Accent, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
        Text(
            "Conecte o seu provedor ou a sua lista. Você pode usar só um dos dois, ou apenas os canais abertos gratuitos.",
            color = Muted
        )
        Text("Provedor (Xtream Codes)", color = Color.White, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = host, onValueChange = { host = it }, singleLine = true,
            label = { Text("Servidor (ex.: http://servidor.com:8080)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = user, onValueChange = { user = it }, singleLine = true,
            label = { Text("Usuário") }, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pass, onValueChange = { pass = it }, singleLine = true,
            label = { Text("Senha") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Text("Lista M3U (opcional)", color = Color.White, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = m3u, onValueChange = { m3u = it }, singleLine = true,
            label = { Text("Link da lista .m3u") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = free, onCheckedChange = { free = it })
            Text(
                "Incluir canais abertos gratuitos (Brasil)",
                color = Color.White,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
        Button(
            onClick = {
                vm.saveConfig(
                    Config(host.trim(), user.trim(), pass.trim(), m3u.trim(), free)
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Salvar e carregar", fontWeight = FontWeight.Bold) }
        if (vm.isConfigured) {
            TextButton(onClick = { vm.back() }, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
        }
        Spacer(Modifier.width(1.dp))
        Text(
            "O StreamBox é apenas um player. O conteúdo vem do provedor ou da lista que você configurar, e você é responsável por usar somente fontes que tenha direito de acessar.",
            color = Muted,
            fontSize = 12.sp
        )
    }
}
