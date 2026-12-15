package cl.esucar.tutorvirtual.data

import cl.esucar.tutorvirtual.data.remote.api.AcademicApiService
import cl.esucar.tutorvirtual.data.remote.api.AuthApiService
import cl.esucar.tutorvirtual.data.remote.api.ExternalResearchApiService
import cl.esucar.tutorvirtual.data.remote.dto.CrossrefAuthor
import cl.esucar.tutorvirtual.data.remote.dto.CrossrefDateParts
import cl.esucar.tutorvirtual.data.remote.dto.CrossrefItem
import cl.esucar.tutorvirtual.data.remote.dto.CrossrefMessage
import cl.esucar.tutorvirtual.data.remote.dto.CrossrefWorksResponse
import cl.esucar.tutorvirtual.data.remote.dto.DeliverableDto
import cl.esucar.tutorvirtual.data.remote.dto.FaqDto
import cl.esucar.tutorvirtual.data.remote.dto.ProjectTopicDto
import cl.esucar.tutorvirtual.data.remote.dto.UserProfileDto
import cl.esucar.tutorvirtual.data.repository.HybridTutorRepository
import cl.esucar.tutorvirtual.data.repository.RetrofitExternalResearchRepository
import cl.esucar.tutorvirtual.domain.model.AuthResult
import cl.esucar.tutorvirtual.domain.model.Deliverable
import cl.esucar.tutorvirtual.domain.model.DeliverableStatus
import cl.esucar.tutorvirtual.domain.model.Faq
import cl.esucar.tutorvirtual.domain.model.PasswordRecoveryResult
import cl.esucar.tutorvirtual.domain.model.ProjectTopic
import cl.esucar.tutorvirtual.domain.model.StageEvidence
import cl.esucar.tutorvirtual.domain.model.UserProfile
import cl.esucar.tutorvirtual.domain.model.UserRole
import cl.esucar.tutorvirtual.domain.repository.AcademicRepository
import cl.esucar.tutorvirtual.domain.repository.AuthRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Call
import retrofit2.Response

class RemoteAndHybridRepositoryTest {

    @Test
    fun `external research repository maps Crossref works and handles errors`() = runTest {
        val api = mockk<ExternalResearchApiService>()
        val repo = RetrofitExternalResearchRepository(api)

        assertTrue(repo.searchArticles("a").getOrThrow().isEmpty())

        coEvery { api.searchWorks("seguridad", 6) } returns CrossrefWorksResponse(
            status = "ok",
            message = CrossrefMessage(
                items = listOf(
                    CrossrefItem(
                        title = listOf("Prevención Policial Moderna"),
                        author = listOf(CrossrefAuthor("Nelson", "Soto")),
                        containerTitle = listOf("Revista ESUCAR"),
                        issued = CrossrefDateParts(listOf(listOf(2025))),
                        url = "https://doi.org/10.1000/test"
                    ),
                    CrossrefItem(title = listOf("   "))
                )
            )
        )

        val articles = repo.searchArticles("seguridad").getOrThrow()
        assertEquals(1, articles.size)
        assertEquals("Prevención Policial Moderna", articles.first().title)
        assertEquals("Soto, N.", articles.first().author)
        assertEquals("2025", articles.first().year)
        assertEquals("Revista ESUCAR", articles.first().source)

        coEvery { api.searchWorks("error", 6) } throws RuntimeException("Timeout")
        assertTrue(repo.searchArticles("error").isFailure)
    }

