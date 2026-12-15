package cl.esucar.tutorvirtual.data.remote

import cl.esucar.tutorvirtual.BuildConfig
import cl.esucar.tutorvirtual.data.remote.api.AcademicApiService
import cl.esucar.tutorvirtual.data.remote.api.AuthApiService
import cl.esucar.tutorvirtual.data.remote.api.ExternalResearchApiService
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClientFactory {

    private fun buildClient(timeoutSeconds: Long): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        return OkHttpClient.Builder()
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    fun createAuthApi(baseUrl: String = BuildConfig.AUTH_SERVICE_BASE_URL): AuthApiService =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(buildClient(timeoutSeconds = 3))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AuthApiService::class.java)

    fun createAcademicApi(baseUrl: String = BuildConfig.ACADEMIC_SERVICE_BASE_URL): AcademicApiService =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(buildClient(timeoutSeconds = 3))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AcademicApiService::class.java)

    fun createExternalResearchApi(baseUrl: String = BuildConfig.EXTERNAL_API_BASE_URL): ExternalResearchApiService =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(buildClient(timeoutSeconds = 10))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ExternalResearchApiService::class.java)
}
