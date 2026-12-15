package cl.esucar.tutorvirtual.data.repository

import cl.esucar.tutorvirtual.data.remote.api.AcademicApiService
import cl.esucar.tutorvirtual.data.remote.api.AuthApiService
import cl.esucar.tutorvirtual.data.remote.dto.ChecklistUpdateDto
import cl.esucar.tutorvirtual.data.remote.dto.LoginRequestDto
import cl.esucar.tutorvirtual.data.remote.dto.RecoverPasswordRequestDto
import cl.esucar.tutorvirtual.data.remote.dto.RegisterRequestDto
import cl.esucar.tutorvirtual.data.remote.dto.StageNoteDto
import cl.esucar.tutorvirtual.data.remote.dto.UpdateProfileRequestDto
import cl.esucar.tutorvirtual.data.remote.dto.toDto
import cl.esucar.tutorvirtual.domain.model.AuthResult
import cl.esucar.tutorvirtual.domain.model.Deliverable
import cl.esucar.tutorvirtual.domain.model.Faq
import cl.esucar.tutorvirtual.domain.model.PasswordRecoveryResult
import cl.esucar.tutorvirtual.domain.model.ProjectTopic
import cl.esucar.tutorvirtual.domain.model.StageEvidence
import cl.esucar.tutorvirtual.domain.model.UserProfile
import cl.esucar.tutorvirtual.domain.model.UserRole
import cl.esucar.tutorvirtual.domain.repository.AcademicRepository
import cl.esucar.tutorvirtual.domain.repository.AuthRepository
import kotlinx.coroutines.flow.StateFlow

/**
 * Repositorio híbrido que integra los microservicios propios (Auth + Academic vía Retrofit)
 * con respaldo offline-first en SQLite local para garantizar continuidad operativa.
 */
