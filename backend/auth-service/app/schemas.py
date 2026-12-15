from pydantic import BaseModel, Field

VALID_ROLES = {"ESTUDIANTE", "TUTOR", "COORDINADOR", "ADMINISTRADOR"}


class UserProfileResponse(BaseModel):
    email: str
    firstName: str
    firstLastName: str
    secondLastName: str
    fullName: str
    rank: str
    researchTopic: str
    tutorName: str
    ssoProvider: str
    institutionType: str
    userRole: str


class RegisterRequest(BaseModel):
    email: str
    password: str = Field(min_length=8)
    firstName: str = Field(min_length=2)
    firstLastName: str = Field(min_length=2)
    secondLastName: str = Field(min_length=2)
    fullName: str = ""
    rank: str = "Alumno ESUCAR"
    researchTopic: str = ""
    tutorName: str = ""
    ssoProvider: str = "Registro institucional"
    institutionType: str = "ESUCAR"
    userRole: str = "ESTUDIANTE"


class LoginRequest(BaseModel):
    email: str
    password: str


class RecoverPasswordRequest(BaseModel):
    email: str
    recoveryCode: str
    newPassword: str = Field(min_length=8)


class UpdateProfileRequest(BaseModel):
    firstName: str
    firstLastName: str
    secondLastName: str
    fullName: str
    rank: str
    researchTopic: str = ""
    tutorName: str = ""
    institutionType: str = "ESUCAR"
    userRole: str = "ESTUDIANTE"
