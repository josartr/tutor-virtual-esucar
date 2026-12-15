package cl.esucar.tutorvirtual.data.remote.dto

import cl.esucar.tutorvirtual.domain.model.Deliverable
import cl.esucar.tutorvirtual.domain.model.DeliverableStatus
import cl.esucar.tutorvirtual.domain.model.ExternalArticle
import cl.esucar.tutorvirtual.domain.model.Faq
import cl.esucar.tutorvirtual.domain.model.InstitutionType
import cl.esucar.tutorvirtual.domain.model.ProjectTopic
import cl.esucar.tutorvirtual.domain.model.UserProfile
import cl.esucar.tutorvirtual.domain.model.UserRole
import com.google.gson.annotations.SerializedName

// --- Auth Microservice DTOs ---

data class RegisterRequestDto(
    val email: String,
    val password: String,
    val firstName: String,
    val firstLastName: String,
    val secondLastName: String,
    val fullName: String,
    val rank: String,
    val researchTopic: String,
    val tutorName: String,
    val ssoProvider: String,
    val institutionType: String,
    val userRole: String
)

data class LoginRequestDto(
    val email: String,
    val password: String
)

data class RecoverPasswordRequestDto(
    val email: String,
    val recoveryCode: String,
    val newPassword: String
)

data class UpdateProfileRequestDto(
    val firstName: String,
    val firstLastName: String,
    val secondLastName: String,
    val fullName: String,
    val rank: String,
    val researchTopic: String,
    val tutorName: String,
    val institutionType: String,
    val userRole: String
)

data class UserProfileDto(
    val email: String = "",
    val firstName: String = "",
    val firstLastName: String = "",
    val secondLastName: String = "",
    val fullName: String = "",
    val rank: String = "Alumno ESUCAR",
    val researchTopic: String = "",
    val tutorName: String = "",
    val ssoProvider: String = "Correo Institucional",
    val institutionType: String = "ESUCAR",
    val userRole: String = "ESTUDIANTE"
) {
    fun toDomain(isLoggedIn: Boolean = true): UserProfile = UserProfile(
        rank = rank,
        firstName = firstName,
        firstLastName = firstLastName,
        secondLastName = secondLastName,
        fullName = fullName,
        email = email,
        researchTopic = researchTopic,
        tutorName = tutorName,
        ssoProvider = ssoProvider,
        institutionType = runCatching { InstitutionType.valueOf(institutionType) }
            .getOrDefault(InstitutionType.ESUCAR),
        userRole = UserRole.fromStoredValue(userRole),
        isLoggedIn = isLoggedIn
    )
}

// --- Academic Microservice DTOs ---

data class DeliverableDto(
    val id: String,
    val title: String,
    val dueDate: String,
    val status: String,
    val stageId: String
) {
    fun toDomain(): Deliverable = Deliverable(
        id = id,
        title = title,
        dueDate = dueDate,
        status = runCatching { DeliverableStatus.valueOf(status) }.getOrDefault(DeliverableStatus.TODO),
        stageId = stageId
    )
}

fun Deliverable.toDto(): DeliverableDto = DeliverableDto(
    id = id,
    title = title,
    dueDate = dueDate,
    status = status.name,
    stageId = stageId
)

data class DeliverableStatusDto(val status: String)

data class ProjectTopicDto(
    val id: String,
    val title: String,
    val createdAt: String
) {
    fun toDomain(): ProjectTopic = ProjectTopic(id = id, title = title, createdAt = createdAt)
}

fun ProjectTopic.toDto(): ProjectTopicDto = ProjectTopicDto(id = id, title = title, createdAt = createdAt)

data class StageNoteDto(val note: String)

data class ChecklistUpdateDto(val completedIndices: List<Int>)

data class FaqDto(
    val question: String,
    val category: String,
    val answer: String
) {
    fun toDomain(): Faq = Faq(question = question, category = category, answer = answer)
}

fun Faq.toDto(): FaqDto = FaqDto(question = question, category = category, answer = answer)

// --- External Public API DTOs (Crossref Academic Works API) ---

data class CrossrefWorksResponse(
    val status: String? = null,
    val message: CrossrefMessage? = null
)

data class CrossrefMessage(
    val items: List<CrossrefItem>? = emptyList()
)

data class CrossrefItem(
    val title: List<String>? = null,
    val author: List<CrossrefAuthor>? = null,
    @SerializedName("container-title")
    val containerTitle: List<String>? = null,
    val publisher: String? = null,
    val issued: CrossrefDateParts? = null,
    @SerializedName("URL")
    val url: String? = null
) {
    fun toExternalArticle(): ExternalArticle? {
        val cleanTitle = title?.firstOrNull()?.trim().orEmpty()
        if (cleanTitle.isBlank()) return null

        val cleanAuthor = author
            ?.take(2)
            ?.mapNotNull { a ->
                val family = a.family?.trim().orEmpty()
                val givenInitial = a.given?.trim()?.firstOrNull()?.let { "$it." }.orEmpty()
                when {
                    family.isNotBlank() && givenInitial.isNotBlank() -> "$family, $givenInitial"
                    family.isNotBlank() -> family
                    else -> null
                }
            }
            ?.joinToString(" & ")
            .orEmpty()
            .ifBlank { publisher?.trim().orEmpty().ifBlank { "Autor institucional" } }

        val year = issued?.dateParts?.firstOrNull()?.firstOrNull()?.toString() ?: "s. f."
        val source = containerTitle?.firstOrNull()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: publisher?.trim()?.takeIf { it.isNotBlank() }
            ?: "Crossref Repository"

        return ExternalArticle(
            title = cleanTitle,
            author = cleanAuthor,
            year = year,
            source = source,
            doiUrl = url.orEmpty()
        )
    }
}

data class CrossrefAuthor(
    val given: String? = null,
    val family: String? = null
)

data class CrossrefDateParts(
    @SerializedName("date-parts")
    val dateParts: List<List<Int>>? = null
)
