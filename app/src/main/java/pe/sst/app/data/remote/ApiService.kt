package pe.sst.app.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import retrofit2.http.*

interface ApiService {
    @POST("auth/register/")
    suspend fun register(@Body body: JsonObject): UserDto

    @POST("auth/register-company/")
    suspend fun registerCompany(@Body body: JsonObject): JsonObject

    @POST("auth/verify/")
    suspend fun verify(@Body body: VerifyRequest): JsonObject

    /** Always 204, whether or not the email exists, so accounts can't be enumerated. */
    @POST("auth/password-reset/")
    suspend fun passwordReset(@Body body: JsonObject): retrofit2.Response<Unit>

    /** Invalidates every access and refresh token issued to this user (US114). */
    @POST("auth/logout-all/")
    suspend fun logoutAll(): retrofit2.Response<Unit>

    @GET("auth/privacy/")
    suspend fun privacy(): JsonObject

    @PATCH("auth/privacy/")
    suspend fun updatePrivacy(@Body body: JsonObject): JsonObject

    @POST("auth/privacy/consent/")
    suspend fun acceptPrivacy(@Body body: JsonObject): JsonObject

    @DELETE("auth/privacy/consent/")
    suspend fun revokePrivacy(): JsonObject

    @GET("notifications/unread-count/")
    suspend fun unreadNotifications(): JsonObject

    @GET("notifications/preferences/")
    suspend fun notificationPreferences(): JsonArray

    @PUT("notifications/preferences/")
    suspend fun saveNotificationPreferences(@Body body: JsonArray): JsonArray

    // Paths come exclusively from ResourceCatalog. QueryMap preserves relative URLs and
    // page numbers, avoiding credentials being forwarded to a pagination URL's host.
    @GET
    suspend fun list(@Url path: String, @QueryMap query: Map<String, String>): Paginated<JsonObject>

    @GET
    suspend fun get(@Url path: String, @QueryMap query: Map<String, String> = emptyMap()): JsonObject

    /** Some summaries (pending trainings, signage per area) answer with a bare array. */
    @GET
    suspend fun getElement(@Url path: String, @QueryMap query: Map<String, String> = emptyMap()): JsonElement

    @POST
    suspend fun post(@Url path: String, @Body body: JsonObject): JsonObject

    @PUT
    suspend fun put(@Url path: String, @Body body: JsonObject): JsonObject

    @PATCH
    suspend fun patch(@Url path: String, @Body body: JsonObject): JsonObject

    @DELETE
    suspend fun delete(@Url path: String): retrofit2.Response<Unit>


    @POST("auth/login/")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @POST("auth/refresh/")
    suspend fun refresh(@Body body: RefreshRequest): RefreshResponse

    @GET("auth/me/")
    suspend fun me(): UserDto

    @GET("auth/areas/")
    suspend fun areas(@Query("page") page: Int = 1): Paginated<AreaDto>

    @GET("categories/")
    suspend fun categories(@Query("page") page: Int = 1): Paginated<CategoryDto>

    @GET("reports/")
    suspend fun reports(@Query("status") status: String? = null, @Query("page") page: Int = 1): Paginated<ReportDto>

    /**
     * Sube un reporte con su foto.
     *
     * El client_uuid lo genera la app antes de enviar: si la subida falla y se reintenta,
     * el backend reconoce el uuid y devuelve el reporte existente en vez de duplicarlo.
     */
    @Multipart
    @POST("reports/")
    suspend fun createReport(
        @Tag owner: SessionOwner,
        @Part("client_uuid") clientUuid: RequestBody,
        @Part("kind") kind: RequestBody,
        @Part("severity") severity: RequestBody,
        @Part("description") description: RequestBody,
        @Part("occurred_at") occurredAt: RequestBody,
        @Part("form_variant") formVariant: RequestBody,
        @Part("synced_offline") syncedOffline: RequestBody,
        @Part("is_anonymous") isAnonymous: RequestBody,
        @Part("area") area: RequestBody?,
        @Part("category") category: RequestBody?,
        @Part("latitude") latitude: RequestBody?,
        @Part("longitude") longitude: RequestBody?,
        @Part photo: MultipartBody.Part?,
    ): ReportDto

    @GET("experiments/my-variant/")
    suspend fun myVariant(@Query("key") key: String = "report_form"): AssignmentDto
}

/** Binds offline uploads to the session that owns the local report. */
data class SessionOwner(val id: Int)
