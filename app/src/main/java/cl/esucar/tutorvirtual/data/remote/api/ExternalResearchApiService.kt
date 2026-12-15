package cl.esucar.tutorvirtual.data.remote.api

import cl.esucar.tutorvirtual.data.remote.dto.CrossrefWorksResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface ExternalResearchApiService {
    @GET("works")
    suspend fun searchWorks(
        @Query("query") query: String,
        @Query("rows") rows: Int = 6
    ): CrossrefWorksResponse
}