class HybridTutorRepository(
    private val localAuth: AuthRepository,
    private val localAcademic: AcademicRepository,
    private val authApi: AuthApiService,
    private val academicApi: AcademicApiService
) : AuthRepository, AcademicRepository {

    override val currentProfile: StateFlow<UserProfile>
        get() = localAuth.currentProfile

    override fun loadUserProfile(): UserProfile = localAuth.loadUserProfile()

    override fun registerUser(profile: UserProfile, password: String): AuthResult {
        val localResult = localAuth.registerUser(profile, password)
        if (localResult is AuthResult.Success) {
            runCatching {
                authApi.register(
                    RegisterRequestDto(
                        email = localResult.profile.email,
                        password = password,
                        firstName = localResult.profile.firstName,
                        firstLastName = localResult.profile.firstLastName,
                        secondLastName = localResult.profile.secondLastName,
                        fullName = localResult.profile.fullName,
                        rank = localResult.profile.rank,
                        researchTopic = localResult.profile.researchTopic,
                        tutorName = localResult.profile.tutorName,
                        ssoProvider = localResult.profile.ssoProvider,
                        institutionType = localResult.profile.institutionType.name,
                        userRole = localResult.profile.userRole.name
                    )
                ).execute()
            }
        }
        return localResult
    }

    override fun login(emailInput: String, password: String): AuthResult {
        val remoteResponse = runCatching {
            authApi.login(LoginRequestDto(emailInput.trim(), password)).execute()
        }.getOrNull()

        if (remoteResponse != null && remoteResponse.isSuccessful) {
            val remoteProfile = remoteResponse.body()?.toDomain(isLoggedIn = true)
            if (remoteProfile != null) {
                // Sincroniza usuario en SQLite local si no existía aún
                val localAttempt = localAuth.login(emailInput, password)
                if (localAttempt !is AuthResult.Success) {
                    localAuth.registerUser(remoteProfile, password)
                } else {
                    localAuth.saveUserProfile(remoteProfile)
                }
                return AuthResult.Success(remoteProfile)
            }
        }
        return localAuth.login(emailInput, password)
    }

    override fun recoverPassword(
        emailInput: String,
        recoveryCode: String,
        newPassword: String
    ): PasswordRecoveryResult {
        val remoteResponse = runCatching {
            authApi.recoverPassword(
                RecoverPasswordRequestDto(
                    email = emailInput.trim(),
                    recoveryCode = recoveryCode.trim(),
                    newPassword = newPassword
                )
            ).execute()
        }.getOrNull()

        val localResult = localAuth.recoverPassword(emailInput, recoveryCode, newPassword)
        if (remoteResponse != null && remoteResponse.isSuccessful) {
            return PasswordRecoveryResult.Success
        }
        return localResult
    }

    override fun loginQuickSso(provider: String, role: UserRole): UserProfile =
        localAuth.loginQuickSso(provider, role)

    override fun saveUserProfile(profile: UserProfile) {
        localAuth.saveUserProfile(profile)
        runCatching {
            authApi.updateUser(
                email = profile.email,
                request = UpdateProfileRequestDto(
                    firstName = profile.firstName,
                    firstLastName = profile.firstLastName,
                    secondLastName = profile.secondLastName,
                    fullName = profile.fullName,
                    rank = profile.rank,
                    researchTopic = profile.researchTopic,
                    tutorName = profile.tutorName,
                    institutionType = profile.institutionType.name,
                    userRole = profile.userRole.name
                )
            ).execute()
        }
    }

    override fun listRegisteredUsers(): List<UserProfile> {
        val remoteUsers = runCatching {
            val response = authApi.listUsers().execute()
            if (response.isSuccessful) response.body()?.map { it.toDomain(isLoggedIn = false) } else null
        }.getOrNull()
        return remoteUsers?.takeIf { it.isNotEmpty() } ?: localAuth.listRegisteredUsers()
    }

    override fun updateUserRole(email: String, newRole: UserRole): Boolean {
        val localOk = localAuth.updateUserRole(email, newRole)
        val target = listRegisteredUsers().firstOrNull { it.email.equals(email, ignoreCase = true) }
        if (target != null) {
            runCatching {
                authApi.updateUser(
                    email = target.email,
                    request = UpdateProfileRequestDto(
                        firstName = target.firstName,
                        firstLastName = target.firstLastName,
                        secondLastName = target.secondLastName,
                        fullName = target.fullName,
                        rank = target.rank,
                        researchTopic = target.researchTopic,
                        tutorName = target.tutorName,
                        institutionType = target.institutionType.name,
                        userRole = newRole.name
                    )
                ).execute()
            }
        }
        return localOk
    }

    override fun clearSession() = localAuth.clearSession()

    // --- Academic CRUD (Remote Sync + Local SQLite Offline-First) ---

    override fun loadDeliverables(): List<Deliverable> {
        val remote = runCatching {
            val response = academicApi.getDeliverables().execute()
            if (response.isSuccessful) response.body()?.map { it.toDomain() } else null
        }.getOrNull()
        if (!remote.isNullOrEmpty()) {
            localAcademic.saveDeliverables(remote)
            return remote
        }
        return localAcademic.loadDeliverables()
    }

    override fun saveDeliverables(items: List<Deliverable>) {
        val previous = localAcademic.loadDeliverables()
        localAcademic.saveDeliverables(items)
        val removedIds = previous.map { it.id }.toSet() - items.map { it.id }.toSet()
        runCatching {
            removedIds.forEach { id -> academicApi.deleteDeliverable(id).execute() }
            items.forEach { item -> academicApi.upsertDeliverable(item.toDto()).execute() }
        }
    }

    override fun loadChecklist(): Map<String, Set<Int>> {
        val remote = runCatching {
            val response = academicApi.getChecklist().execute()
            if (response.isSuccessful) response.body()?.mapValues { it.value.toSet() } else null
        }.getOrNull()
        if (!remote.isNullOrEmpty()) {
            val merged = localAcademic.loadChecklist().toMutableMap()
            remote.forEach { (k, v) -> merged[k] = v }
            localAcademic.saveChecklist(merged)
            return merged
        }
        return localAcademic.loadChecklist()
    }

    override fun saveChecklist(checklist: Map<String, Set<Int>>) {
        localAcademic.saveChecklist(checklist)
        runCatching {
            checklist.forEach { (stageId, indices) ->
                academicApi.saveStageChecklist(stageId, ChecklistUpdateDto(indices.sorted())).execute()
            }
        }
    }

    override fun loadStageNotes(): Map<String, String> {
        val remote = runCatching {
            val response = academicApi.getStageNotes().execute()
            if (response.isSuccessful) response.body() else null
        }.getOrNull()
        if (!remote.isNullOrEmpty()) {
            remote.forEach { (stageId, note) -> localAcademic.saveStageNote(stageId, note) }
        }
        return localAcademic.loadStageNotes()
    }

    override fun saveStageNote(stageId: String, note: String) {
        localAcademic.saveStageNote(stageId, note)
        runCatching {
            academicApi.saveStageNote(stageId, StageNoteDto(note)).execute()
        }
    }

    override fun loadProjectTopics(): List<ProjectTopic> {
        val remote = runCatching {
            val response = academicApi.getTopics().execute()
            if (response.isSuccessful) response.body()?.map { it.toDomain() } else null
        }.getOrNull()
        if (!remote.isNullOrEmpty()) {
            remote.forEach { localAcademic.addProjectTopic(it) }
            return remote
        }
        return localAcademic.loadProjectTopics()
    }

    override fun addProjectTopic(topic: ProjectTopic) {
        localAcademic.addProjectTopic(topic)
        runCatching {
            academicApi.createTopic(topic.toDto()).execute()
        }
    }

    override fun deleteProjectTopic(id: String) {
        localAcademic.deleteProjectTopic(id)
        runCatching {
            academicApi.deleteTopic(id).execute()
        }
    }

    override fun loadStageEvidences(): Map<String, StageEvidence> =
        localAcademic.loadStageEvidences()

    override fun saveStageEvidence(evidence: StageEvidence) =
        localAcademic.saveStageEvidence(evidence)

    override fun loadFaqs(): List<Faq> {
        val remote = runCatching {
            val response = academicApi.getFaqs().execute()
            if (response.isSuccessful) response.body()?.map { it.toDomain() } else null
        }.getOrNull()
        val local = localAcademic.loadFaqs()
        return if (!remote.isNullOrEmpty()) (remote + local).distinctBy { it.question } else local
    }

    override fun addFaq(faq: Faq) {
        localAcademic.addFaq(faq)
        runCatching {
            academicApi.createFaq(faq.toDto()).execute()
        }
    }
}
