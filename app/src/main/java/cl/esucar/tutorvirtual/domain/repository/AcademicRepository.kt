package cl.esucar.tutorvirtual.domain.repository

import cl.esucar.tutorvirtual.domain.model.Deliverable
import cl.esucar.tutorvirtual.domain.model.Faq
import cl.esucar.tutorvirtual.domain.model.ProjectTopic
import cl.esucar.tutorvirtual.domain.model.StageEvidence

interface AcademicRepository {
    fun loadDeliverables(): List<Deliverable>
    fun saveDeliverables(items: List<Deliverable>)
    fun loadChecklist(): Map<String, Set<Int>>
    fun saveChecklist(checklist: Map<String, Set<Int>>)
    fun loadStageNotes(): Map<String, String>
    fun saveStageNote(stageId: String, note: String)
    fun loadProjectTopics(): List<ProjectTopic>
    fun addProjectTopic(topic: ProjectTopic)
    fun deleteProjectTopic(id: String)
    fun loadStageEvidences(): Map<String, StageEvidence> = emptyMap()
    fun saveStageEvidence(evidence: StageEvidence) {}
    fun loadFaqs(): List<Faq> = emptyList()
    fun addFaq(faq: Faq) {}
}
