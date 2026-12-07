package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LrcResult(
    val syncedLrc: String,
    val plainLyrics: String
)

data class NetworkMetrics(
    val cacheHits: Int = 0,
    val networkFetches: Int = 0,
    val isOnline: Boolean = true,
    val lastSyncMs: Long = 0L
)

data class ResolvedStream(
    val streamUrl: String,
    val artworkUrl: String = "",
    val providerLabel: String = "Audius Live"
)

class ZyvenNetworkClient(private val context: Context) {

    @Volatile
    private var cachedAudiusHost: String? = null

    private val fallbackAudiusHosts = listOf(
        "https://discoveryprovider.audius.co",
        "https://discoveryprovider2.audius.co",
        "https://discoveryprovider3.audius.co"
    )

    private val diskCache = Cache(
        directory = File(context.cacheDir, "zyven_http_cache"),
        maxSize = 50L * 1024L * 1024L // 50 MB HTTP disk cache
    )

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cache(diskCache)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            var request = chain.request()
            if (!isNetworkAvailable()) {
                val cacheControl = CacheControl.Builder()
                    .onlyIfCached()
                    .maxStale(7, TimeUnit.DAYS)
                    .build()
                request = request.newBuilder()
                    .cacheControl(cacheControl)
                    .header("User-Agent", "ZYVEN-Music/1.0 (Android)")
                    .build()
            } else {
                request = request.newBuilder()
                    .header("User-Agent", "ZYVEN-Music/1.0 (Android)")
                    .build()
            }
            chain.proceed(request)
        }
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            // Do not force aggressive cache headers on streaming audio endpoints
            val isAudioStream = chain.request().url.encodedPath.contains("/stream") ||
                response.header("Content-Type").orEmpty().startsWith("audio/")
            if (isAudioStream) {
                response
            } else {
                val cacheControl = CacheControl.Builder()
                    .maxAge(10, TimeUnit.MINUTES)
                    .build()
                response.newBuilder()
                    .removeHeader("Pragma")
                    .header("Cache-Control", cacheControl.toString())
                    .build()
            }
        }
        .build()

    fun isNetworkAvailable(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    suspend fun getString(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).get().build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}")
                }
                response.body?.string().orEmpty()
            }
        }
    }

    /**
     * Dynamically discovers a healthy Audius v1 discovery host from https://api.audius.co.
     */
    suspend fun resolveAudiusHost(forceRefresh: Boolean = false): String = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cachedAudiusHost?.let { return@withContext it }
        }
        val discovered = getString("https://api.audius.co").mapCatching { body ->
            val arr = JSONObject(body).optJSONArray("data")
            val hosts = mutableListOf<String>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val h = arr.optString(i).trimEnd('/')
                    if (h.startsWith("https://")) hosts += h
                }
            }
            hosts.firstOrNull()
        }.getOrNull()

        val chosen = discovered ?: fallbackAudiusHosts.first()
        cachedAudiusHost = chosen
        chosen
    }

    suspend fun fetchAudiusTrending(limit: Int = 16): Result<List<TrackEntity>> =
        withContext(Dispatchers.IO) {
            val hosts = buildList {
                add(resolveAudiusHost())
                addAll(fallbackAudiusHosts)
            }.distinct()

            var lastErr: Throwable? = null
            for (host in hosts) {
                val url = "$host/v1/tracks/trending?app_name=ZYVEN&limit=$limit"
                val res = getString(url).map { body -> parseAudiusTracks(body, host) }
                if (res.isSuccess && res.getOrNull()?.isNotEmpty() == true) {
                    cachedAudiusHost = host
                    return@withContext res
                }
                lastErr = res.exceptionOrNull()
            }
            Result.failure(lastErr ?: IllegalStateException("No Audius host available"))
        }

    suspend fun searchAudius(query: String, limit: Int = 10): Result<List<TrackEntity>> =
        withContext(Dispatchers.IO) {
            val host = resolveAudiusHost()
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "$host/v1/tracks/search?query=$encoded&app_name=ZYVEN&limit=$limit"
            getString(url).map { body -> parseAudiusTracks(body, host) }
        }

    suspend fun fetchTopRadioStations(limit: Int = 10): Result<List<TrackEntity>> =
        withContext(Dispatchers.IO) {
            val endpoints = listOf(
                "https://de1.api.radio-browser.info/json/stations/topvote/$limit",
                "https://at1.api.radio-browser.info/json/stations/topvote/$limit"
            )
            var lastErr: Throwable? = null
            for (url in endpoints) {
                val res = getString(url).map { body -> parseRadioStations(body) }
                if (res.isSuccess && res.getOrNull()?.isNotEmpty() == true) {
                    return@withContext res
                }
                lastErr = res.exceptionOrNull()
            }
            Result.failure(lastErr ?: IllegalStateException("Radio Browser unavailable"))
        }

    suspend fun fetchLrclibLyrics(title: String, artist: String): Result<LrcResult> =
        withContext(Dispatchers.IO) {
            val t = URLEncoder.encode(title, "UTF-8")
            val a = URLEncoder.encode(artist, "UTF-8")
            val url = "https://lrclib.net/api/get?track_name=$t&artist_name=$a"
            getString(url).map { body ->
                val obj = JSONObject(body)
                LrcResult(
                    syncedLrc = obj.optString("syncedLyrics", ""),
                    plainLyrics = obj.optString("plainLyrics", "")
                )
            }
        }

    suspend fun fetchItunesSearch(query: String, limit: Int = 8): Result<List<TrackEntity>> =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=$limit"
            getString(url).map { body -> parseItunesTracks(body) }
        }

    /**
     * Multi-provider automatic online stream resolver so ANY tapped track plays real audio online:
     * 1. Audius v1 full-track search by title + artist
     * 2. iTunes / Apple Music AAC preview stream matching title + artist
     * 3. Audius v1 full-track trending match (deterministic index)
     * 4. Radio Browser live HTTPS music stream fallback
     */
    suspend fun resolveLiveStreamForTrack(track: TrackEntity): ResolvedStream? =
        withContext(Dispatchers.IO) {
            if (!isNetworkAvailable()) return@withContext null

            // 1. Try Audius full-track search
            val audiusMatch = searchAudius("${track.title} ${track.artist}", limit = 4)
                .getOrNull()
                ?.firstOrNull { it.streamUrl.startsWith("https://") }
            if (audiusMatch != null) {
                return@withContext ResolvedStream(
                    streamUrl = audiusMatch.streamUrl,
                    artworkUrl = audiusMatch.artworkUrl,
                    providerLabel = "Audius Full Track"
                )
            }

            // 2. Try iTunes exact track match (reliable HTTPS AAC audio)
            val itunesMatch = fetchItunesSearch("${track.title} ${track.artist}", limit = 4)
                .getOrNull()
                ?.firstOrNull { it.streamUrl.startsWith("https://") }
            if (itunesMatch != null) {
                return@withContext ResolvedStream(
                    streamUrl = itunesMatch.streamUrl,
                    artworkUrl = itunesMatch.artworkUrl,
                    providerLabel = "iTunes Stream"
                )
            }

            // 3. Fallback to Audius full-length trending stream
            val trending = fetchAudiusTrending(limit = 12).getOrNull().orEmpty()
                .filter { it.streamUrl.startsWith("https://") }
            if (trending.isNotEmpty()) {
                val pick = trending[kotlin.math.abs(track.id.hashCode()) % trending.size]
                return@withContext ResolvedStream(
                    streamUrl = pick.streamUrl,
                    artworkUrl = pick.artworkUrl,
                    providerLabel = "Audius Full Track"
                )
            }

            // 4. Last online fallback: top-voted HTTPS radio station
            val radio = fetchTopRadioStations(limit = 6).getOrNull().orEmpty()
                .firstOrNull { it.streamUrl.startsWith("https://") }
            if (radio != null) {
                return@withContext ResolvedStream(
                    streamUrl = radio.streamUrl,
                    artworkUrl = radio.artworkUrl,
                    providerLabel = "Live Radio"
                )
            }

            null
        }

    fun parseAudiusTracks(json: String, host: String = "https://discoveryprovider.audius.co"): List<TrackEntity> {
        val root = JSONObject(json)
        val data = root.optJSONArray("data") ?: return emptyList()
        val list = mutableListOf<TrackEntity>()
        val cleanHost = host.trimEnd('/')
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
            val title = obj.optString("title", "Untitled")
            val user = obj.optJSONObject("user")
            val artist = user?.optString("name", "Independent Artist") ?: "Independent Artist"
            val artwork = obj.optJSONObject("artwork")
            val artworkUrl = artwork?.optString("480x480")
                ?.takeIf { it.isNotBlank() }
                ?: artwork?.optString("150x150").orEmpty()
            val durationSec = obj.optLong("duration", 195L).coerceAtLeast(30L)
            val streamUrl = "$cleanHost/v1/tracks/$id/stream?app_name=ZYVEN"
            val hash = kotlin.math.abs(id.hashCode())
            list += TrackEntity(
                id = "audius_$id",
                title = title,
                artist = artist,
                album = obj.optString("mood").takeIf { it.isNotBlank() } ?: "Audius Hi-Fi",
                year = 2026,
                durationMs = durationSec * 1000L,
                streamUrl = streamUrl,
                artworkUrl = artworkUrl,
                artworkSeed = (hash % 15) + 1,
                sourceType = "AUDIUS",
                codec = "MP3",
                sampleRateHz = 44_100,
                bitDepth = 16,
                bitrateKbps = 320,
                bpm = 90 + (hash % 54),
                energyX = ((hash % 90) + 5) / 100f,
                brightnessY = (((hash / 7) % 90) + 5) / 100f,
                playCount = 30 + (hash % 40),
                folderPath = "/Stream/Audius"
            )
        }
        return list
    }

    fun parseRadioStations(json: String): List<TrackEntity> {
        val arr = JSONArray(json)
        val list = mutableListOf<TrackEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val uuid = obj.optString("stationuuid").takeIf { it.isNotBlank() } ?: continue
            val streamUrl = obj.optString("url_resolved").takeIf { it.startsWith("https://") }
                ?: continue
            val name = obj.optString("name", "Live FM").trim()
            val country = obj.optString("country", "Global Radio")
            val codec = obj.optString("codec", "AAC").uppercase().ifBlank { "AAC" }
            val bitrate = obj.optInt("bitrate", 128).coerceAtLeast(64)
            val hash = kotlin.math.abs(uuid.hashCode())
            list += TrackEntity(
                id = "radio_$uuid",
                title = name,
                artist = country.ifBlank { "Global Radio" },
                album = "Live Radio Browser",
                year = 2026,
                durationMs = 0L,
                streamUrl = streamUrl,
                artworkUrl = obj.optString("favicon", ""),
                artworkSeed = (hash % 15) + 1,
                sourceType = "RADIO",
                codec = codec,
                sampleRateHz = 48_000,
                bitDepth = 16,
                bitrateKbps = bitrate,
                bpm = 112,
                energyX = ((hash % 80) + 10) / 100f,
                brightnessY = (((hash / 11) % 80) + 10) / 100f,
                folderPath = "/Stream/Radio"
            )
        }
        return list
    }

    fun parseItunesTracks(json: String): List<TrackEntity> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("results") ?: return emptyList()
        val list = mutableListOf<TrackEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val trackId = obj.optLong("trackId", 0L)
            if (trackId == 0L) continue
            val title = obj.optString("trackName", "Unknown")
            val artist = obj.optString("artistName", "Unknown Artist")
            val album = obj.optString("collectionName", "Single")
            val artwork = obj.optString("artworkUrl100", "").replace("100x100bb", "600x600bb")
            val preview = obj.optString("previewUrl", "")
            val duration = obj.optLong("trackTimeMillis", 180_000L)
            val hash = kotlin.math.abs(trackId.hashCode())
            list += TrackEntity(
                id = "itunes_$trackId",
                title = title,
                artist = artist,
                album = album,
                year = obj.optString("releaseDate", "2025").take(4).toIntOrNull() ?: 2025,
                durationMs = duration,
                streamUrl = preview,
                artworkUrl = artwork,
                artworkSeed = (hash % 15) + 1,
                sourceType = "DEEZER",
                codec = "AAC",
                sampleRateHz = 44_100,
                bitDepth = 16,
                bitrateKbps = 256,
                bpm = 92 + (hash % 48),
                energyX = ((hash % 85) + 8) / 100f,
                brightnessY = (((hash / 5) % 85) + 8) / 100f,
                folderPath = "/Stream/Catalog"
            )
        }
        return list
    }
}
