from sqlalchemy import Column, Integer, String
from .database import Base


class UserEntity(Base):
    __tablename__ = "users"

    id = Column(Integer, primary_key=True, index=True)
    email = Column(String(160), unique=True, index=True, nullable=False)
    first_name = Column(String(100), nullable=False, default="")
    first_last_name = Column(String(100), nullable=False, default="")
    second_last_name = Column(String(100), nullable=False, default="")
    full_name = Column(String(255), nullable=False)
    rank = Column(String(100), nullable=False, default="Alumno ESUCAR")
    research_topic = Column(String(300), nullable=False, default="")
    tutor_name = Column(String(200), nullable=False, default="")
    sso_provider = Column(String(100), nullable=False, default="Correo Institucional")
    institution_type = Column(String(50), nullable=False, default="ESUCAR")
    user_role = Column(String(50), nullable=False, default="ESTUDIANTE")
    password_hash = Column(String(255), nullable=False)
    password_salt = Column(String(128), nullable=False)
