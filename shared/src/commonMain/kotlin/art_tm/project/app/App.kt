package art_tm.project.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import art_tm.project.app.data.remote.ArtworksRepository
import art_tm.project.app.data.remote.NearbyArtworkDto
import art_tm.project.app.data.remote.createArtTmSupabaseClient
import art_tm.project.app.shared.config.SupabaseConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel

private sealed interface NearbyArtworksState {
    data object Loading : NearbyArtworksState
    data class Error(val message: String) : NearbyArtworksState
    data class Success(val artworks: List<NearbyArtworkDto>) : NearbyArtworksState
}

@Composable
fun App() {
    var state by remember { mutableStateOf<NearbyArtworksState>(NearbyArtworksState.Loading) }
    val retryRequests = remember { Channel<Unit>(Channel.CONFLATED) }

    LaunchedEffect(Unit) {
        while (true) {
            state = NearbyArtworksState.Loading
            try {
                val repository = ArtworksRepository(
                    createArtTmSupabaseClient(
                        SupabaseConfig.URL,
                        SupabaseConfig.ANON_KEY
                    )
                )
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

    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = artwork.title,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text("Artist: ${artwork.artist ?: "—"}")
                                    Text("Adresă: ${artwork.address ?: "—"}")
                                    Text("Distanță: ${artwork.distanceMeters} m")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
