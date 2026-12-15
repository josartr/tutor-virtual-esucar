package cl.esucar.tutorvirtual.data.remote.api

import cl.esucar.tutorvirtual.data.remote.dto.LoginRequestDto
import cl.esucar.tutorvirtual.data.remote.dto.RecoverPasswordRequestDto
import cl.esucar.tutorvirtual.data.remote.dto.RegisterRequestDto
import cl.esucar.tutorvirtual.data.remote.dto.UpdateProfileRequestDto
import cl.esucar.tutorvirtual.data.remote.dto.UserProfileDto
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface AuthApiService {
    @POST("api/auth/register")
    fun register(@Body request: RegisterRequestDto): Call<UserProfileDto>

    @POST("api/auth/login")
    fun login(@Body request: LoginRequestDto): Call<UserProfileDto>

    @POST("api/auth/recover-password")
    fun recoverPassword(@Body request: RecoverPasswordRequestDto): Call<Map<String, String>>

    @GET("api/users")
    fun listUsers(): Call<List<UserProfileDto>>

    @PUT("api/users/{email}")
    fun updateUser(@Path("email") email: String, @Body request: UpdateProfileRequestDto): Call<UserProfileDto>
}
