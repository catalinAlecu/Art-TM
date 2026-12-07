package art_tm.project.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    Routes,
    Favorites
}

private object AppPalette {
    val stucco = Color(0xFFF3E9D7)
    val iron = Color(0xFF2B2A33)
    val bega = Color(0xFF2E7D7A)
    val park = Color(0xFF5A7D3F)
    val tile = Color(0xFFC94B25)
    val red1989 = Color(0xFFA8232F)
    val baroqueYellow = Color(0xFFE9B949)
    val secessionPink = Color(0xFFE3A8A0)
}

@Composable
fun App() {
    var state by remember { mutableStateOf<NearbyArtworksState>(NearbyArtworksState.Loading) }
    var selectedArtwork by remember { mutableStateOf<NearbyArtworkDto?>(null) }
    var detailsState by remember { mutableStateOf<ArtworkDetailsState>(ArtworkDetailsState.Loading) }
    var galleryImagePaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedTab by remember { mutableStateOf(AppTab.Home) }
    var selectedRoute by remember { mutableStateOf<Route?>(null) }
    var areRoutesLoading by remember { mutableStateOf(true) }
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

    LaunchedEffect(Unit) {
        areRoutesLoading = false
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

    val appColorScheme = lightColorScheme(
        primary = AppPalette.tile,
        onPrimary = Color.White,
        primaryContainer = AppPalette.park,
        onPrimaryContainer = Color.White,
        secondary = AppPalette.bega,
        onSecondary = Color.White,
        secondaryContainer = AppPalette.baroqueYellow,
        onSecondaryContainer = AppPalette.iron,
        tertiary = AppPalette.park,
        onTertiary = Color.White,
        tertiaryContainer = AppPalette.secessionPink,
        onTertiaryContainer = AppPalette.iron,
        error = AppPalette.red1989,
        onError = Color.White,
        background = AppPalette.stucco,
        onBackground = AppPalette.iron,
        surface = AppPalette.stucco,
        onSurface = AppPalette.iron,
        surfaceVariant = Color.White,
        onSurfaceVariant = AppPalette.iron.copy(alpha = 0.72f),
        outline = AppPalette.iron.copy(alpha = 0.2f)
    )

    MaterialTheme(colorScheme = appColorScheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface
        ) {
            val selected = selectedArtwork
            if (selected == null) {
                val route = selectedRoute
                if (route != null) {
                    RouteDetailsPlaceholderScreen(
                        route = route,
                        onBack = { selectedRoute = null }
                    )
                } else when (val currentState = state) {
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
                            Text(currentState.message, color = MaterialTheme.colorScheme.error)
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

                            AppTab.Routes -> Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                                    .safeDrawingPadding()
                            ) {
                                RoutesScreen(
                                    routes = sampleRoutes,
                                    isLoading = areRoutesLoading,
                                    onRouteSelected = { selectedRoute = it },
                                    modifier = Modifier.weight(1f)
                                )
                                BottomNavigation(
                                    selectedTab = AppTab.Routes,
                                    onTabSelected = { selectedTab = it }
                                )
                            }
                        }
                    }
                }
            } else {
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
                            color = MaterialTheme.colorScheme.secondary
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
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = {
                            onFavoriteChanged(artwork.id, !isFavorite)
                        }) {
                            Text(
                                text = if (isFavorite) "♥" else "♡",
                                color = if (isFavorite) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatDistance(artwork.distanceMeters),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            TextButton(onClick = {
                onFavoriteChanged(artwork.id, !isFavorite)
            }) {
                Text(
                    text = if (isFavorite) "♥" else "♡",
                    color = if (isFavorite) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavigationItem("Listă", AppTab.Home, selectedTab, onTabSelected)
            BottomNavigationItem("Hartă", AppTab.Map, selectedTab, onTabSelected)
            BottomNavigationItem("Trasee", AppTab.Routes, selectedTab, onTabSelected)
            BottomNavigationItem("Favorite", AppTab.Favorites, selectedTab, onTabSelected)
        }
    }
}

@Composable
private fun BottomNavigationItem(
    label: String,
    tab: AppTab,
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit
) {
    val isSelected = selectedTab == tab
    val tint = if (isSelected) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable { onTabSelected(tab) }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val strokeWidth = 1.8.dp.toPx()
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            when (tab) {
                AppTab.Home -> {
                    for (row in 0..2) {
                        val y = size.height * (0.28f + row * 0.25f)
                        drawCircle(
                            color = tint,
                            radius = strokeWidth * 0.65f,
                            center = Offset(size.width * 0.18f, y)
                        )
                        drawLine(
                            color = tint,
                            start = Offset(size.width * 0.38f, y),
                            end = Offset(size.width * 0.84f, y),
                            strokeWidth = strokeWidth,
                            cap = StrokeCap.Round
                        )
                    }
                }

                AppTab.Map -> {
                    val map = Path().apply {
                        moveTo(size.width * 0.12f, size.height * 0.2f)
                        lineTo(size.width * 0.39f, size.height * 0.1f)
                        lineTo(size.width * 0.65f, size.height * 0.2f)
                        lineTo(size.width * 0.88f, size.height * 0.1f)
                        lineTo(size.width * 0.88f, size.height * 0.8f)
                        lineTo(size.width * 0.65f, size.height * 0.9f)
                        lineTo(size.width * 0.39f, size.height * 0.8f)
                        lineTo(size.width * 0.12f, size.height * 0.9f)
                        close()
                    }
                    drawPath(map, tint, style = stroke)
                    drawLine(
                        tint,
                        Offset(size.width * 0.39f, size.height * 0.1f),
                        Offset(size.width * 0.39f, size.height * 0.8f),
                        strokeWidth
                    )
                    drawLine(
                        tint,
                        Offset(size.width * 0.65f, size.height * 0.2f),
                        Offset(size.width * 0.65f, size.height * 0.9f),
                        strokeWidth
                    )
                }

                AppTab.Routes -> {
                    val route = Path().apply {
                        moveTo(size.width * 0.2f, size.height * 0.76f)
                        cubicTo(
                            size.width * 0.38f, size.height * 0.76f,
                            size.width * 0.33f, size.height * 0.27f,
                            size.width * 0.55f, size.height * 0.27f
                        )
                        cubicTo(
                            size.width * 0.76f, size.height * 0.27f,
                            size.width * 0.6f, size.height * 0.73f,
                            size.width * 0.82f, size.height * 0.73f
                        )
                    }
                    drawPath(route, tint, style = stroke)
                    drawCircle(
                        tint,
                        radius = strokeWidth * 1.15f,
                        center = Offset(size.width * 0.2f, size.height * 0.76f)
                    )
                    drawCircle(
                        tint,
                        radius = strokeWidth * 1.15f,
                        center = Offset(size.width * 0.82f, size.height * 0.73f)
                    )
                }

                AppTab.Favorites -> {
                    val heart = Path().apply {
                        moveTo(size.width * 0.5f, size.height * 0.86f)
                        cubicTo(
                            size.width * 0.4f,
                            size.height * 0.76f,
                            size.width * 0.12f,
                            size.height * 0.53f,
                            size.width * 0.12f,
                            size.height * 0.34f
                        )
                        cubicTo(
                            size.width * 0.12f,
                            size.height * 0.12f,
                            size.width * 0.4f,
                            size.height * 0.08f,
                            size.width * 0.5f,
                            size.height * 0.3f
                        )
                        cubicTo(
                            size.width * 0.6f,
                            size.height * 0.08f,
                            size.width * 0.88f,
                            size.height * 0.12f,
                            size.width * 0.88f,
                            size.height * 0.34f
                        )
                        cubicTo(
                            size.width * 0.88f,
                            size.height * 0.53f,
                            size.width * 0.6f,
                            size.height * 0.76f,
                            size.width * 0.5f,
                            size.height * 0.86f
                        )
                        close()
                    }
                    drawPath(heart, tint, style = stroke)
                }
            }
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
    var showFullscreenGallery by remember { mutableStateOf(false) }

    LaunchedEffect(selectedArtwork.id) {
        pagerState.scrollToPage(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .background(MaterialTheme.colorScheme.surface)
    ) {
        if (imageUrls.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(460.dp)
                    .background(AppPalette.iron)
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    AsyncImage(
                        model = imageUrls[page],
                        contentDescription = selectedArtwork.title,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { showFullscreenGallery = true }
                    )
                }

                DetailsActionButtons(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    isFavorite = isFavorite,
                    onBack = onBack,
                    onFavoriteClick = {
                        onFavoriteChanged(selectedArtwork.id, !isFavorite)
                    }
                )

                if (imageUrls.size >= 2) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        imageUrls.indices.forEach { page ->
                            Surface(
                                modifier = Modifier.size(6.dp),
                                shape = CircleShape,
                                color = if (pagerState.currentPage == page) {
                                    Color.White
                                } else {
                                    Color.White.copy(alpha = 0.4f)
                                }
                            ) {}
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 36.dp),
                        shape = RoundedCornerShape(50.dp),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${imageUrls.size}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        } else {
            DetailsActionButtons(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                isFavorite = isFavorite,
                onBack = onBack,
                onFavoriteClick = {
                    onFavoriteChanged(selectedArtwork.id, !isFavorite)
                }
            )
        }

        if (showFullscreenGallery && imageUrls.isNotEmpty()) {
            val fullscreenPagerState = rememberPagerState(
                initialPage = pagerState.currentPage,
                pageCount = { imageUrls.size }
            )
            Dialog(
                onDismissRequest = { showFullscreenGallery = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    HorizontalPager(
                        state = fullscreenPagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        AsyncImage(
                            model = imageUrls[page],
                            contentDescription = selectedArtwork.title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(16.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                            .clickable { showFullscreenGallery = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✕",
                            color = Color.White,
                            fontSize = 20.sp
                        )
                    }
                    Text(
                        text = "${fullscreenPagerState.currentPage + 1} / ${imageUrls.size}",
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 24.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        val artwork = (detailsState as? ArtworkDetailsState.Success)?.artwork
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = if (imageUrls.isNotEmpty()) (-24).dp else 0.dp),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = artwork?.title ?: selectedArtwork.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 34.sp
                    )
                    Text(
                        text = artwork?.artist ?: selectedArtwork.artist ?: "Artist necunoscut",
                        color = MaterialTheme.colorScheme.secondary,
                        fontSize = 17.sp
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DetailInfoRow(
                        icon = DetailInfoIcon.Location,
                        text = artwork?.address ?: selectedArtwork.address ?: "Adresă indisponibilă"
                    )
                    artwork?.publicTransport
                        ?.takeIf { it.isNotBlank() }
                        ?.let { publicTransport ->
                            DetailInfoRow(
                                icon = DetailInfoIcon.PublicTransport,
                                text = "Transport public: $publicTransport"
                            )
                        }
                    DetailInfoRow(
                        icon = DetailInfoIcon.Direction,
                        text = formatDistance(selectedArtwork.distanceMeters)
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 2.dp),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )

                Text(
                    text = "Despre lucrare",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                when (detailsState) {
                    ArtworkDetailsState.Loading -> CircularProgressIndicator()
                    is ArtworkDetailsState.Error -> Text(
                        text = detailsState.message,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        lineHeight = 24.sp
                    )

                    is ArtworkDetailsState.Success -> Text(
                        text = detailsState.artwork.description ?: "Descriere indisponibilă.",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        lineHeight = 24.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailsActionButtons(
    modifier: Modifier = Modifier,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onFavoriteClick: () -> Unit
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val strokeWidth = 2.dp.toPx()
                drawLine(
                    color = Color.White,
                    start = Offset(size.width * 0.88f, size.height * 0.5f),
                    end = Offset(size.width * 0.16f, size.height * 0.5f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White,
                    start = Offset(size.width * 0.16f, size.height * 0.5f),
                    end = Offset(size.width * 0.48f, size.height * 0.18f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White,
                    start = Offset(size.width * 0.16f, size.height * 0.5f),
                    end = Offset(size.width * 0.48f, size.height * 0.82f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            }
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable { onFavoriteClick() },
            contentAlignment = Alignment.Center
        ) {
            val heartColor = if (isFavorite) {
                MaterialTheme.colorScheme.error
            } else {
                Color.White
            }
            Canvas(modifier = Modifier.size(18.dp)) {
                val heart = Path().apply {
                    moveTo(size.width * 0.5f, size.height * 0.88f)
                    cubicTo(
                        size.width * 0.4f, size.height * 0.79f,
                        size.width * 0.08f, size.height * 0.54f,
                        size.width * 0.08f, size.height * 0.32f
                    )
                    cubicTo(
                        size.width * 0.08f, size.height * 0.03f,
                        size.width * 0.39f, size.height * 0.02f,
                        size.width * 0.5f, size.height * 0.27f
                    )
                    cubicTo(
                        size.width * 0.61f, size.height * 0.02f,
                        size.width * 0.92f, size.height * 0.03f,
                        size.width * 0.92f, size.height * 0.32f
                    )
                    cubicTo(
                        size.width * 0.92f, size.height * 0.54f,
                        size.width * 0.6f, size.height * 0.79f,
                        size.width * 0.5f, size.height * 0.88f
                    )
                    close()
                }
                if (isFavorite) {
                    drawPath(path = heart, color = heartColor)
                } else {
                    drawPath(
                        path = heart,
                        color = heartColor,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }
    }
}

private enum class DetailInfoIcon {
    Location,
    Direction,
    PublicTransport
}

@Composable
private fun DetailInfoRow(
    icon: DetailInfoIcon,
    text: String
) {
    val color = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val strokeWidth = 1.8.dp.toPx()
            when (icon) {
                DetailInfoIcon.Location -> {
                    val pin = Path().apply {
                        moveTo(size.width * 0.5f, size.height * 0.94f)
                        cubicTo(
                            size.width * 0.38f, size.height * 0.76f,
                            size.width * 0.14f, size.height * 0.52f,
                            size.width * 0.14f, size.height * 0.37f
                        )
                        cubicTo(
                            size.width * 0.14f, size.height * 0.16f,
                            size.width * 0.31f, size.height * 0.06f,
                            size.width * 0.5f, size.height * 0.06f
                        )
                        cubicTo(
                            size.width * 0.69f, size.height * 0.06f,
                            size.width * 0.86f, size.height * 0.16f,
                            size.width * 0.86f, size.height * 0.37f
                        )
                        cubicTo(
                            size.width * 0.86f, size.height * 0.52f,
                            size.width * 0.62f, size.height * 0.76f,
                            size.width * 0.5f, size.height * 0.94f
                        )
                    }
                    drawPath(
                        path = pin,
                        color = color,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = color,
                        radius = size.minDimension * 0.095f,
                        center = Offset(size.width * 0.5f, size.height * 0.36f),
                        style = Stroke(width = strokeWidth)
                    )
                }

                DetailInfoIcon.Direction -> {
                    drawCircle(
                        color = color,
                        radius = size.minDimension * 0.095f,
                        center = Offset(size.width * 0.58f, size.height * 0.16f)
                    )
                    drawLine(
                        color,
                        Offset(size.width * 0.54f, size.height * 0.29f),
                        Offset(size.width * 0.42f, size.height * 0.57f),
                        strokeWidth,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color,
                        Offset(size.width * 0.5f, size.height * 0.36f),
                        Offset(size.width * 0.77f, size.height * 0.45f),
                        strokeWidth,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color,
                        Offset(size.width * 0.46f, size.height * 0.43f),
                        Offset(size.width * 0.21f, size.height * 0.51f),
                        strokeWidth,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color,
                        Offset(size.width * 0.42f, size.height * 0.57f),
                        Offset(size.width * 0.69f, size.height * 0.78f),
                        strokeWidth,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color,
                        Offset(size.width * 0.42f, size.height * 0.57f),
                        Offset(size.width * 0.24f, size.height * 0.89f),
                        strokeWidth,
                        cap = StrokeCap.Round
                    )
                }

                DetailInfoIcon.PublicTransport -> {
                    val vehicle = Path().apply {
                        moveTo(size.width * 0.2f, size.height * 0.72f)
                        lineTo(size.width * 0.2f, size.height * 0.3f)
                        cubicTo(
                            size.width * 0.2f, size.height * 0.16f,
                            size.width * 0.32f, size.height * 0.1f,
                            size.width * 0.5f, size.height * 0.1f
                        )
                        cubicTo(
                            size.width * 0.68f, size.height * 0.1f,
                            size.width * 0.8f, size.height * 0.16f,
                            size.width * 0.8f, size.height * 0.3f
                        )
                        lineTo(size.width * 0.8f, size.height * 0.72f)
                        close()
                    }
                    drawPath(
                        path = vehicle,
                        color = color,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawLine(
                        color,
                        Offset(size.width * 0.22f, size.height * 0.48f),
                        Offset(size.width * 0.78f, size.height * 0.48f),
                        strokeWidth,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = color,
                        radius = strokeWidth * 1.1f,
                        center = Offset(size.width * 0.34f, size.height * 0.64f)
                    )
                    drawCircle(
                        color = color,
                        radius = strokeWidth * 1.1f,
                        center = Offset(size.width * 0.66f, size.height * 0.64f)
                    )
                }
            }
        }
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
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
