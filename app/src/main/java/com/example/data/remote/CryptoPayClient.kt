package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.CryptoAsset
import com.example.data.model.PendingCryptoInvoice
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class CryptoPayClient {

    private val rawBackendUrl: String
        get() = BuildConfig.CRYPTO_PAY_BACKEND_URL.trim()

    private val normalizedBaseUrl: String?
        get() {
            val envValue = rawBackendUrl
            val candidate = if (envValue.isBlank() || envValue == PLACEHOLDER_URL) {
                DEFAULT_BACKEND_URL
            } else {
                envValue
            }
            if (candidate.contains("dash.cloudflare.com", ignoreCase = true)) return null
            val withSlash = if (candidate.endsWith("/")) candidate else "$candidate/"
            val parsed = withSlash.toHttpUrlOrNull() ?: return null
            if (!parsed.isHttps) return null
            return parsed.toString()
        }

    val isConfigured: Boolean
        get() = normalizedBaseUrl != null

    private fun buildApi(baseUrl: String): CryptoPayApi {
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(CryptoPayApi::class.java)
    }

    private suspend fun getFirebaseBearerToken(): String {
        val user = Firebase.auth.currentUser
            ?: throw IllegalStateException("Debes iniciar sesión con Google para pagar.")
        val tokenResult = user.getIdToken(false).await()
        val token = tokenResult.token
            ?: throw IllegalStateException("No se pudo validar tu sesión de Firebase.")
        return "Bearer $token"
    }

    suspend fun createInvoice(
        itemId: String,
        itemTitle: String,
        isPlanUpgrade: Boolean,
        usdAmount: String,
        preferredAsset: CryptoAsset
    ): Result<PendingCryptoInvoice> {
        val baseUrl = normalizedBaseUrl
            ?: return Result.failure(
                IllegalStateException(
                    "Configura CRYPTO_PAY_BACKEND_URL con tu URL *.workers.dev en Secrets de AI Studio."
                )
            )
        return try {
            val bearer = getFirebaseBearerToken()
            val response = buildApi(baseUrl).createInvoice(
                bearerToken = bearer,
                request = WorkerCreateInvoiceRequest(
                    itemId = itemId,
                    preferredAsset = preferredAsset.code
                )
            )
            val invoiceId = response.invoiceId
            val payUrl = response.payUrl
            if (response.ok && invoiceId != null && !payUrl.isNullOrBlank()) {
                Result.success(
                    PendingCryptoInvoice(
                        invoiceId = invoiceId,
                        itemId = response.itemId ?: itemId,
                        itemTitle = response.itemTitle ?: itemTitle,
                        isPlanUpgrade = response.isPlanUpgrade ?: isPlanUpgrade,
                        asset = preferredAsset,
                        usdAmount = response.usdAmount ?: usdAmount,
                        payUrl = payUrl
                    )
                )
            } else {
                Result.failure(
                    IllegalStateException(mapServerError(response.error))
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            Result.failure(IllegalStateException("Error del servidor de pagos (HTTP ${e.code()})."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkInvoicePaid(invoiceId: Long): Result<WorkerCheckInvoiceResponse> {
        val baseUrl = normalizedBaseUrl
            ?: return Result.failure(
                IllegalStateException("Falta configurar CRYPTO_PAY_BACKEND_URL en Secrets de AI Studio.")
            )
        return try {
            val bearer = getFirebaseBearerToken()
            val response = buildApi(baseUrl).checkInvoice(
                bearerToken = bearer,
                request = WorkerCheckInvoiceRequest(invoiceId = invoiceId)
            )
            if (response.ok) {
                Result.success(response)
            } else {
                Result.failure(IllegalStateException(mapServerError(response.error)))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            Result.failure(IllegalStateException("Error al consultar el servidor de pagos (HTTP ${e.code()})."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mapServerError(code: String?): String = when (code) {
        "MISSING_CRYPTO_PAY_TOKEN_ON_SERVER" -> "Falta configurar CRYPTO_PAY_API_TOKEN dentro de Cloudflare."
        "UNAUTHORIZED", "INVALID_FIREBASE_TOKEN" -> "Sesión no válida para el servidor de pagos. Vuelve a iniciar sesión."
        "INVOICE_USER_MISMATCH" -> "Esta factura pertenece a otro usuario."
        "INVOICE_NOT_FOUND" -> "No se encontró la factura en @CryptoBot."
        else -> "No se pudo procesar el pago (${code ?: "ERROR"})."
    }

    companion object {
        private const val PLACEHOLDER_URL = "MY_CRYPTO_PAY_BACKEND_URL"
        private const val DEFAULT_BACKEND_URL = "https://socialflow-pay.cr324667.workers.dev/"
    }
}
