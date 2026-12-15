from contextlib import asynccontextmanager
from fastapi import Depends, FastAPI, HTTPException, status
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy.orm import Session

from .database import Base, SessionLocal, engine, get_db
from .models import UserEntity
from .schemas import (
    LoginRequest,
    RecoverPasswordRequest,
    RegisterRequest,
    UpdateProfileRequest,
    UserProfileResponse,
    VALID_ROLES,
)
from .security import hash_password, new_salt, verify_password

RECOVERY_CODE_DEFAULT = "ESUCAR-2026"


def to_response(user: UserEntity) -> UserProfileResponse:
    return UserProfileResponse(
        email=user.email,
        firstName=user.first_name,
        firstLastName=user.first_last_name,
        secondLastName=user.second_last_name,
        fullName=user.full_name,
        rank=user.rank,
        researchTopic=user.research_topic,
        tutorName=user.tutor_name,
        ssoProvider=user.sso_provider,
        institutionType=user.institution_type,
        userRole=user.user_role,
    )


def seed_default_users(db: Session) -> None:
    if db.query(UserEntity).count() > 0:
        return
    defaults = [
        ("alumno.demo@esucar.cl", "Esucar2026!", "Matías", "Rojas", "Pinto", "Alumno ESUCAR", "ESUCAR", "ESTUDIANTE", "Prevención Situacional en Cuadrantes Urbanos", "Prof. Dr. Nelson Soto V. (Metodología ESUCAR)"),
        ("tutor.soto@carabineros.cl", "Esucar2026!", "Nelson", "Soto", "Valenzuela", "Suboficial", "CARABINEROS", "TUTOR", "Dirección Metodológica ESUCAR", "Prof. Dr. Nelson Soto V. (Metodología ESUCAR)"),
        ("coordinador.morales@esucar.cl", "Esucar2026!", "Patricia", "Morales", "Gómez", "Oficial Subalterno / Asesor", "ESUCAR", "COORDINADOR", "Gestión Académica de Titulación", "Dra. Patricia Morales G. (Seguridad Pública)"),
        ("admin.esucar@carabineros.cl", "Esucar2026!", "Carlos", "Ibáñez", "Méndez", "Oficial Subalterno / Asesor", "CARABINEROS", "ADMINISTRADOR", "Administración Plataforma Tutor Virtual", "Coronel (R) Carlos Ibáñez M. (Gestión Policial)"),
    ]
    for email, raw_pwd, fn, fln, sln, rank, inst, role, topic, tutor in defaults:
        salt = new_salt()
        db.add(
            UserEntity(
                email=email,
                first_name=fn,
                first_last_name=fln,
                second_last_name=sln,
                full_name=f"{fn} {fln} {sln}",
                rank=rank,
                research_topic=topic,
                tutor_name=tutor,
                sso_provider="Cuenta institucional",
                institution_type=inst,
                user_role=role,
                password_hash=hash_password(raw_pwd, salt),
                password_salt=salt,
            )
        )
    db.commit()


@asynccontextmanager
async def lifespan(_: FastAPI):
    Base.metadata.create_all(bind=engine)
    db = SessionLocal()
    try:
        seed_default_users(db)
    finally:
        db.close()
    yield


