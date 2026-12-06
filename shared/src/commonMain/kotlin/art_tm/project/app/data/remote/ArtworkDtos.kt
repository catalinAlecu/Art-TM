package art_tm.project.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ArtworkTranslationEn(
    val type: String? = null,
    val title: String? = null,
    val year: String? = null,
    val material: String? = null,
    val dimensions: String? = null,
    val context: String? = null,
    val address: String? = null,
    @SerialName("entry_type") val entryType: String? = null,
    val accessibility: String? = null,
    @SerialName("public_transport") val publicTransport: String? = null,
    val description: String? = null,
    @SerialName("artist_bio") val artistBio: String? = null
)

@Serializable
data class NearbyArtworkDto(
    val id: String,
    val collections: List<String> = emptyList(),
    val type: String? = null,
    val title: String,
    @SerialName("title_en") val titleEn: String? = null,
    val artist: String? = null,
    val address: String? = null,
    @SerialName("cover_image_path") val coverImagePath: String? = null,
    val lat: Double,
    val lng: Double,
    @SerialName("distance_meters") val distanceMeters: Double
)

@Serializable
data class ArtworkImageDto(
    val id: String,
    @SerialName("artwork_id") val artworkId: String,
    @SerialName("image_path") val imagePath: String,
    val caption: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class ArtworkImagePathDto(
    @SerialName("image_path") val imagePath: String,
    @SerialName("sort_order") val sortOrder: Int
)

@Serializable
data class ArtworkDetailDto(
    val id: String,
    val collections: List<String> = emptyList(),
    val type: String? = null,
    val title: String,
    val artist: String? = null,
    val year: String? = null,
    val material: String? = null,
    val dimensions: String? = null,
    val context: String? = null,
    val address: String? = null,
    @SerialName("location_code") val locationCode: String? = null,
    @SerialName("entry_type") val entryType: String? = null,
    val accessibility: String? = null,
    @SerialName("public_transport") val publicTransport: String? = null,
    @SerialName("web_links") val webLinks: List<String> = emptyList(),
    val description: String? = null,
    @SerialName("artist_bio") val artistBio: String? = null,
    @SerialName("video_url") val videoUrl: String? = null,
    val en: ArtworkTranslationEn? = null
)