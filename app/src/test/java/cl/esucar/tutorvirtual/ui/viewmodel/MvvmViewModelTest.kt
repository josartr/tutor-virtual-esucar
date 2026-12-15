package cl.esucar.tutorvirtual.ui.viewmodel

import cl.esucar.tutorvirtual.domain.model.AuthResult
import cl.esucar.tutorvirtual.domain.model.Deliverable
import cl.esucar.tutorvirtual.domain.model.DeliverableStatus
import cl.esucar.tutorvirtual.domain.model.ExternalArticle
import cl.esucar.tutorvirtual.domain.model.Faq
import cl.esucar.tutorvirtual.domain.model.INSTITUTIONAL_RECOVERY_CODE
import cl.esucar.tutorvirtual.domain.model.PasswordRecoveryResult
import cl.esucar.tutorvirtual.domain.model.ProjectTopic
import cl.esucar.tutorvirtual.domain.model.RadioPlaybackState
import cl.esucar.tutorvirtual.domain.model.StageEvidence
import cl.esucar.tutorvirtual.domain.model.UserProfile
import cl.esucar.tutorvirtual.domain.model.UserRole
import cl.esucar.tutorvirtual.domain.model.demoDeliverables
import cl.esucar.tutorvirtual.domain.model.demoFaqs
import cl.esucar.tutorvirtual.domain.model.demoStages
import cl.esucar.tutorvirtual.domain.repository.AcademicRepository
import cl.esucar.tutorvirtual.domain.repository.AuthRepository
import cl.esucar.tutorvirtual.domain.repository.ExternalResearchRepository
import cl.esucar.tutorvirtual.domain.repository.RadioPlayerGateway
import cl.esucar.tutorvirtual.domain.usecase.CalculateProgressUseCase
import cl.esucar.tutorvirtual.ui.state.AuthScreenStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MvvmViewModelTest {

    private class FakeAuthRepository(
        initialRole: UserRole = UserRole.ADMINISTRADOR
    ) : AuthRepository {
        private val _profile = MutableStateFlow(
            UserProfile(
                firstName = "Marcos",
                firstLastName = "Soto",
                secondLastName = "Rojas",
                email = "marcos.soto@carabineros.cl",
                researchTopic = "Tema Inicial",
                userRole = initialRole,
                isLoggedIn = true
            )
        )
        val users = mutableListOf(_profile.value)
        var loginResultOverride: AuthResult? = null
        var registerResultOverride: AuthResult? = null
        var recoveryResultOverride: PasswordRecoveryResult? = null

        override val currentProfile: StateFlow<UserProfile> = _profile.asStateFlow()
        override fun loadUserProfile(): UserProfile = _profile.value
        override fun registerUser(profile: UserProfile, password: String): AuthResult =
            registerResultOverride ?: run {
                users.add(profile)
                _profile.value = profile
                AuthResult.Success(profile)
            }

        override fun login(emailInput: String, password: String): AuthResult =
            loginResultOverride ?: AuthResult.Success(_profile.value.copy(email = emailInput))

        override fun recoverPassword(emailInput: String, recoveryCode: String, newPassword: String): PasswordRecoveryResult =
            recoveryResultOverride ?: when {
                newPassword.length < 8 -> PasswordRecoveryResult.WeakPassword
                recoveryCode != INSTITUTIONAL_RECOVERY_CODE -> PasswordRecoveryResult.InvalidCode
                emailInput.contains("missing") -> PasswordRecoveryResult.UserNotFound
                else -> PasswordRecoveryResult.Success
            }

        override fun loginQuickSso(provider: String, role: UserRole): UserProfile {
            val updated = _profile.value.copy(userRole = role, ssoProvider = provider, isLoggedIn = true)
            _profile.value = updated
            return updated
        }

        override fun saveUserProfile(profile: UserProfile) { _profile.value = profile }
        override fun listRegisteredUsers(): List<UserProfile> = users.toList()
        override fun updateUserRole(email: String, newRole: UserRole): Boolean {
            val idx = users.indexOfFirst { it.email == email }
            if (idx >= 0) {
                users[idx] = users[idx].copy(userRole = newRole)
                return true
            }
            return false
        }

        override fun clearSession() { _profile.value = UserProfile(isLoggedIn = false) }
    }

    private class FakeAcademicRepository : AcademicRepository {
        private var deliverables = demoDeliverables
        private var checklist = demoStages.associate { it.id to emptySet<Int>() }
        private val notes = mutableMapOf<String, String>()
        private val topics = mutableListOf<ProjectTopic>()
        private val evidences = mutableMapOf<String, StageEvidence>()
        private val faqs = demoFaqs.toMutableList()

        override fun loadDeliverables(): List<Deliverable> = deliverables
        override fun saveDeliverables(items: List<Deliverable>) { deliverables = items }
        override fun loadChecklist(): Map<String, Set<Int>> = checklist
        override fun saveChecklist(checklist: Map<String, Set<Int>>) { this.checklist = checklist }
        override fun loadStageNotes(): Map<String, String> = notes
        override fun saveStageNote(stageId: String, note: String) { notes[stageId] = note }
        override fun loadProjectTopics(): List<ProjectTopic> = topics.toList()
        override fun addProjectTopic(topic: ProjectTopic) { topics.add(0, topic) }
        override fun deleteProjectTopic(id: String) { topics.removeAll { it.id == id } }
        override fun loadStageEvidences(): Map<String, StageEvidence> = evidences.toMap()
        override fun saveStageEvidence(evidence: StageEvidence) { evidences[evidence.stageId] = evidence }
        override fun loadFaqs(): List<Faq> = faqs.toList()
        override fun addFaq(faq: Faq) { faqs.add(0, faq) }
    }

    private class FakeRadioGateway : RadioPlayerGateway {
        private val _state = MutableStateFlow(RadioPlaybackState.STOPPED)
        override val radioState: StateFlow<RadioPlaybackState> = _state.asStateFlow()
        private val _error = MutableStateFlow<String?>(null)
        override val radioError: StateFlow<String?> = _error.asStateFlow()
        private val _volume = MutableStateFlow(0.85f)
        override val radioVolume: StateFlow<Float> = _volume.asStateFlow()

        override fun play() { _state.value = RadioPlaybackState.PLAYING }
        override fun pause() { _state.value = RadioPlaybackState.PAUSED }
        override fun resume() { _state.value = RadioPlaybackState.PLAYING }
        override fun stop() { _state.value = RadioPlaybackState.STOPPED }
        override fun setVolume(volume: Float) { _volume.value = volume.coerceIn(0f, 1f) }
        override fun release() {}
    }

    private class FakeExternalResearchRepository(
        var result: Result<List<ExternalArticle>> = Result.success(
            listOf(ExternalArticle("Seguridad Preventiva", "Soto, N.", "2025", "Revista Policial"))
        )
    ) : ExternalResearchRepository {
        override suspend fun searchArticles(query: String): Result<List<ExternalArticle>> = result
    }

    // --- AuthViewModel Tests ---

    @Test
    fun `auth viewModel generates institutional email automatically across roles and handles manual override`() {
        val dispatcher = StandardTestDispatcher()
        val vm = AuthViewModel(FakeAuthRepository(), dispatcher, TestScope(dispatcher))
        vm.onModeChanged(true)
        vm.onFirstNameChanged("Marcos")
        vm.onFirstLastNameChanged("Soto")
        vm.onSecondLastNameChanged("Rojas")
        assertEquals("marcos.soto.r@esucar.cl", vm.uiState.value.email)

        vm.onUserRoleSelected(UserRole.TUTOR)
        assertEquals("marcos.soto.r@carabineros.cl", vm.uiState.value.email)
        assertTrue(vm.uiState.value.isCarabinerosDomain)

        vm.onEmailChanged("custom@esucar.cl")
        assertTrue(vm.uiState.value.canRegenerateEmail)
        vm.onRegenerateEmail()
        assertEquals("marcos.soto.r@carabineros.cl", vm.uiState.value.email)

        vm.onApplyDomainSuggestion("esucar.cl")
        assertEquals("marcos.soto.r@esucar.cl", vm.uiState.value.email)

        vm.onRankSelected("Suboficial")
        vm.onTutorSelected("Prof. Dr. Nelson Soto V.")
        vm.onTogglePasswordVisibility()
        vm.onToggleConfirmPasswordVisibility()
        assertTrue(vm.uiState.value.passwordVisible)
        assertTrue(vm.uiState.value.confirmPasswordVisible)
    }

    @Test
    fun `auth viewModel handles login, registration, error branches and logout reset`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repo = FakeAuthRepository()
        val vm = AuthViewModel(repo, dispatcher, this)

        // Invalid login submit
        vm.onSubmit()
        assertTrue(vm.uiState.value.submitted)
        assertEquals(AuthScreenStatus.IDLE, vm.uiState.value.status)

        // Valid login -> InvalidCredentials
        repo.loginResultOverride = AuthResult.InvalidCredentials
        vm.onEmailChanged("alumno@esucar.cl")
        vm.onPasswordChanged("Esucar2026!")
        vm.onSubmit()
        advanceUntilIdle()
        assertEquals(AuthScreenStatus.ERROR, vm.uiState.value.status)
        assertTrue(vm.uiState.value.feedbackIsError)

        // Valid login -> Success
        repo.loginResultOverride = null
        vm.onSubmit()
        advanceUntilIdle()
        assertEquals(AuthScreenStatus.SUCCESS, vm.uiState.value.status)

        // Registration flow -> EmailAlreadyRegistered, InvalidRegistration, PersistenceError, Success
        vm.onModeChanged(true)
        vm.onFirstNameChanged("Ana")
        vm.onFirstLastNameChanged("Pérez")
        vm.onSecondLastNameChanged("Díaz")
        vm.onPasswordChanged("Esucar2026!")
        vm.onConfirmPasswordChanged("Esucar2026!")
        vm.onTopicChanged("Seguridad Comunitaria")

        for (errorResult in listOf(
            AuthResult.EmailAlreadyRegistered,
            AuthResult.InvalidRegistration,
            AuthResult.PersistenceError
        )) {
            repo.registerResultOverride = errorResult
            vm.onSubmit()
            advanceUntilIdle()
            assertEquals(AuthScreenStatus.ERROR, vm.uiState.value.status)
        }

        repo.registerResultOverride = null
        vm.onSubmit()
        advanceUntilIdle()
        assertEquals(AuthScreenStatus.SUCCESS, vm.uiState.value.status)

        // Quick demo login + clearSensitiveFieldsAfterLogout
        vm.onQuickDemoLogin(UserRole.COORDINADOR)
        advanceUntilIdle()
        assertEquals(AuthScreenStatus.SUCCESS, vm.uiState.value.status)

        vm.clearSensitiveFieldsAfterLogout()
        assertEquals("", vm.uiState.value.email)
    }

    @Test
    fun `auth viewModel handles password recovery validation and all result states`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repo = FakeAuthRepository()
        val vm = AuthViewModel(repo, dispatcher, this)

        vm.openRecoveryDialog()
        assertTrue(vm.uiState.value.recovery.isOpen)

        // Invalid fields prevent submit
        vm.submitPasswordRecovery()
        assertTrue(vm.uiState.value.recovery.submitted)

        vm.onRecoveryEmailChanged("alumno@esucar.cl")
        vm.onRecoveryCodeChanged("WRONG-CODE")
        vm.onRecoveryNewPasswordChanged("NuevaClave2026!")
        vm.onRecoveryConfirmPasswordChanged("NuevaClave2026!")
        vm.submitPasswordRecovery()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.recovery.feedbackIsError)

        // UserNotFound
        vm.onRecoveryEmailChanged("missing@esucar.cl")
        vm.onRecoveryCodeChanged(INSTITUTIONAL_RECOVERY_CODE)
        vm.submitPasswordRecovery()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.recovery.feedbackIsError)

        // Success
        vm.onRecoveryEmailChanged("alumno@esucar.cl")
        vm.submitPasswordRecovery()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.recovery.isOpen)
        assertFalse(vm.uiState.value.feedbackIsError)

        vm.openRecoveryDialog()
        vm.dismissRecoveryDialog()
        assertFalse(vm.uiState.value.recovery.isOpen)
    }

    // --- TutorMainViewModel Tests ---

    @Test
    fun `main viewModel manages checklist, notes, persisted evidences and topics`() = runTest(UnconfinedTestDispatcher()) {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val mainVm = TutorMainViewModel(
            authRepository = FakeAuthRepository(),
            academicRepository = FakeAcademicRepository(),
            radioPlayerGateway = FakeRadioGateway(),
            calculateProgressUseCase = CalculateProgressUseCase(),
            externalResearchRepository = FakeExternalResearchRepository(),
            ioDispatcher = dispatcher,
            customScope = backgroundScope
        )
        advanceUntilIdle()

        val before = mainVm.uiState.value.progressSummary.completedChecklistItems
        mainVm.setChecklistItem("planteamiento", 0, true)
        advanceUntilIdle()
        assertEquals(before + 1, mainVm.uiState.value.progressSummary.completedChecklistItems)

        mainVm.saveStageNote("planteamiento", "Consultar con tutor")
        advanceUntilIdle()
        assertEquals("Consultar con tutor", mainVm.uiState.value.stageNotes["planteamiento"])

        mainVm.onStagePhotoSaved("planteamiento", "/files/evidence_planteamiento.png")
        mainVm.onStageDocumentAttached("planteamiento", "avance1.pdf")
        advanceUntilIdle()
        assertEquals("/files/evidence_planteamiento.png", mainVm.uiState.value.stageEvidences["planteamiento"]?.photoPath)
        assertEquals("avance1.pdf", mainVm.uiState.value.stageEvidences["planteamiento"]?.documentName)

        mainVm.openAddTopicDialog()
        mainVm.onNewTopicTextChanged("Gestión Preventiva Urbana")
        mainVm.confirmAddTopic()
        advanceUntilIdle()
        assertTrue(mainVm.uiState.value.projectTopics.any { it.title == "Gestión Preventiva Urbana" })

        val added = mainVm.uiState.value.projectTopics.first { it.title == "Gestión Preventiva Urbana" }
        mainVm.requestDeleteTopic(added)
        mainVm.confirmDeleteTopic()
        advanceUntilIdle()
        assertFalse(mainVm.uiState.value.projectTopics.any { it.id == added.id })
    }

    @Test
    fun `main viewModel enforces role privileges on deliverables, FAQs and admin users`() = runTest(UnconfinedTestDispatcher()) {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        // Student role cannot approve deliverables, manage FAQs, or open admin users
        val studentVm = TutorMainViewModel(
            authRepository = FakeAuthRepository(UserRole.ESTUDIANTE),
            academicRepository = FakeAcademicRepository(),
            radioPlayerGateway = FakeRadioGateway(),
            calculateProgressUseCase = CalculateProgressUseCase(),
            ioDispatcher = dispatcher,
            customScope = backgroundScope
        )
        advanceUntilIdle()

        val firstId = studentVm.uiState.value.deliverables.first().id
        studentVm.updateDeliverableStatus(firstId, DeliverableStatus.APPROVED)
        assertFalse(studentVm.uiState.value.deliverables.first().status == DeliverableStatus.APPROVED)
        studentVm.openAddFaqDialog()
        assertFalse(studentVm.uiState.value.faqEditor.isOpen)
        studentVm.openAdminUsersDialog()
        assertFalse(studentVm.uiState.value.adminUsers.isOpen)

        // Admin role CAN approve deliverables, create/edit/delete deliverables, add FAQs, and manage users
        val adminVm = TutorMainViewModel(
            authRepository = FakeAuthRepository(UserRole.ADMINISTRADOR),
            academicRepository = FakeAcademicRepository(),
            radioPlayerGateway = FakeRadioGateway(),
            calculateProgressUseCase = CalculateProgressUseCase(),
            ioDispatcher = dispatcher,
            customScope = backgroundScope
        )
        advanceUntilIdle()

        adminVm.updateDeliverableStatus(firstId, DeliverableStatus.APPROVED)
        advanceUntilIdle()
        assertEquals(DeliverableStatus.APPROVED, adminVm.uiState.value.deliverables.first().status)

        // CRUD deliverable
        adminVm.openAddDeliverableDialog()
        adminVm.onDeliverableTitleChanged("Defensa Final")
        adminVm.onDeliverableDueDateChanged("2026-12-30")
        adminVm.confirmSaveDeliverable()
        advanceUntilIdle()
        val created = adminVm.uiState.value.deliverables.last()
        assertEquals("Defensa Final", created.title)

        adminVm.openEditDeliverableDialog(created)
        adminVm.onDeliverableTitleChanged("Defensa Final Editada")
        adminVm.confirmSaveDeliverable()
        advanceUntilIdle()
        assertEquals("Defensa Final Editada", adminVm.uiState.value.deliverables.last().title)

        adminVm.requestDeleteDeliverable(adminVm.uiState.value.deliverables.last())
        adminVm.confirmDeleteDeliverable()
        advanceUntilIdle()
        assertFalse(adminVm.uiState.value.deliverables.any { it.id == created.id })

        // Coordinator/Admin FAQ creation
        adminVm.openAddFaqDialog()
        adminVm.onFaqQuestionChanged("¿Cómo subir el APK firmado?")
        adminVm.onFaqEditorCategorySelected("Formato")
        adminVm.onFaqAnswerChanged("Se genera con assembleRelease y el archivo .jks.")
        adminVm.confirmAddFaq()
        advanceUntilIdle()
        assertTrue(adminVm.uiState.value.faq.allFaqs.any { it.question.contains("APK firmado") })

        // Admin users management
        adminVm.openAdminUsersDialog()
        advanceUntilIdle()
        assertTrue(adminVm.uiState.value.adminUsers.isOpen)
        adminVm.updateManagedUserRole("marcos.soto@carabineros.cl", UserRole.COORDINADOR)
        advanceUntilIdle()
        adminVm.dismissAdminUsersDialog()
        assertFalse(adminVm.uiState.value.adminUsers.isOpen)
    }

    @Test
    fun `main viewModel handles profile editor, pomodoro, APA, external API search and radio controls`() = runTest(UnconfinedTestDispatcher()) {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val externalRepo = FakeExternalResearchRepository()
        val mainVm = TutorMainViewModel(
            authRepository = FakeAuthRepository(),
            academicRepository = FakeAcademicRepository(),
            radioPlayerGateway = FakeRadioGateway(),
            calculateProgressUseCase = CalculateProgressUseCase(),
            externalResearchRepository = externalRepo,
            ioDispatcher = dispatcher,
            customScope = backgroundScope
        )
        advanceUntilIdle()

        // Profile edit
        mainVm.openProfileEditor()
        mainVm.onProfileRoleSelected(UserRole.TUTOR)
        mainVm.onProfileRankSelected("Suboficial")
        mainVm.onProfileFirstNameChanged("Marcos")
        mainVm.onProfileFirstLastNameChanged("Soto")
        mainVm.onProfileSecondLastNameChanged("Rojas")
        mainVm.onProfileEmailChanged("marcos.soto@carabineros.cl")
        mainVm.onProfileTutorSelected("Prof. Dr. Nelson Soto V.")
        mainVm.saveProfileChanges()
        advanceUntilIdle()
        assertFalse(mainVm.uiState.value.profileEditor.isOpen)
        assertEquals(UserRole.TUTOR, mainVm.uiState.value.userProfile.userRole)

        // Pomodoro
        mainVm.startPomodoro()
        advanceTimeBy(2100L)
        assertTrue(mainVm.uiState.value.pomodoro.secondsRemaining < 25 * 60)
        mainVm.pausePomodoro()
        assertFalse(mainVm.uiState.value.pomodoro.isRunning)
        mainVm.resetPomodoro()
        assertEquals(25 * 60, mainVm.uiState.value.pomodoro.secondsRemaining)

        // APA + External API search
        mainVm.onApaTypeSelected("Ley")
        mainVm.onApaAuthorChanged("Min. Defensa")
        mainVm.onApaYearChanged("1990")
        mainVm.onApaTitleChanged("18961")
        mainVm.onApaSourceChanged("BCN")
        assertTrue(mainVm.uiState.value.apaGenerator.generatedCitation.contains("18961"))

        mainVm.onExternalSearchQueryChanged("a")
        mainVm.searchExternalArticles()
        assertNotNull(mainVm.uiState.value.externalSearch.errorMessage)

        mainVm.onExternalSearchQueryChanged("seguridad")
        mainVm.searchExternalArticles()
        advanceUntilIdle()
        assertEquals(1, mainVm.uiState.value.externalSearch.articles.size)
        assertNull(mainVm.uiState.value.externalSearch.errorMessage)

        mainVm.applyExternalArticleToApa(mainVm.uiState.value.externalSearch.articles.first())
        assertEquals("Seguridad Preventiva", mainVm.uiState.value.apaGenerator.title)

        externalRepo.result = Result.failure(RuntimeException("Offline"))
        mainVm.searchExternalArticles()
        advanceUntilIdle()
        assertNotNull(mainVm.uiState.value.externalSearch.errorMessage)

        // Radio controls
        mainVm.playRadio()
        advanceUntilIdle()
        assertEquals(RadioPlaybackState.PLAYING, mainVm.uiState.value.radioState)
        mainVm.pauseRadio()
        advanceUntilIdle()
        assertEquals(RadioPlaybackState.PAUSED, mainVm.uiState.value.radioState)
        mainVm.resumeRadio()
        advanceUntilIdle()
        assertEquals(RadioPlaybackState.PLAYING, mainVm.uiState.value.radioState)
        mainVm.setRadioVolume(0.5f)
        advanceUntilIdle()
        assertEquals(0.5f, mainVm.uiState.value.radioVolume, 0.01f)
        mainVm.toggleRadioMute()
        advanceUntilIdle()
        assertEquals(0f, mainVm.uiState.value.radioVolume, 0.01f)
        mainVm.toggleRadioMute()
        advanceUntilIdle()
        assertEquals(0.5f, mainVm.uiState.value.radioVolume, 0.01f)
        mainVm.stopRadio()
        advanceUntilIdle()
        assertEquals(RadioPlaybackState.STOPPED, mainVm.uiState.value.radioState)

        // Logout
        mainVm.logoutUser()
        advanceUntilIdle()
        assertFalse(mainVm.uiState.value.userProfile.isLoggedIn)
    }
}
