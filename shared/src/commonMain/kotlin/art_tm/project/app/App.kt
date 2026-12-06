package art_tm.project.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import coil3.compose.AsyncImage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@Composable
fun App() {
    var state by remember { mutableStateOf<NearbyArtworksState>(NearbyArtworksState.Loading) }
    var selectedArtwork by remember { mutableStateOf<NearbyArtworkDto?>(null) }
    var detailsState by remember { mutableStateOf<ArtworkDetailsState>(ArtworkDetailsState.Loading) }
    var galleryImagePaths by remember { mutableStateOf<List<String>>(emptyList()) }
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val selected = selectedArtwork
            if (selected == null) {
                Text(
                    text = "Lucrări în apropiere",
                    style = MaterialTheme.typography.headlineSmall
                )

                when (val currentState = state) {
                    NearbyArtworksState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is NearbyArtworksState.Error -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(currentState.message)
                            Button(onClick = { retryRequests.trySend(Unit) }) {
                                Text("Reîncearcă")
                            }
                        }
                    }

                    is NearbyArtworksState.Success -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(currentState.artworks, key = { it.id }) { artwork ->
                                Card(
                                    onClick = { selectedArtwork = artwork },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        repository.imageUrl(artwork.coverImagePath)?.let { url ->
                                            AsyncImage(
                                                model = url,
                                                contentDescription = artwork.title,
                                                contentScale = ContentScale.Crop,
                                                alignment = Alignment.TopCenter,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(180.dp)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = artwork.title,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "Artist: ${artwork.artist ?: "—"}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Adresă: ${artwork.address ?: "—"}",
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text("Distanță: ${formatDistance(artwork.distanceMeters)}")
                                        }
                                    }
                                }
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
                    onBack = { selectedArtwork = null }
                )
            }
        }
    }
}

@Composable
private fun ArtworkDetailsScreen(
    selectedArtwork: NearbyArtworkDto,
    detailsState: ArtworkDetailsState,
    imageUrls: List<String>,
    onBack: () -> Unit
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
        Button(onClick = onBack) {
            Text("Înapoi")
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

private fun formatDistance(distanceMeters: Double): String =
    if (distanceMeters < 1000) {
        "${distanceMeters.roundToInt()} m"
    } else {
        val tenthsOfKilometer = (distanceMeters / 100).roundToInt()
        "${tenthsOfKilometer / 10}.${tenthsOfKilometer % 10} km"
    }