app = FastAPI(
    title="Tutor Virtual ESUCAR - Auth Microservice",
    version="2.0.0",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/health")
def health():
    return {"status": "ok", "service": "auth-service"}


@app.post("/api/auth/register", response_model=UserProfileResponse, status_code=status.HTTP_201_CREATED)
def register(payload: RegisterRequest, db: Session = Depends(get_db)):
    clean_email = payload.email.strip().lower()
    if not (clean_email.endswith("@esucar.cl") or clean_email.endswith("@carabineros.cl")):
        raise HTTPException(status_code=400, detail="Dominio de correo no institucional.")
    role = payload.userRole.upper()
    if role not in VALID_ROLES:
        raise HTTPException(status_code=400, detail="Rol de usuario inválido.")
    if db.query(UserEntity).filter(UserEntity.email == clean_email).first():
        raise HTTPException(status_code=409, detail="Este correo ya está registrado.")

    salt = new_salt()
    full_name = payload.fullName.strip() or f"{payload.firstName.strip()} {payload.firstLastName.strip()} {payload.secondLastName.strip()}"
    user = UserEntity(
        email=clean_email,
        first_name=payload.firstName.strip(),
        first_last_name=payload.firstLastName.strip(),
        second_last_name=payload.secondLastName.strip(),
        full_name=full_name,
        rank=payload.rank.strip() or "Alumno ESUCAR",
        research_topic=payload.researchTopic.strip(),
        tutor_name=payload.tutorName.strip(),
        sso_provider=payload.ssoProvider.strip() or "Registro institucional",
        institution_type="CARABINEROS" if clean_email.endswith("@carabineros.cl") else "ESUCAR",
        user_role=role,
        password_hash=hash_password(payload.password, salt),
        password_salt=salt,
    )
    db.add(user)
    db.commit()
    db.refresh(user)
    return to_response(user)


@app.post("/api/auth/login", response_model=UserProfileResponse)
def login(payload: LoginRequest, db: Session = Depends(get_db)):
    clean_email = payload.email.strip().lower()
    user = db.query(UserEntity).filter(UserEntity.email == clean_email).first()
    if not user or not verify_password(payload.password, user.password_salt, user.password_hash):
        raise HTTPException(status_code=401, detail="Correo o contraseña incorrectos.")
    return to_response(user)


@app.post("/api/auth/recover-password")
def recover_password(payload: RecoverPasswordRequest, db: Session = Depends(get_db)):
    clean_email = payload.email.strip().lower()
    user = db.query(UserEntity).filter(UserEntity.email == clean_email).first()
    if not user:
        raise HTTPException(status_code=404, detail="No existe una cuenta con ese correo institucional.")
    if payload.recoveryCode.strip().upper() != RECOVERY_CODE_DEFAULT:
        raise HTTPException(status_code=400, detail="Código de recuperación institucional inválido.")
    salt = new_salt()
    user.password_salt = salt
    user.password_hash = hash_password(payload.newPassword, salt)
    db.commit()
    return {"message": "Contraseña actualizada correctamente.", "email": clean_email}


@app.get("/api/users", response_model=list[UserProfileResponse])
def list_users(db: Session = Depends(get_db)):
    users = db.query(UserEntity).order_by(UserEntity.id.asc()).all()
    return [to_response(u) for u in users]


@app.put("/api/users/{email}", response_model=UserProfileResponse)
def update_user(email: str, payload: UpdateProfileRequest, db: Session = Depends(get_db)):
    clean_email = email.strip().lower()
    user = db.query(UserEntity).filter(UserEntity.email == clean_email).first()
    if not user:
        raise HTTPException(status_code=404, detail="Usuario no encontrado.")
    role = payload.userRole.upper()
    if role not in VALID_ROLES:
        raise HTTPException(status_code=400, detail="Rol inválido.")
    user.first_name = payload.firstName.strip()
    user.first_last_name = payload.firstLastName.strip()
    user.second_last_name = payload.secondLastName.strip()
    user.full_name = payload.fullName.strip()
    user.rank = payload.rank.strip()
    user.research_topic = payload.researchTopic.strip()
    user.tutor_name = payload.tutorName.strip()
    user.institution_type = payload.institutionType.strip()
    user.user_role = role
    db.commit()
    db.refresh(user)
    return to_response(user)


@app.delete("/api/users/{email}", status_code=status.HTTP_204_NO_CONTENT)
def delete_user(email: str, db: Session = Depends(get_db)):
    clean_email = email.strip().lower()
    user = db.query(UserEntity).filter(UserEntity.email == clean_email).first()
    if not user:
        raise HTTPException(status_code=404, detail="Usuario no encontrado.")
    db.delete(user)
    db.commit()
    return None
