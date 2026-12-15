package cl.esucar.tutorvirtual.domain.repository

import cl.esucar.tutorvirtual.domain.model.ExternalArticle

interface ExternalResearchRepository {
    suspend fun searchArticles(query: String): Result<List<ExternalArticle>>
}
