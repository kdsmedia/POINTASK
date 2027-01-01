package com.altomedia.pointask

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

private const val OFFER_FEED_URL =
    "https://d3r33tlb373kwk.cloudfront.net/public/offers/feed.php"

internal data class Offer(
    val id: String,
    val name: String,
    val anchor: String,
    val conversion: String,
    val url: String,
    val payout: String,
    val icon: String,
)

internal object OfferFeed {
    private const val OFFER_POINTS = 50L
    private const val OFFER_DURATION_SECONDS = 30

    suspend fun fetch(): List<Offer> = withContext(Dispatchers.IO) {
        val connection = (URL(
            "$OFFER_FEED_URL?user_id=${BuildConfig.OFFER_USER_ID}" +
                "&api_key=${BuildConfig.OFFER_API_KEY}&s1=&s2="
        ).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Offer feed HTTP ${connection.responseCode}")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val array = JSONArray(body)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val url = item.optString("url")
                    if (url.isBlank()) continue
                    add(
                        Offer(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            anchor = item.optString("anchor"),
                            conversion = item.optString("conversion"),
                            url = url,
                            payout = item.optString("user_payout"),
                            icon = item.optString("network_icon"),
                        )
                    )
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    fun toTasks(offers: List<Offer>): List<Task> = offers.map { offer ->
        Task(
            id = offerTaskId(offer.id),
            title = offer.anchor.ifBlank { offer.name }.ifBlank { "Offer Survey" },
            desc = offer.conversion.ifBlank { "Selesaikan offer untuk mendapatkan poin." },
            category = "survey",
            points = OFFER_POINTS,
            url = offer.url,
            durationSeconds = OFFER_DURATION_SECONDS,
            thumbnail = offer.icon,
        )
    }

    private fun offerTaskId(raw: String): String {
        val safe = raw.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(80)
        return "offer_" + safe.ifBlank { raw.hashCode().toString().replace('-', 'n') }
    }
}
