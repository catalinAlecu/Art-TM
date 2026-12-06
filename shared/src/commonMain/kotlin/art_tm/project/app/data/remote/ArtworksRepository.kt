package art_tm.project.app.data.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.Serializable

@Serializable
private data class NearbyParams(
    val user_lat: Double,
    val user_lng: Double,
    val radius_meters: Double
)

class ArtworksRepository(
    private val supabase: SupabaseClient
) {
    private val bucket = supabase.storage.from("artworks")

    fun imageUrl(imagePath: String?): String? =
        imagePath?.takeIf { it.isNotBlank() }?.let { bucket.publicUrl(it) }

    suspend fun getNearbyArtworks(
        lat: Double,
        lng: Double,
        radiusMeters: Double = 2000.0
    ): List<NearbyArtworkDto> =
        supabase.postgrest
            .rpc(
                function = "nearby_artworks",
                parameters = NearbyParams(
                    user_lat = lat,
                    user_lng = lng,
                    radius_meters = radiusMeters
                )
            )
            .decodeList<NearbyArtworkDto>()

    suspend fun getArtworkDetails(id: String): Pair<ArtworkDetailDto, List<ArtworkImageDto>> {
        val artwork = supabase.from("artworks")
            .select {
                filter { eq("id", id) }
            }
            .decodeSingle<ArtworkDetailDto>()

        val images = supabase.from("artwork_images")
            .select {
                filter { eq("artwork_id", id) }
                order(column = "sort_order", order = Order.ASCENDING)
            }
            .decodeList<ArtworkImageDto>()

        return artwork to images
    }

    suspend fun getArtworkImagePaths(artworkId: String): List<String> =
        supabase.from("artwork_images")
            .select(columns = Columns.list("image_path", "sort_order")) {
                filter { eq("artwork_id", artworkId) }
                order(column = "sort_order", order = Order.ASCENDING)
            }
            .decodeList<ArtworkImagePathDto>()
            .map { it.imagePath }
}