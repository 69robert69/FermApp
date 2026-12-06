package ro.fermapp.app.data

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import ro.fermapp.domain.Position

/** The city or village and the county of a point. */
data class Place(val city: String?, val county: String?)

/**
 * Finds the city and county of a point with the OpenStreetMap address lookup (Nominatim). It is
 * called from the device, at most once per parcel position, as its usage policy asks; a failure
 * only leaves the fields for the farmer to fill in.
 */
object Places {
    private const val ENDPOINT = "https://nominatim.openstreetmap.org/reverse"
    private val cache = mutableMapOf<String, Place>()

    @Serializable
    private data class Answer(val address: Address? = null)

    @Serializable
    private data class Address(
        val village: String? = null,
        val town: String? = null,
        val city: String? = null,
        val hamlet: String? = null,
        val suburb: String? = null,
        val county: String? = null,
        val state: String? = null,
    )

    suspend fun lookup(point: Position): Place? {
        // About 100 m: a parcel moved a little keeps its place without a new lookup.
        val key = "${(point.lat * 1000).toLong()},${(point.lng * 1000).toLong()}"
        cache[key]?.let { return it }
        val place = runCatching {
            val response = Api.http.get(ENDPOINT) {
                parameter("format", "jsonv2")
                parameter("lat", point.lat)
                parameter("lon", point.lng)
                parameter("zoom", 14)
                parameter("addressdetails", 1)
                parameter("accept-language", "ro,en")
                header("User-Agent", "FermApp/1.0")
            }
            if (!response.status.isSuccess()) return null
            val address = AppJson.decodeFromString(Answer.serializer(), response.bodyAsText()).address ?: return null
            val city = address.village ?: address.town ?: address.city ?: address.hamlet ?: address.suburb
            // Bucharest has no county: the city stands for it.
            val county = (address.county ?: address.state ?: address.city?.takeIf { it == "București" })?.let(::countyName)
            Place(city, county).takeIf { city != null || county != null }
        }.getOrNull()
        // Only answers are kept: without a connection the next try asks again.
        if (place != null) cache[key] = place
        return place
    }

    private fun countyName(value: String): String =
        value.removePrefix("Județul ").removePrefix("Judetul ").removeSuffix(" County").trim()
}
