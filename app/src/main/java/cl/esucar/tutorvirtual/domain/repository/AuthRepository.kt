package cl.esucar.tutorvirtual.domain.repository

import cl.esucar.tutorvirtual.domain.model.AuthResult
import cl.esucar.tutorvirtual.domain.model.PasswordRecoveryResult
import cl.esucar.tutorvirtual.domain.model.UserProfile
import cl.esucar.tutorvirtual.domain.model.UserRole
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val currentProfile: StateFlow<UserProfile>
    fun loadUserProfile(): UserProfile
    fun registerUser(profile: UserProfile, password: String): AuthResult
    fun login(emailInput: String, password: String): AuthResult
    fun recoverPassword(emailInput: String, recoveryCode: String, newPassword: String): PasswordRecoveryResult
    fun loginQuickSso(provider: String, role: UserRole = UserRole.ESTUDIANTE): UserProfile
    fun saveUserProfile(profile: UserProfile)
    fun listRegisteredUsers(): List<UserProfile>
    fun updateUserRole(email: String, newRole: UserRole): Boolean
    fun clearSession()
}
