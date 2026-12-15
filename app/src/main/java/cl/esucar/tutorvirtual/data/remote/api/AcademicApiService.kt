package cl.esucar.tutorvirtual.data.remote.api

import cl.esucar.tutorvirtual.data.remote.dto.ChecklistUpdateDto
import cl.esucar.tutorvirtual.data.remote.dto.DeliverableDto
import cl.esucar.tutorvirtual.data.remote.dto.FaqDto
import cl.esucar.tutorvirtual.data.remote.dto.ProjectTopicDto
import cl.esucar.tutorvirtual.data.remote.dto.StageNoteDto
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface AcademicApiService {
    @GET("api/deliverables")
    fun getDeliverables(): Call<List<DeliverableDto>>

    @POST("api/deliverables")
    fun upsertDeliverable(@Body dto: DeliverableDto): Call<DeliverableDto>

    @DELETE("api/deliverables/{id}")
    fun deleteDeliverable(@Path("id") id: String): Call<Unit>

    @GET("api/topics")
    fun getTopics(): Call<List<ProjectTopicDto>>

    @POST("api/topics")
    fun createTopic(@Body dto: ProjectTopicDto): Call<ProjectTopicDto>

    @DELETE("api/topics/{id}")
    fun deleteTopic(@Path("id") id: String): Call<Unit>

    @GET("api/stages/notes")
    fun getStageNotes(): Call<Map<String, String>>

    @PUT("api/stages/{stageId}/notes")
    fun saveStageNote(@Path("stageId") stageId: String, @Body dto: StageNoteDto): Call<Map<String, String>>

    @GET("api/stages/checklist")
    fun getChecklist(): Call<Map<String, List<Int>>>

    @PUT("api/stages/{stageId}/checklist")
    fun saveStageChecklist(@Path("stageId") stageId: String, @Body dto: ChecklistUpdateDto): Call<Map<String, Any>>

    @GET("api/faqs")
    fun getFaqs(): Call<List<FaqDto>>

    @POST("api/faqs")
    fun createFaq(@Body dto: FaqDto): Call<FaqDto>
}
