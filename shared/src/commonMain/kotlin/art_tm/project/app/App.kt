package art_tm.project.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import coil3.compose.AsyncImage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import art_tm.project.app.data.remote.ArtworkDetailDto
import art_tm.project.app.data.remote.ArtworksRepository
import art_tm.project.app.data.remote.NearbyArtworkDto
import art_tm.project.app.data.remote.createArtTmSupabaseClient
import art_tm.project.app.shared.config.SupabaseConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlin.math.roundToInt

private sealed interface NearbyArtworksState {
    data object Loading : NearbyArtworksState
    data class Error(val message: String) : NearbyArtworksState
    data class Success(val artworks: List<NearbyArtworkDto>) : NearbyArtworksState
}

private sealed interface ArtworkDetailsState {
    data object Loading : ArtworkDetailsState
    data class Error(val message: String) : ArtworkDetailsState
    data class Success(val artwork: ArtworkDetailDto) : ArtworkDetailsState
}

private enum class AppTab {
    Home,
    Map,
    Favorites
}

@Composable
fun App() {
    var state by remember { mutableStateOf<NearbyArtworksState>(NearbyArtworksState.Loading) }
    var selectedArtwork by remember { mutableStateOf<NearbyArtworkDto?>(null) }
    var detailsState by remember { mutableStateOf<ArtworkDetailsState>(ArtworkDetailsState.Loading) }
    var galleryImagePaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedTab by remember { mutableStateOf(AppTab.Home) }
    var favoriteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val retryRequests = remember { Channel<Unit>(Channel.CONFLATED) }
    val repository = remember {
        ArtworksRepository(
            createArtTmSupabaseClient(
                SupabaseConfig.URL,
                SupabaseConfig.ANON_KEY
            )
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            state = NearbyArtworksState.Loading
            try {
                val artworks = repository.getNearbyArtworks(
                    45.7566409,
                    21.2292205,
                    5000.0
                )
                state = NearbyArtworksState.Success(artworks)
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = NearbyArtworksState.Error(e.message ?: e.toString())
                retryRequests.receive()
            }
        }
    }

    LaunchedEffect(selectedArtwork?.id) {
        val selectedId = selectedArtwork?.id ?: return@LaunchedEffect
        detailsState = ArtworkDetailsState.Loading
        galleryImagePaths = emptyList()
        try {
            val artwork = repository.getArtworkDetails(selectedId).first
            galleryImagePaths = repository.getArtworkImagePaths(selectedId)
            detailsState = ArtworkDetailsState.Success(artwork)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            detailsState = ArtworkDetailsState.Error(e.message ?: e.toString())
        }
    }

    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            val selected = selectedArtwork
            if (selected == null) {
                when (val currentState = state) {
                    NearbyArtworksState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is NearbyArtworksState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            Text(currentState.message)
                            Button(onClick = { retryRequests.trySend(Unit) }) {
                                Text("Reîncearcă")
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    is NearbyArtworksState.Success -> {
                        when (selectedTab) {
                            AppTab.Home -> HomeScreen(
                                artworks = currentState.artworks,
                                repository = repository,
                                favoriteIds = favoriteIds,
                                onArtworkSelected = { selectedArtwork = it },
                                onFavoriteChanged = { artworkId, isFavorite ->
                                    favoriteIds = if (isFavorite) {
                                        favoriteIds + artworkId
                                    } else {
                                        favoriteIds - artworkId
                                    }
                                },
                                onTabSelected = { selectedTab = it }
                            )
                            AppTab.Map -> MapScreen(
                                artworks = currentState.artworks,
                                repository = repository,
                                favoriteIds = favoriteIds,
                                onArtworkSelected = { selectedArtwork = it },
                                onFavoriteChanged = { artworkId, isFavorite ->
                                    favoriteIds = if (isFavorite) {
                                        favoriteIds + artworkId
                                    } else {
                                        favoriteIds - artworkId
                                    }
                                },
                                onTabSelected = { selectedTab = it }
                            )
                            AppTab.Favorites -> FavoritesScreen(
                                artworks = currentState.artworks.filter { it.id in favoriteIds },
                                repository = repository,
                                favoriteIds = favoriteIds,
                                onArtworkSelected = { selectedArtwork = it },
                                onFavoriteChanged = { artworkId, isFavorite ->
                                    favoriteIds = if (isFavorite) {
                                        favoriteIds + artworkId
                                    } else {
                                        favoriteIds - artworkId
                                    }
                                },
                                onTabSelected = { selectedTab = it }
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp)
                ) {
                    ArtworkDetailsScreen(
                        selectedArtwork = selected,
                        detailsState = detailsState,
                        imageUrls = (listOfNotNull(selected.coverImagePath) + galleryImagePaths)
                            .distinct()
                            .mapNotNull(repository::imageUrl),
                        isFavorite = selected.id in favoriteIds,
                        onBack = { selectedArtwork = null },
                        onFavoriteChanged = { artworkId, isFavorite ->
                            favoriteIds = if (isFavorite) {
                                favoriteIds + artworkId
                            } else {
                                favoriteIds - artworkId
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    artworks: List<NearbyArtworkDto>,
    repository: ArtworksRepository,
    favoriteIds: Set<String>,
    onArtworkSelected: (NearbyArtworkDto) -> Unit,
    onFavoriteChanged: (String, Boolean) -> Unit,
    onTabSelected: (AppTab) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredArtworks = artworks.filter { artwork ->
        searchQuery.isBlank() ||
            artwork.title.contains(searchQuery, ignoreCase = true) ||
            (artwork.artist?.contains(searchQuery, ignoreCase = true) == true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Bună!",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Descoperă arta locală",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .width(44.dp)
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {}
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Caută o operă sau artist") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
            }

            if (filteredArtworks.isNotEmpty()) {
                item {
                    Text(
                        text = "În apropiere",
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                item {
                    val featured = filteredArtworks.first()
                    FeaturedArtworkCard(
                        artwork = featured,
                        repository = repository,
                        isFavorite = featured.id in favoriteIds,
                        onClick = { onArtworkSelected(featured) },
                        onFavoriteChanged = onFavoriteChanged
                    )
                }

                item {
                    Text(
                        text = "Explorează",
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                items(filteredArtworks, key = { it.id }) { artwork ->
                    ArtworkListCard(
                        artwork = artwork,
                        repository = repository,
                        isFavorite = artwork.id in favoriteIds,
                        onClick = { onArtworkSelected(artwork) },
                        onFavoriteChanged = onFavoriteChanged
                    )
                }
            } else {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Nicio operă găsită",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text("Încearcă alt nume sau categorie.")
                    }
                }
            }
        }

        BottomNavigation(
            selectedTab = AppTab.Home,
            onTabSelected = onTabSelected
        )
    }
}

@Composable
private fun FeaturedArtworkCard(
    artwork: NearbyArtworkDto,
    repository: ArtworksRepository,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavoriteChanged: (String, Boolean) -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            repository.imageUrl(artwork.coverImagePath)?.let { url ->
                AsyncImage(
                    model = url,
                    contentDescription = artwork.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.width(260.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artwork.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${artwork.artist ?: "Artist necunoscut"} · ${formatDistance(artwork.distanceMeters)}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = {
                            onFavoriteChanged(artwork.id, !isFavorite)
                        }) {
                            Text(if (isFavorite) "♥" else "♡")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtworkListCard(
    artwork: NearbyArtworkDto,
    repository: ArtworksRepository,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavoriteChanged: (String, Boolean) -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repository.imageUrl(artwork.coverImagePath)?.let { url ->
                AsyncImage(
                    model = url,
                    contentDescription = artwork.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(96.dp)
                        .height(96.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } ?: Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(96.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("ART")
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = artwork.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artwork.artist ?: "Artist necunoscut",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatDistance(artwork.distanceMeters),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            TextButton(onClick = {
                onFavoriteChanged(artwork.id, !isFavorite)
            }) {
                Text(if (isFavorite) "♥" else "♡")
            }
        }
    }
}

@Composable
private fun BottomNavigation(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Acasă",
                color = if (selectedTab == AppTab.Home) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable { onTabSelected(AppTab.Home) }
            )
            Text(
                text = "Hartă",
                color = if (selectedTab == AppTab.Map) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable { onTabSelected(AppTab.Map) }
            )
            Text(
                text = "Favorite",
                color = if (selectedTab == AppTab.Favorites) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable { onTabSelected(AppTab.Favorites) }
            )
        }
    }
}

@Composable
private fun ArtworkDetailsScreen(
    selectedArtwork: NearbyArtworkDto,
    detailsState: ArtworkDetailsState,
    imageUrls: List<String>,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onFavoriteChanged: (String, Boolean) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { imageUrls.size })

    LaunchedEffect(selectedArtwork.id) {
        pagerState.scrollToPage(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = onBack) {
                Text("Înapoi")
            }
            TextButton(onClick = {
                onFavoriteChanged(selectedArtwork.id, !isFavorite)
            }) {
                Text(if (isFavorite) "♥ Favorite" else "♡ Adaugă la favorite")
            }
        }

        if (imageUrls.isNotEmpty()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
            ) { page ->
                AsyncImage(
                    model = imageUrls[page],
                    contentDescription = selectedArtwork.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (imageUrls.size >= 2) {
                Text("${pagerState.currentPage + 1} / ${imageUrls.size}")
            }
        }

        when (detailsState) {
            ArtworkDetailsState.Loading -> CircularProgressIndicator()
            is ArtworkDetailsState.Error -> Text(detailsState.message)
            is ArtworkDetailsState.Success -> {
                val artwork = detailsState.artwork
                Text(
                    text = artwork.title,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text("Artist: ${artwork.artist ?: selectedArtwork.artist ?: "—"}")
                Text("Adresă: ${artwork.address ?: selectedArtwork.address ?: "—"}")
                Text("Distanță: ${formatDistance(selectedArtwork.distanceMeters)}")
                Text(artwork.description ?: "Descriere indisponibilă.")
            }
        }
    }
}

@Composable
private fun MapScreen(
    artworks: List<NearbyArtworkDto>,
    repository: ArtworksRepository,
    favoriteIds: Set<String>,
    onArtworkSelected: (NearbyArtworkDto) -> Unit,
    onFavoriteChanged: (String, Boolean) -> Unit,
    onTabSelected: (AppTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Hartă",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${artworks.size} opere în zona ta",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
            item {
                Text(
                    text = "Cele mai apropiate",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            items(artworks.sortedBy { it.distanceMeters }, key = { it.id }) { artwork ->
                ArtworkListCard(
                    artwork = artwork,
                    repository = repository,
                    isFavorite = artwork.id in favoriteIds,
                    onClick = { onArtworkSelected(artwork) },
                    onFavoriteChanged = onFavoriteChanged
                )
            }
        }
        BottomNavigation(
            selectedTab = AppTab.Map,
            onTabSelected = onTabSelected
        )
    }
}

@Composable
private fun FavoritesScreen(
    artworks: List<NearbyArtworkDto>,
    repository: ArtworksRepository,
    favoriteIds: Set<String>,
    onArtworkSelected: (NearbyArtworkDto) -> Unit,
    onFavoriteChanged: (String, Boolean) -> Unit,
    onTabSelected: (AppTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Favorite",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            if (artworks.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Nu ai favorite încă",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text("Deschide o operă și apasă „Adaugă la favorite”.")
                    }
                }
            } else {
                items(artworks, key = { it.id }) { artwork ->
                    ArtworkListCard(
                        artwork = artwork,
                        repository = repository,
                        isFavorite = artwork.id in favoriteIds,
                        onClick = { onArtworkSelected(artwork) },
                        onFavoriteChanged = onFavoriteChanged
                    )
                }
            }
        }
        BottomNavigation(
            selectedTab = AppTab.Favorites,
            onTabSelected = onTabSelected
        )
    }
}

private fun formatDistance(distanceMeters: Double): String =
    if (distanceMeters < 1000) {
        "${distanceMeters.roundToInt()} m"
    } else {
        val tenthsOfKilometer = (distanceMeters / 100).roundToInt()
        "${tenthsOfKilometer / 10}.${tenthsOfKilometer % 10} km"
    }
