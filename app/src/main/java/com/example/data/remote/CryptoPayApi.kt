package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class WorkerCreateInvoiceRequest(
    @Json(name = "itemId") val itemId: String,
    @Json(name = "preferredAsset") val preferredAsset: String
)

@JsonClass(generateAdapter = true)
data class WorkerCreateInvoiceResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "invoiceId") val invoiceId: Long? = null,
    @Json(name = "itemId") val itemId: String? = null,
    @Json(name = "itemTitle") val itemTitle: String? = null,
    @Json(name = "isPlanUpgrade") val isPlanUpgrade: Boolean? = null,
    @Json(name = "asset") val asset: String? = null,
    @Json(name = "usdAmount") val usdAmount: String? = null,
    @Json(name = "payUrl") val payUrl: String? = null,
    @Json(name = "error") val error: String? = null
)

@JsonClass(generateAdapter = true)
data class WorkerCheckInvoiceRequest(
    @Json(name = "invoiceId") val invoiceId: Long
)

@JsonClass(generateAdapter = true)
data class WorkerCheckInvoiceResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "invoiceId") val invoiceId: Long? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "itemId") val itemId: String? = null,
    @Json(name = "isPlanUpgrade") val isPlanUpgrade: Boolean? = null,
    @Json(name = "paidAsset") val paidAsset: String? = null,
    @Json(name = "usdAmount") val usdAmount: String? = null,
    @Json(name = "error") val error: String? = null
)

interface CryptoPayApi {
    @POST("create-invoice")
    suspend fun createInvoice(
        @Header("Authorization") bearerToken: String,
        @Body request: WorkerCreateInvoiceRequest
    ): WorkerCreateInvoiceResponse

    @POST("check-invoice")
    suspend fun checkInvoice(
        @Header("Authorization") bearerToken: String,
        @Body request: WorkerCheckInvoiceRequest
    ): WorkerCheckInvoiceResponse
}
