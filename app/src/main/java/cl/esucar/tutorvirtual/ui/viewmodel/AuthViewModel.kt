package cl.esucar.tutorvirtual.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.esucar.tutorvirtual.domain.model.AuthResult
import cl.esucar.tutorvirtual.domain.model.InstitutionType
import cl.esucar.tutorvirtual.domain.model.PasswordRecoveryResult
import cl.esucar.tutorvirtual.domain.model.UserProfile
import cl.esucar.tutorvirtual.domain.model.UserRole
import cl.esucar.tutorvirtual.domain.model.buildFullName
import cl.esucar.tutorvirtual.domain.model.generateInstitutionalEmail
import cl.esucar.tutorvirtual.domain.model.institutionForEmail
import cl.esucar.tutorvirtual.domain.model.resolveProfileRank
import cl.esucar.tutorvirtual.domain.repository.AuthRepository
import cl.esucar.tutorvirtual.ui.state.AuthScreenStatus
import cl.esucar.tutorvirtual.ui.state.AuthUiEvent
import cl.esucar.tutorvirtual.ui.state.AuthUiState
import cl.esucar.tutorvirtual.ui.state.PasswordRecoveryUiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val customScope: CoroutineScope? = null
) : ViewModel() {

    private val activeScope: CoroutineScope
        get() = customScope ?: viewModelScope

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AuthUiEvent>()
    val events: SharedFlow<AuthUiEvent> = _events.asSharedFlow()

    fun onModeChanged(registrationMode: Boolean) {
        _uiState.update { state ->
            val updated = state.copy(
                registrationMode = registrationMode,
                submitted = false,
                status = AuthScreenStatus.IDLE,
                feedbackMessage = null,
                feedbackIsError = false
            )
            if (registrationMode && updated.email.isBlank() &&
                (updated.firstName.isNotBlank() || updated.firstLastName.isNotBlank())
            ) {
                applyAutoEmail(updated, forceRegenerate = true)
            } else {
                updated
            }
        }
    }

    fun onUserRoleSelected(role: UserRole) {
        _uiState.update { state ->
            applyAutoEmail(state.copy(userRole = role), forceRegenerate = false)
        }
    }

    fun onRankSelected(rank: String) {
        _uiState.update { it.copy(rank = rank) }
    }

    fun onTutorSelected(tutor: String) {
        _uiState.update { it.copy(tutor = tutor) }
    }

    fun onFirstNameChanged(value: String) {
        _uiState.update { state ->
            applyAutoEmail(state.copy(firstName = value), forceRegenerate = false)
        }
    }

    fun onFirstLastNameChanged(value: String) {
        _uiState.update { state ->
            applyAutoEmail(state.copy(firstLastName = value), forceRegenerate = false)
        }
    }

    fun onSecondLastNameChanged(value: String) {
        _uiState.update { state ->
            applyAutoEmail(state.copy(secondLastName = value), forceRegenerate = false)
        }
    }

    fun onEmailChanged(value: String) {
        _uiState.update { state ->
            if (!state.registrationMode) {
                state.copy(email = value)
            } else {
                state.copy(
                    email = value,
                    emailAutoManaged = value.isBlank()
                )
            }
        }
    }

    fun onRegenerateEmail() {
        _uiState.update { state ->
            applyAutoEmail(state, forceRegenerate = true)
        }
    }

    fun onApplyDomainSuggestion(domain: String) {
        _uiState.update { state ->
            val localPart = state.email.trim().substringBefore("@").ifBlank { "nombre.apellido" }
            val nextEmail = "$localPart@$domain"
            if (state.registrationMode) {
                state.copy(
                    email = nextEmail,
                    emailAutoManaged = false
                )
            } else {
                state.copy(email = nextEmail)
            }
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(password = value) }
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.update { it.copy(confirmPassword = value) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onToggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(confirmPasswordVisible = !it.confirmPasswordVisible) }
    }

    fun onTopicChanged(value: String) {
        _uiState.update { it.copy(researchTopic = value) }
    }

    // --- Recuperación de contraseña ---

    fun openRecoveryDialog() {
        _uiState.update { state ->
            state.copy(
                recovery = PasswordRecoveryUiState(
                    isOpen = true,
                    email = state.email
                )
            )
        }
    }

    fun dismissRecoveryDialog() {
        _uiState.update { it.copy(recovery = it.recovery.copy(isOpen = false)) }
    }

    fun onRecoveryEmailChanged(value: String) {
        _uiState.update { it.copy(recovery = it.recovery.copy(email = value)) }
    }

    fun onRecoveryCodeChanged(value: String) {
        _uiState.update { it.copy(recovery = it.recovery.copy(recoveryCode = value)) }
    }

    fun onRecoveryNewPasswordChanged(value: String) {
        _uiState.update { it.copy(recovery = it.recovery.copy(newPassword = value)) }
    }

    fun onRecoveryConfirmPasswordChanged(value: String) {
        _uiState.update { it.copy(recovery = it.recovery.copy(confirmPassword = value)) }
    }

    fun submitPasswordRecovery() {
        val rec = _uiState.value.recovery.copy(
            submitted = true,
            feedbackMessage = null,
            feedbackIsError = false
        )
        _uiState.update { it.copy(recovery = rec) }

        if (!rec.validEmail || !rec.validCode || !rec.validNewPassword || !rec.passwordsMatch) {
            return
        }

        activeScope.launch {
            _uiState.update {
                it.copy(
                    status = AuthScreenStatus.LOADING,
                    loadingMessage = "Actualizando contraseña institucional..."
                )
            }
            val result = withContext(ioDispatcher) {
                runCatching {
                    authRepository.recoverPassword(rec.email, rec.recoveryCode, rec.newPassword)
                }.getOrElse { PasswordRecoveryResult.PersistenceError }
            }
            when (result) {
                PasswordRecoveryResult.Success -> {
                    val msg = "Contraseña actualizada correctamente. Ya puedes iniciar sesión."
                    _uiState.update {
                        it.copy(
                            status = AuthScreenStatus.IDLE,
                            email = rec.email.trim(),
                            password = "",
                            feedbackMessage = msg,
                            feedbackIsError = false,
                            recovery = PasswordRecoveryUiState(isOpen = false)
                        )
                    }
                    _events.emit(AuthUiEvent.ShowFeedback(msg, isError = false))
                }
                PasswordRecoveryResult.UserNotFound -> {
                    _uiState.update {
                        it.copy(
                            status = AuthScreenStatus.IDLE,
                            recovery = it.recovery.copy(
                                feedbackMessage = "No existe una cuenta registrada con ese correo.",
                                feedbackIsError = true
                            )
                        )
                    }
                }
                PasswordRecoveryResult.InvalidCode -> {
                    _uiState.update {
                        it.copy(
                            status = AuthScreenStatus.IDLE,
                            recovery = it.recovery.copy(
                                feedbackMessage = "Código institucional inválido (usa ESUCAR-2026).",
                                feedbackIsError = true
                            )
                        )
                    }
                }
                PasswordRecoveryResult.WeakPassword -> {
                    _uiState.update {
                        it.copy(
                            status = AuthScreenStatus.IDLE,
                            recovery = it.recovery.copy(
                                feedbackMessage = "La nueva contraseña debe tener al menos 8 caracteres.",
                                feedbackIsError = true
                            )
                        )
                    }
                }
                PasswordRecoveryResult.PersistenceError -> {
                    _uiState.update {
                        it.copy(
                            status = AuthScreenStatus.IDLE,
                            recovery = it.recovery.copy(
                                feedbackMessage = "Error al actualizar la contraseña. Intenta nuevamente.",
                                feedbackIsError = true
                            )
                        )
                    }
                }
            }
        }
    }

    fun onSubmit() {
        val current = _uiState.value
        _uiState.update {
            it.copy(
                submitted = true,
                feedbackMessage = null,
                feedbackIsError = false
            )
        }

        if (!current.validEmail || !current.validPassword) return

        if (!current.registrationMode) {
            performLogin(current.email, current.password)
            return
        }

        val resolvedInstitution = current.detectedInstitution ?: return
        if (!current.validFirstName ||
            !current.validFirstLastName ||
            !current.validSecondLastName ||
            !current.validTopic ||
            !current.validRank ||
            !current.passwordsMatch
        ) {
            return
        }

        performRegister(current, resolvedInstitution)
    }

    fun onQuickDemoLogin(
        role: UserRole = UserRole.ESTUDIANTE,
        provider: String = "SSO Institucional (Demo)"
    ) {
        activeScope.launch {
            _uiState.update {
                it.copy(
                    status = AuthScreenStatus.LOADING,
                    loadingMessage = "Preparando acceso como ${role.label}...",
                    feedbackMessage = null,
                    feedbackIsError = false
                )
            }
            val profile = withContext(ioDispatcher) {
                delay(120L)
                authRepository.loginQuickSso(provider, role)
            }
            _uiState.update { it.copy(status = AuthScreenStatus.SUCCESS) }
            _events.emit(AuthUiEvent.Authenticated(profile))
        }
    }

    fun clearSensitiveFieldsAfterLogout() {
        _uiState.value = AuthUiState()
    }

    private fun performLogin(email: String, password: String) {
        activeScope.launch {
            _uiState.update {
                it.copy(
                    status = AuthScreenStatus.LOADING,
                    loadingMessage = "Verificando credenciales...",
                    feedbackMessage = null,
                    feedbackIsError = false
                )
            }
            val result = withContext(ioDispatcher) {
                delay(120L)
                runCatching { authRepository.login(email, password) }
                    .getOrElse { AuthResult.PersistenceError }
            }
            handleAuthResult(result)
        }
    }

    private fun performRegister(state: AuthUiState, resolvedInstitution: InstitutionType) {
        val cleanFirst = state.firstName.trim()
        val cleanLast1 = state.firstLastName.trim()
        val cleanLast2 = state.secondLastName.trim()
        val profile = UserProfile(
            rank = resolveProfileRank(resolvedInstitution, state.userRole, state.rank),
            firstName = cleanFirst,
            firstLastName = cleanLast1,
            secondLastName = cleanLast2,
            fullName = buildFullName(cleanFirst, cleanLast1, cleanLast2),
            email = state.email.trim(),
            researchTopic = state.researchTopic.trim(),
            tutorName = state.tutor.trim(),
            ssoProvider = "Registro institucional",
            institutionType = resolvedInstitution,
            userRole = state.userRole,
            isLoggedIn = true
        )

        activeScope.launch {
            _uiState.update {
                it.copy(
                    status = AuthScreenStatus.LOADING,
                    loadingMessage = "Creando cuenta institucional...",
                    feedbackMessage = null,
                    feedbackIsError = false
                )
            }
            val result = withContext(ioDispatcher) {
                delay(120L)
                runCatching { authRepository.registerUser(profile, state.password) }
                    .getOrElse { AuthResult.PersistenceError }
            }
            handleAuthResult(result)
        }
    }

    private suspend fun handleAuthResult(result: AuthResult) {
        when (result) {
            is AuthResult.Success -> {
                _uiState.update {
                    it.copy(
                        status = AuthScreenStatus.SUCCESS,
                        password = "",
                        confirmPassword = "",
                        feedbackMessage = null,
                        feedbackIsError = false
                    )
                }
                _events.emit(AuthUiEvent.Authenticated(result.profile))
            }
            AuthResult.InvalidCredentials -> {
                val msg = "Correo o contraseña incorrectos."
                _uiState.update {
                    it.copy(
                        status = AuthScreenStatus.ERROR,
                        feedbackMessage = msg,
                        feedbackIsError = true
                    )
                }
                _events.emit(AuthUiEvent.ShowFeedback(msg, isError = true))
            }
            AuthResult.EmailAlreadyRegistered -> {
                val msg = "Este correo ya está registrado. Inicia sesión para continuar."
                _uiState.update {
                    it.copy(
                        status = AuthScreenStatus.ERROR,
                        feedbackMessage = msg,
                        feedbackIsError = true
                    )
                }
                _events.emit(AuthUiEvent.ShowFeedback(msg, isError = true))
            }
            AuthResult.InvalidRegistration -> {
                val msg = "Revisa los datos del registro."
                _uiState.update {
                    it.copy(
                        status = AuthScreenStatus.ERROR,
                        feedbackMessage = msg,
                        feedbackIsError = true
                    )
                }
                _events.emit(AuthUiEvent.ShowFeedback(msg, isError = true))
            }
            AuthResult.PersistenceError -> {
                val msg = "No fue posible acceder a la base de datos. Intenta nuevamente."
                _uiState.update {
                    it.copy(
                        status = AuthScreenStatus.ERROR,
                        feedbackMessage = msg,
                        feedbackIsError = true
                    )
                }
                _events.emit(AuthUiEvent.ShowFeedback(msg, isError = true))
            }
        }
    }

    private fun applyAutoEmail(state: AuthUiState, forceRegenerate: Boolean): AuthUiState {
        if (!state.registrationMode) return state
        return if (forceRegenerate || state.emailAutoManaged) {
            state.copy(
                emailAutoManaged = true,
                email = generateInstitutionalEmail(
                    state.firstName,
                    state.firstLastName,
                    state.secondLastName,
                    state.userRole
                )
            )
        } else {
            val localPart = state.email.trim().substringBefore("@")
            if (localPart.isNotBlank()) {
                state.copy(email = "$localPart@${state.userRole.defaultDomain}")
            } else {
                state
            }
        }
    }
}
