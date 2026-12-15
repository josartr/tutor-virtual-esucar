package cl.esucar.tutorvirtual.domain

import cl.esucar.tutorvirtual.domain.model.DeliverableStatus
import cl.esucar.tutorvirtual.domain.model.DeliverableUrgency
import cl.esucar.tutorvirtual.domain.model.InstitutionType
import cl.esucar.tutorvirtual.domain.model.UserProfile
import cl.esucar.tutorvirtual.domain.model.UserRole
import cl.esucar.tutorvirtual.domain.model.calculateUrgency
import cl.esucar.tutorvirtual.domain.model.defaultEsucarTutors
import cl.esucar.tutorvirtual.domain.model.defaultRanks
import cl.esucar.tutorvirtual.domain.model.generateApaCitation
import cl.esucar.tutorvirtual.domain.model.generateInstitutionalEmail
import cl.esucar.tutorvirtual.domain.model.institutionForEmail
import cl.esucar.tutorvirtual.domain.model.isEmailForInstitution
import cl.esucar.tutorvirtual.domain.model.isValidInstitutionalEmail
import cl.esucar.tutorvirtual.domain.model.resolveProfileRank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class StudyToolsTest {

    @Test
    fun `user profile defaults to not logged in`() {
        val defaultProfile = UserProfile()
        assertEquals("Alumno ESUCAR", defaultProfile.rank)
        assertEquals("", defaultProfile.fullName)
        assertEquals(false, defaultProfile.isLoggedIn)
        assertEquals(UserRole.ESTUDIANTE, defaultProfile.userRole)
    }

    @Test
    fun `four user roles enforce differentiated privileges`() {
        assertEquals(4, UserRole.entries.size)

        assertFalse(UserRole.ESTUDIANTE.canApproveDeliverables)
        assertFalse(UserRole.ESTUDIANTE.canManageFaqs)
        assertFalse(UserRole.ESTUDIANTE.canManageUsers)
        assertFalse(UserRole.ESTUDIANTE.allowedDeliverableStatuses().contains(DeliverableStatus.APPROVED))

        assertTrue(UserRole.TUTOR.canApproveDeliverables)
        assertFalse(UserRole.TUTOR.canManageFaqs)
        assertFalse(UserRole.TUTOR.canManageUsers)
        assertTrue(UserRole.TUTOR.allowedDeliverableStatuses().contains(DeliverableStatus.APPROVED))

        assertTrue(UserRole.COORDINADOR.canApproveDeliverables)
        assertTrue(UserRole.COORDINADOR.canManageFaqs)
        assertFalse(UserRole.COORDINADOR.canManageUsers)

        assertTrue(UserRole.ADMINISTRADOR.canApproveDeliverables)
        assertTrue(UserRole.ADMINISTRADOR.canManageFaqs)
        assertTrue(UserRole.ADMINISTRADOR.canManageUsers)

        assertEquals(UserRole.TUTOR, UserRole.fromStoredValue("FUNCIONARIO"))
        assertEquals(UserRole.COORDINADOR, UserRole.fromStoredValue("coordinador"))
        assertEquals(UserRole.ADMINISTRADOR, UserRole.fromStoredValue("ADMINISTRADOR"))
        assertEquals(UserRole.ESTUDIANTE, UserRole.fromStoredValue("desconocido"))
    }

    @Test
    fun `default esucar tutors list has exactly 7 official tutors`() {
        assertEquals(7, defaultEsucarTutors.size)
        assertTrue(defaultEsucarTutors.any { it.contains("Nelson Soto") })
    }

    @Test
    fun `isValidInstitutionalEmail accepts institutional domains`() {
        assertTrue(isValidInstitutionalEmail("suboficial.soto@carabineros.cl"))
        assertTrue(isValidInstitutionalEmail("alumno.perez@esucar.cl"))
        assertTrue(isValidInstitutionalEmail("contacto@carabineros.cl"))
        assertFalse(isValidInstitutionalEmail("sin_arroba_ni_punto"))
        assertFalse(isValidInstitutionalEmail("usuario@otra-institucion.cl"))
        assertFalse(isValidInstitutionalEmail("usuario@esucar.cl.ejemplo.com"))
        assertEquals(InstitutionType.ESUCAR, institutionForEmail("alumno@esucar.cl"))
        assertEquals(InstitutionType.CARABINEROS, institutionForEmail("FUNCIONARIO@CARABINEROS.CL"))
        assertEquals(null, institutionForEmail("usuario@gmail.com"))
        assertTrue(isEmailForInstitution("alumno@esucar.cl", InstitutionType.ESUCAR))
        assertTrue(isEmailForInstitution("funcionario@carabineros.cl", InstitutionType.CARABINEROS))
        assertFalse(isEmailForInstitution("alumno@esucar.cl", InstitutionType.CARABINEROS))
    }

    @Test
    fun `resolveProfileRank respects domain and all 4 roles`() {
        assertEquals("Alumno ESUCAR", resolveProfileRank(InstitutionType.ESUCAR, UserRole.ESTUDIANTE, "Sargento 1°"))
        assertEquals("Profesor Tutor ESUCAR", resolveProfileRank(InstitutionType.ESUCAR, UserRole.TUTOR, ""))
        assertEquals("Coordinador ESUCAR", resolveProfileRank(InstitutionType.ESUCAR, UserRole.COORDINADOR, ""))
        assertEquals("Administrador ESUCAR", resolveProfileRank(InstitutionType.ESUCAR, UserRole.ADMINISTRADOR, ""))
        assertEquals("Sargento 2°", resolveProfileRank(InstitutionType.CARABINEROS, UserRole.TUTOR, "Sargento 2°"))
        assertEquals(defaultRanks[1], resolveProfileRank(InstitutionType.CARABINEROS, UserRole.ESTUDIANTE, "Alumno ESUCAR"))
    }

    @Test
    fun `generateInstitutionalEmail normalizes names and assigns domain by role`() {
        assertEquals(
            "maria.oconnor.n@esucar.cl",
            generateInstitutionalEmail("María José", "O'Connor", "Núñez", UserRole.ESTUDIANTE)
        )
        assertEquals(
            "marcos.soto.r@carabineros.cl",
            generateInstitutionalEmail("Marcos", "Soto", "Rojas", UserRole.TUTOR)
        )
        assertEquals(
            "patricia.morales.g@esucar.cl",
            generateInstitutionalEmail("Patricia", "Morales", "Gómez", UserRole.COORDINADOR)
        )
        assertEquals(
            "carlos.ibanez.m@carabineros.cl",
            generateInstitutionalEmail("Carlos", "Ibáñez", "Méndez", UserRole.ADMINISTRADOR)
        )
        assertEquals(
            "juan.delacruz@esucar.cl",
            generateInstitutionalEmail("Juan", "De La Cruz", "", UserRole.ESTUDIANTE)
        )
        assertEquals("", generateInstitutionalEmail("   ", "", "", UserRole.ESTUDIANTE))
    }

    @Test
    fun `apa citation generator formats ley, reglamento, libro and defaults`() {
        val ley = generateApaCitation("Ley", "Ministerio de Defensa Nacional", "1990", "18961 Orgánica", "BCN")
        assertTrue(ley.contains("Ley 18961"))

        val reglamento = generateApaCitation("Reglamento", "", "2018", "Disciplina de Carabineros", "11")
        assertTrue(reglamento.contains("Reglamento de Disciplina de Carabineros, N° 11"))

        val libro = generateApaCitation("Libro", "Hernández, R.", "2018", "Metodología", "McGraw-Hill")
        assertEquals("Hernández, R.. (2018). Metodología. McGraw-Hill.", libro)

        val fallback = generateApaCitation("Otro", "", "", "", "")
        assertTrue(fallback.contains("Carabineros de Chile"))
        assertTrue(fallback.contains("(s. f.)"))
    }

    @Test
    fun `calculate urgency covers expired, urgent, upcoming, normal and invalid dates`() {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        fun daysFromNow(days: Int): String = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, days) }.let { fmt.format(it.time) }

        assertEquals(DeliverableUrgency.EXPIRED, calculateUrgency("2020-01-01"))
        assertEquals(DeliverableUrgency.URGENT, calculateUrgency(daysFromNow(2)))
        assertEquals(DeliverableUrgency.UPCOMING, calculateUrgency(daysFromNow(5)))
        assertEquals(DeliverableUrgency.NORMAL, calculateUrgency(daysFromNow(20)))
        assertEquals(DeliverableUrgency.NORMAL, calculateUrgency("fecha-invalida"))
    }
}
