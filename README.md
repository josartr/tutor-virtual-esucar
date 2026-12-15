<div align="center">

<img src="app/src/main/res/drawable-nodpi/institutional_header_logo.png" alt="Carabineros de Chile - ESUCAR" width="120" />

# 🛡️ Tutor Virtual ESUCAR 🇨🇱
### *Escuela de Suboficiales de Carabineros de Chile "SOM Fabriciano González Urzúa"*
**Plataforma Móvil Nativa MVVM + Microservicios para Acompañamiento Metodológico de Trabajos de Título**

![Android](https://img.shields.io/badge/Android-API%2026--35-1B5E3F?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-1B5E3F?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-1B5E3F?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![MVVM](https://img.shields.io/badge/Arquitectura-MVVM%20%2B%20Clean-1B5E3F?style=for-the-badge)
![Microservicios](https://img.shields.io/badge/Backend-FastAPI%20%2B%20PostgreSQL-1B5E3F?style=for-the-badge)
![Retrofit](https://img.shields.io/badge/Retrofit-API%20Externa%20Crossref-1B5E3F?style=for-the-badge)

---

### *"ORDEN Y PATRIA"*
</div>

---

## 👥 Integrantes del Equipo

- 👮 **José Arturo Torres** *(Arquitectura MVVM, Backend/Microservicios, Media3, Seguridad y Pruebas)*
- 👮 **Martín Hernández** *(Diseño UI Material 3, Pantallas, Formularios, Documentación y QA)*

---

## 📌 Descripción General

**Tutor Virtual ESUCAR** es una aplicación móvil nativa en **Kotlin y Jetpack Compose** construida bajo el patrón **MVVM (Model–View–ViewModel)** e integrada con **2 microservicios propios (FastAPI + PostgreSQL/SQLite)** y la **API externa pública Crossref vía Retrofit**.

La plataforma acompaña a los alumnos, profesores tutores, coordinadores y administradores de la **Escuela de Suboficiales de Carabineros de Chile (ESUCAR)** durante todo el ciclo del Trabajo de Título, combinando sincronización remota CRUD con respaldo local **offline-first en SQLite (v7)** cifrado con `PBKDF2WithHmacSHA256`.

---

## ✨ Funcionalidades Principales

### 🔐 1. Autenticación, 4 Roles con Privilegios y Recuperación de Contraseña
- **Inicio de sesión, Registro, Modificación de perfil y Recuperación de contraseña** (con código institucional `ESUCAR-2026` y hash `PBKDF2WithHmacSHA256` de 120.000 iteraciones).
- **4 Roles de usuario con privilegios diferenciados:**
  1. **Estudiante (`ESTUDIANTE`):** Gestiona su avance, checklist, notas, evidencias, hitos propios (sin poder aprobarlos), Pomodoro, APA 7 y buscador Crossref.
  2. **Profesor Tutor (`TUTOR`):** Además de los recursos académicos, **puede aprobar hitos** (`DeliverableStatus.APPROVED`).
  3. **Coordinador Académico (`COORDINADOR`):** Puede aprobar hitos y **publicar nuevas Preguntas Frecuentes (FAQ)**.
  4. **Administrador (`ADMINISTRADOR`):** Acceso total, incluyendo el **Panel de Administración de Usuarios y Roles**.
- **Formularios validados desde lógica (`AuthUiState` / `MainUiState`)** con mensajes de error e íconos visuales (`ErrorOutline` / `Error` / `CheckCircle`).

### 📱 2. Recursos Nativos Integrados con Permisos Seguros
1. **Cámara (`CAMERA`):** Captura de evidencias fotográficas por etapa en `StageDetailScreen`, guardadas en almacenamiento interno y persistidas en SQLite (`stage_evidences`).
2. **Notificaciones nativas (`POST_NOTIFICATIONS`):** Permiso runtime para Android 13+, recordatorios diarios con `WorkManager` (`DeadlineReminderWorker`) y notificación persistente multimedia (`MediaSessionService` + `ExoPlayer` para Radio Carabineros).
3. **Adicionales:** Selector de documentos del sistema (`OpenDocument` / SAF) y Portapapeles (`ClipboardManager`) para copiar citas APA 7.

### 🌐 3. Microservicios Propios y API Externa Pública (Retrofit)
- **Persistencia Local vs. Externa diferenciada:**
  - **Local (SQLite v7):** Caché offline-first, sesión activa, evidencias locales por etapa y respaldo inmediato sin conexión.
  - **Externa (Microservicios + PostgreSQL):** Fuente centralizada de usuarios, roles, hitos CRUD, temas de proyecto, bitácora, checklist y FAQs.
- **API Externa Pública (Crossref API vía Retrofit):** Buscador de literatura académica real en `StudyToolsScreen` que permite cargar autor, año, título y fuente directamente en el Generador de Citas APA 7 sin interferir con los datos locales ni los microservicios propios.

---

## 🌐 Endpoints Usados (Propios y Externos)

### Microservicio 1: `auth-service` (Puerto `8081` — Swagger en `http://localhost:8081/docs`)
| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `GET` | `/health` | Estado del microservicio |
| `POST` | `/api/auth/register` | Registro de usuario con rol y hash PBKDF2 |
| `POST` | `/api/auth/login` | Autenticación institucional |
| `POST` | `/api/auth/recover-password` | Recuperación de contraseña con código institucional |
| `GET` | `/api/users` | Listado de usuarios registrados (Rol Administrador) |
| `PUT` | `/api/users/{email}` | Actualización de perfil y cambio de rol |
| `DELETE` | `/api/users/{email}` | Eliminación de usuario |

### Microservicio 2: `academic-service` (Puerto `8082` — Swagger en `http://localhost:8082/docs`)
| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `GET` | `/health` | Estado del microservicio |
| `GET` / `POST` / `PUT` / `DELETE` | `/api/deliverables` y `/api/deliverables/{id}` | CRUD completo de hitos académicos |
| `PATCH` | `/api/deliverables/{id}/status` | Cambio de estado / aprobación de hito |
| `GET` / `POST` / `DELETE` | `/api/topics` y `/api/topics/{id}` | Registro inmutable de temas de proyecto |
| `GET` / `PUT` | `/api/stages/notes` y `/api/stages/{stageId}/notes` | Bitácora por etapa |
| `GET` / `PUT` | `/api/stages/checklist` y `/api/stages/{stageId}/checklist` | Checklist de avance por etapa |
| `GET` / `POST` | `/api/faqs` | Consulta y publicación de FAQs (Coordinador/Admin) |

### API Externa Pública (Retrofit)
| Servicio | Método | Endpoint | Uso en la App |
| :--- | :--- | :--- | :--- |
| **Crossref Academic Works API** | `GET` | `https://api.crossref.org/works?query={tema}&rows=6` | Buscador académico en `StudyToolsScreen` conectado al Generador APA 7 |

---

## 🛠️ Arquitectura MVVM y Estructura del Proyecto

```text
tutor-virtual-esucar/
├── app/src/main/java/cl/esucar/tutorvirtual/
│   ├── di/
│   │   └── AppContainer.kt                    # Inyección de dependencias (ViewModelProvider.Factory)
│   ├── domain/
│   │   ├── model/                             # AuthModels (4 roles + privilegios), AcademicModels
│   │   ├── repository/                        # Interfaces AuthRepository, AcademicRepository, ExternalResearchRepository
│   │   └── usecase/                           # CalculateProgressUseCase
│   ├── data/
│   │   ├── local/                             # TutorDatabaseHelper (SQLite v7), PasswordHasher (PBKDF2)
│   │   ├── remote/                            # RetrofitClientFactory, AuthApiService, AcademicApiService, ExternalResearchApiService, DTOs
│   │   ├── repository/                        # HybridTutorRepository (Retrofit + SQLite), SqliteTutorRepository, RetrofitExternalResearchRepository
│   │   ├── media/                             # Media3RadioGateway, RadioPlaybackService
│   │   └── worker/                            # DeadlineReminderWorker (WorkManager)
│   ├── ui/
│   │   ├── state/                             # AuthUiState, MainUiState (UDF inmutable)
│   │   ├── viewmodel/                         # AuthViewModel, TutorMainViewModel
│   │   ├── screens/                           # LoginScreen, DashboardScreen, GuideScreen, StudyToolsScreen, FaqScreen, DeliverablesScreen, NewsScreen
│   │   ├── components/                        # Dialogs, CommonComponents, BottomNavBar, MiniRadioBar, GlobalLoadingOverlay
│   │   └── theme/                             # InstitutionalTheme
│   ├── MainActivity.kt                        # NavHost + recolección lifecycle-aware de StateFlow/SharedFlow
│   └── TutorApplication.kt                    # Inicialización de AppContainer
├── app/src/test/java/cl/esucar/tutorvirtual/
│   ├── domain/                                # ProgressCalculatorTest, StudyToolsTest
│   ├── ui/viewmodel/                          # MvvmViewModelTest (JUnit + Coroutines Test)
│   └── data/                                  # RemoteAndHybridRepositoryTest (JUnit + MockK)
├── backend/
│   ├── docker-compose.yml                     # PostgreSQL 16 + auth-service (8081) + academic-service (8082)
│   ├── auth-service/                          # Microservicio FastAPI + SQLAlchemy (Usuarios, Roles, PBKDF2)
│   └── academic-service/                      # Microservicio FastAPI + SQLAlchemy (CRUD Hitos, Temas, Notas, FAQs)
├── keystore/
│   └── tutor-virtual-release.jks              # Keystore JKS para firma digital del APK
├── release/
│   └── TutorVirtualESUCAR-signed.apk          # APK Release firmado listo para instalación en dispositivo real
└── docs/
    ├── Presentacion_Tutor_Virtual_ESUCAR.pptx
    └── presentacion.html
```

---

## 📦 APK Firmado y Ubicación del Keystore `.jks`

- **APK Firmado (Release):** [`release/TutorVirtualESUCAR-signed.apk`](release/TutorVirtualESUCAR-signed.apk)
- **Archivo Keystore `.jks`:** [`keystore/tutor-virtual-release.jks`](keystore/tutor-virtual-release.jks)
- **Alias:** `tutorvirtual` *(configurado en `app/build.gradle.kts` en el bloque `signingConfigs.create("release")`)*

---

## 🚀 Instrucciones para Ejecutar el Proyecto

### 1. Levantar Microservicios y Base de Datos
**Opción A — Con Docker Compose (PostgreSQL 16 + Microservicios):**
```bash
cd backend
docker compose up --build
```
- `auth-service`: `http://localhost:8081/docs`
- `academic-service`: `http://localhost:8082/docs`

**Opción B — Ejecución local directa con Python 3.12 (SQLite automático):**
```bash
# Terminal 1 - Auth Service
cd backend/auth-service && pip install -r requirements.txt && uvicorn app.main:app --port 8081

# Terminal 2 - Academic Service
cd backend/academic-service && pip install -r requirements.txt && uvicorn app.main:app --port 8082
```

> **Credenciales demo precargadas (contraseña: `Esucar2026!`, código de recuperación: `ESUCAR-2026`):**
> - Estudiante: `alumno.demo@esucar.cl`
> - Profesor Tutor: `tutor.soto@carabineros.cl`
> - Coordinador: `coordinador.morales@esucar.cl`
> - Administrador: `admin.esucar@carabineros.cl`

### 2. Compilar App Móvil, Ejecutar Pruebas Unitarias y Generar APK Firmado
1. Abrir el proyecto en **Android Studio** con **JDK 21**.
2. Ejecutar pruebas unitarias y reporte de cobertura JaCoCo:
   ```bash
   ./gradlew testDebugUnitTest jacocoTestReport
   ```
   *(El reporte HTML de cobertura se genera en `app/build/reports/jacoco/jacocoTestReport/html/index.html`)*
3. Generar el APK Release firmado:
   ```bash
   ./gradlew :app:assembleRelease
   ```

---

## 🤝 Evidencia de Trabajo Colaborativo (GitHub y Trello)

- **Tablero de planificación Trello:** *(Agregar aquí el enlace público del tablero Trello del equipo antes de la entrega en AVA)*
- **Control de versiones en GitHub:** Trabajo organizado con Pull Requests, ramas por funcionalidad e historial de commits verificable mediante:
  ```bash
  git shortlog -sn --all
  ```

| Integrante | Responsabilidades principales |
| :--- | :--- |
| **José Arturo Torres** | Arquitectura MVVM + DI, Microservicios FastAPI/PostgreSQL, Retrofit (propio + Crossref), Media3 Radio, Seguridad PBKDF2, Pruebas unitarias (JUnit/MockK) y firma APK |
| **Martín Hernández** | Diseño UI Material 3 institucional, Pantallas y formularios, Validaciones visuales, Paleta anti-fatiga, Documentación y pruebas funcionales |

---

<div align="center">
<b>Escuela de Suboficiales de Carabineros de Chile (ESUCAR)</b><br/>
<i>"Formando a los Líderes Operacionales de la Función Policial"</i>
</div>
