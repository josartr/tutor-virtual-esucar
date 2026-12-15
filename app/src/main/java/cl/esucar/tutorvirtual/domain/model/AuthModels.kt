package cl.esucar.tutorvirtual.domain.model

import java.text.Normalizer
import java.util.Locale

enum class InstitutionType(val label: String) {
    ESUCAR("ESUCAR"),
    CARABINEROS("Carabineros de Chile")
}

enum class UserRole(
    val label: String,
    val privilegeSummary: String,
    val canApproveDeliverables: Boolean,
    val canManageFaqs: Boolean,
    val canManageUsers: Boolean,
    val defaultDomain: String
) {
    ESTUDIANTE(
        label = "Estudiante",
        privilegeSummary = "Gestiona avances, hitos propios y herramientas de estudio",
        canApproveDeliverables = false,
        canManageFaqs = false,
        canManageUsers = false,
        defaultDomain = "esucar.cl"
    ),
    TUTOR(
        label = "Profesor Tutor",
        privilegeSummary = "Evalúa y aprueba hitos académicos de trabajos de título",
        canApproveDeliverables = true,
        canManageFaqs = false,
        canManageUsers = false,
        defaultDomain = "carabineros.cl"
    ),
    COORDINADOR(
        label = "Coordinador",
        privilegeSummary = "Aprueba hitos y publica nuevas preguntas frecuentes (FAQ)",
        canApproveDeliverables = true,
        canManageFaqs = true,
        canManageUsers = false,
        defaultDomain = "esucar.cl"
    ),
    ADMINISTRADOR(
        label = "Administrador",
        privilegeSummary = "Acceso total: usuarios, roles, FAQs y aprobación de hitos",
        canApproveDeliverables = true,
        canManageFaqs = true,
        canManageUsers = true,
        defaultDomain = "carabineros.cl"
    );

    fun allowedDeliverableStatuses(): List<DeliverableStatus> =
        if (canApproveDeliverables) {
            DeliverableStatus.entries
        } else {
            listOf(DeliverableStatus.TODO, DeliverableStatus.IN_PROGRESS, DeliverableStatus.SUBMITTED)
        }

    companion object {
        fun fromStoredValue(raw: String?): UserRole = when (raw?.trim()?.uppercase(Locale.ROOT)) {
            "ESTUDIANTE" -> ESTUDIANTE
            "TUTOR", "FUNCIONARIO" -> TUTOR
            "COORDINADOR" -> COORDINADOR
            "ADMINISTRADOR" -> ADMINISTRADOR
            else -> ESTUDIANTE
        }
    }
}

data class UserProfile(
    val rank: String = "Alumno ESUCAR",
    val firstName: String = "",
    val firstLastName: String = "",
    val secondLastName: String = "",
    val fullName: String = buildFullName(firstName, firstLastName, secondLastName),
    val email: String = "",
    val researchTopic: String = "",
    val tutorName: String = "",
    val ssoProvider: String = "Correo Institucional",
    val institutionType: InstitutionType = InstitutionType.ESUCAR,
    val userRole: UserRole = UserRole.ESTUDIANTE,
    val isLoggedIn: Boolean = false
)

sealed interface AuthResult {
    data class Success(val profile: UserProfile) : AuthResult
    data object EmailAlreadyRegistered : AuthResult
    data object InvalidCredentials : AuthResult
    data object InvalidRegistration : AuthResult
    data object PersistenceError : AuthResult
}

sealed interface PasswordRecoveryResult {
    data object Success : PasswordRecoveryResult
    data object UserNotFound : PasswordRecoveryResult
    data object InvalidCode : PasswordRecoveryResult
    data object WeakPassword : PasswordRecoveryResult
    data object PersistenceError : PasswordRecoveryResult
}

const val INSTITUTIONAL_RECOVERY_CODE = "ESUCAR-2026"

val defaultRanks = listOf(
    "Alumno ESUCAR",
    "Cabo 2°",
    "Cabo 1°",
    "Sargento 2°",
    "Sargento 1°",
    "Suboficial",
    "Oficial Subalterno / Asesor"
)

val defaultEsucarTutors = listOf(
    "Prof. Dr. Nelson Soto V. (Metodología ESUCAR)",
    "Dra. Patricia Morales G. (Seguridad Pública)",
    "Coronel (R) Carlos Ibáñez M. (Gestión Policial)",
    "Mayor Jaime Fuentes R. (Prevención e Investigaciones)",
    "Prof. Francisco Araya T. (Derecho y Normativa Policial)",
    "Capitán Andrea Silva L. (Criminología Operacional)",
    "Prof. Marcela Reyes B. (Redacción Académica y APA)"
)

fun buildFullName(firstName: String, firstLastName: String, secondLastName: String): String =
    listOf(firstName.trim(), firstLastName.trim(), secondLastName.trim())
        .filter { it.isNotBlank() }
        .joinToString(" ")

fun institutionForEmail(email: String): InstitutionType? {
    val clean = email.trim().lowercase(Locale.ROOT)
    val parts = clean.split("@")
    if (parts.size != 2 || parts[0].isBlank()) return null
    return when (parts[1]) {
        "esucar.cl" -> InstitutionType.ESUCAR
        "carabineros.cl" -> InstitutionType.CARABINEROS
        else -> null
    }
}

fun isValidInstitutionalEmail(email: String): Boolean = institutionForEmail(email) != null

fun isEmailForInstitution(email: String, institutionType: InstitutionType): Boolean =
    institutionForEmail(email) == institutionType

fun resolveProfileRank(
    institutionType: InstitutionType,
    userRole: UserRole,
    selectedRank: String
): String = when (institutionType) {
    InstitutionType.CARABINEROS -> {
        val clean = selectedRank.trim()
        if (clean.isBlank() || clean == "Alumno ESUCAR" || clean == "Funcionario ESUCAR") {
            defaultRanks[1]
        } else {
            clean
        }
    }
    InstitutionType.ESUCAR -> when (userRole) {
        UserRole.ESTUDIANTE -> "Alumno ESUCAR"
        UserRole.TUTOR -> "Profesor Tutor ESUCAR"
        UserRole.COORDINADOR -> "Coordinador ESUCAR"
        UserRole.ADMINISTRADOR -> "Administrador ESUCAR"
    }
}

fun sanitizeEmailToken(input: String): String {
    val normalized = Normalizer.normalize(input.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
    return normalized
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .replace(Regex("[^a-z0-9]"), "")
}

fun generateInstitutionalEmail(
    firstName: String,
    firstLastName: String,
    secondLastName: String,
    userRole: UserRole
): String {
    val firstToken = firstName.trim()
        .split(Regex("\\s+"))
        .firstOrNull()
        ?.let(::sanitizeEmailToken)
        .orEmpty()
    val last1Token = firstLastName.trim()
        .split(Regex("\\s+"))
        .joinToString("", transform = ::sanitizeEmailToken)
    val last2Initial = secondLastName.trim()
        .split(Regex("\\s+"))
        .firstOrNull()
        ?.let(::sanitizeEmailToken)
        ?.firstOrNull()
        ?.toString()
        .orEmpty()

    val localParts = buildList {
        if (firstToken.isNotBlank()) add(firstToken)
        if (last1Token.isNotBlank()) add(last1Token)
        if (firstToken.isNotBlank() && last1Token.isNotBlank() && last2Initial.isNotBlank()) {
            add(last2Initial)
        }
    }
    if (localParts.isEmpty()) return ""
    return "${localParts.joinToString(".")}@${userRole.defaultDomain}"
}
