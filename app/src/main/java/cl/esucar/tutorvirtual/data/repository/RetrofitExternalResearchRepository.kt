package cl.esucar.tutorvirtual.data.repository

import cl.esucar.tutorvirtual.data.remote.api.ExternalResearchApiService
import cl.esucar.tutorvirtual.domain.model.ExternalArticle
import cl.esucar.tutorvirtual.domain.repository.ExternalResearchRepository

class RetrofitExternalResearchRepository(
    private val apiService: ExternalResearchApiService
) : ExternalResearchRepository {

    override suspend fun searchArticles(query: String): Result<List<ExternalArticle>> {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            return Result.success(emptyList())
        }
        return runCatching {
            val response = apiService.searchWorks(query = cleanQuery, rows = 6)
            response.message?.items
                .orEmpty()
                .mapNotNull { it.toExternalArticle() }
        }
    }
}
