package ru.dcampfire.client

import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import ru.dcampfire.api.apis.AlbumApi
import ru.dcampfire.api.apis.AuthApi
import ru.dcampfire.api.apis.BonfireApi
import ru.dcampfire.api.apis.MediaApi
import ru.dcampfire.api.apis.MembershipApi
import ru.dcampfire.api.apis.MessageApi
import ru.dcampfire.api.apis.ModerationApi
import ru.dcampfire.api.apis.ProfileApi
import ru.dcampfire.api.apis.ReferenceApi
import ru.dcampfire.api.infrastructure.Serializer
import ru.dcampfire.api.models.Problem
import ru.dcampfire.api.models.ProfileRead

class ApiFailure(val status: Int, val problem: Problem) : IOException(problem.code)

class InvalidResponse : IOException("Invalid server response")

class CampfireClient(baseUrl: String, token: () -> String?) {
    val json =
        Json(Serializer.kotlinxSerializationJson) {
            isLenient = false
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    private val base = baseUrl.trimEnd('/').plus("/").toHttpUrl()

    @Volatile private var clockOffset = 0L

    fun localTimestamp(serverMillis: Long): Long = serverMillis - clockOffset

    val http =
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .addInterceptor { chain ->
                val request = chain.request()
                val sameOrigin = isSameOrigin(request.url)
                val builder = request.newBuilder()
                if (sameOrigin) {
                    token()?.takeIf(String::isNotBlank)?.let {
                        builder.header("Authorization", "Bearer $it")
                    }
                }
                val response = chain.proceed(builder.build())
                if (sameOrigin) {
                    response.header("Date")?.let { date ->
                        runCatching {
                            ZonedDateTime.parse(
                                date,
                                DateTimeFormatter.RFC_1123_DATE_TIME,
                            )
                                .toInstant()
                                .toEpochMilli()
                        }
                            .getOrNull()
                            ?.let { clockOffset = it - System.currentTimeMillis() }
                    }
                }
                response
            }
            .build()
    private val retrofit =
        Retrofit.Builder()
            .baseUrl(base)
            .client(http)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    val auth: AuthApi = retrofit.create(AuthApi::class.java)
    val profile: ProfileApi = retrofit.create(ProfileApi::class.java)
    val reference: ReferenceApi = retrofit.create(ReferenceApi::class.java)
    val bonfires: BonfireApi = retrofit.create(BonfireApi::class.java)
    val membership: MembershipApi = retrofit.create(MembershipApi::class.java)
    val messages: MessageApi = retrofit.create(MessageApi::class.java)
    val moderation: ModerationApi = retrofit.create(ModerationApi::class.java)
    val albums: AlbumApi = retrofit.create(AlbumApi::class.java)
    private val media: MediaApi = retrofit.create(MediaApi::class.java)

    suspend fun uploadAvatar(bytes: ByteArray, type: String?): ProfileRead {
        val file =
            MultipartBody.Part.createFormData(
                "file",
                "avatar",
                bytes.toRequestBody(type?.toMediaTypeOrNull()),
            )
        return body(profile.uploadAvatar(file))
    }

    suspend fun avatar(path: String): ByteArray {
        val url = requireNotNull(base.resolve(path))
        require(isSameOrigin(url))
        return body(media.getAvatar(url.pathSegments.last())).use { it.bytes() }
    }

    fun <T> body(response: Response<T>): T {
        check(response)
        return response.body() ?: throw InvalidResponse()
    }

    fun done(response: Response<Unit>) {
        check(response)
    }

    private fun check(response: Response<*>) {
        if (response.isSuccessful) return
        val problem =
            response.errorBody()?.use { body ->
                runCatching { json.decodeFromString<Problem>(body.string()) }.getOrNull()
            } ?: Problem(code = if (response.code() == 401) "UNAUTHORIZED" else "UNKNOWN")
        throw ApiFailure(response.code(), problem)
    }

    fun websocketRequest(): Request =
        Request.Builder().url(base.newBuilder().addPathSegments("api/v1/ws").build()).build()

    private fun isSameOrigin(url: HttpUrl): Boolean =
        url.scheme == base.scheme && url.host == base.host && url.port == base.port
}