    @Test
    fun `hybrid repository syncs with microservices and falls back to local SQLite`() {
        val localAuth = mockk<AuthRepository>(relaxed = true)
        val localAcademic = mockk<AcademicRepository>(relaxed = true)
        val authApi = mockk<AuthApiService>(relaxed = true)
        val academicApi = mockk<AcademicApiService>(relaxed = true)

        val profile = UserProfile(
            firstName = "Matías",
            firstLastName = "Rojas",
            secondLastName = "Pinto",
            email = "matias.rojas@esucar.cl",
            userRole = UserRole.ESTUDIANTE,
            isLoggedIn = true
        )
        every { localAuth.currentProfile } returns MutableStateFlow(profile)
        every { localAuth.loadUserProfile() } returns profile
        every { localAuth.registerUser(profile, "Esucar2026!") } returns AuthResult.Success(profile)
        every { localAuth.login("matias.rojas@esucar.cl", "Esucar2026!") } returns AuthResult.Success(profile)
        every { localAuth.recoverPassword("matias.rojas@esucar.cl", "ESUCAR-2026", "Nueva2026!") } returns PasswordRecoveryResult.Success
        every { localAuth.updateUserRole("matias.rojas@esucar.cl", UserRole.TUTOR) } returns true
        every { localAuth.listRegisteredUsers() } returns listOf(profile)

        val remoteLoginCall = mockk<Call<UserProfileDto>>()
        every { remoteLoginCall.execute() } returns Response.success(
            UserProfileDto(email = profile.email, fullName = "Matías Rojas Pinto", userRole = "ESTUDIANTE")
        )
        every { authApi.login(any()) } returns remoteLoginCall

        val remoteUsersCall = mockk<Call<List<UserProfileDto>>>()
        every { remoteUsersCall.execute() } returns Response.success(
            listOf(UserProfileDto(email = profile.email, fullName = "Matías Rojas Pinto", userRole = "ESTUDIANTE"))
        )
        every { authApi.listUsers() } returns remoteUsersCall

        val remoteDelivCall = mockk<Call<List<DeliverableDto>>>()
        every { remoteDelivCall.execute() } returns Response.success(
            listOf(DeliverableDto("d1", "Hito Remoto", "2026-12-20", "IN_PROGRESS", "planteamiento"))
        )
        every { academicApi.getDeliverables() } returns remoteDelivCall

        val remoteTopicsCall = mockk<Call<List<ProjectTopicDto>>>()
        every { remoteTopicsCall.execute() } returns Response.success(
            listOf(ProjectTopicDto("t1", "Tema Remoto", "Hoy"))
        )
        every { academicApi.getTopics() } returns remoteTopicsCall

        val remoteFaqsCall = mockk<Call<List<FaqDto>>>()
        every { remoteFaqsCall.execute() } returns Response.success(
            listOf(FaqDto("¿Pregunta remota?", "Formato", "Respuesta"))
        )
        every { academicApi.getFaqs() } returns remoteFaqsCall
        every { localAcademic.loadFaqs() } returns emptyList()

        val hybrid = HybridTutorRepository(localAuth, localAcademic, authApi, academicApi)

        assertTrue(hybrid.registerUser(profile, "Esucar2026!") is AuthResult.Success)
        assertTrue(hybrid.login("matias.rojas@esucar.cl", "Esucar2026!") is AuthResult.Success)
        assertEquals(PasswordRecoveryResult.Success, hybrid.recoverPassword("matias.rojas@esucar.cl", "ESUCAR-2026", "Nueva2026!"))
        hybrid.saveUserProfile(profile)
        assertEquals(1, hybrid.listRegisteredUsers().size)
        assertTrue(hybrid.updateUserRole("matias.rojas@esucar.cl", UserRole.TUTOR))
        hybrid.clearSession()

        val deliverables = hybrid.loadDeliverables()
        assertEquals("Hito Remoto", deliverables.first().title)
        hybrid.saveDeliverables(listOf(Deliverable("d2", "Nuevo", "2026-12-25", DeliverableStatus.TODO, "marco")))
        hybrid.saveChecklist(mapOf("planteamiento" to setOf(0)))
        hybrid.saveStageNote("planteamiento", "Nota")
        assertEquals(1, hybrid.loadProjectTopics().size)
        hybrid.addProjectTopic(ProjectTopic("t2", "Tema 2", "Hoy"))
        hybrid.deleteProjectTopic("t2")
        hybrid.saveStageEvidence(StageEvidence("planteamiento", "/a.png", "doc.pdf"))
        assertEquals(1, hybrid.loadFaqs().size)
        hybrid.addFaq(Faq("¿Nueva?", "Estudio", "Respuesta"))

        verify { localAcademic.saveDeliverables(any()) }
        verify { localAuth.clearSession() }
    }
}
