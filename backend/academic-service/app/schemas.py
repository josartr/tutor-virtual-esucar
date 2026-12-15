from pydantic import BaseModel, Field

VALID_STATUSES = {"TODO", "IN_PROGRESS", "SUBMITTED", "APPROVED"}


class DeliverableDto(BaseModel):
    id: str
    title: str = Field(min_length=3)
    dueDate: str = Field(min_length=4)
    status: str = "TODO"
    stageId: str = "planteamiento"


class DeliverableStatusUpdate(BaseModel):
    status: str


class ProjectTopicDto(BaseModel):
    id: str
    title: str = Field(min_length=4)
    createdAt: str


class StageNoteUpdate(BaseModel):
    note: str = ""


class ChecklistUpdate(BaseModel):
    completedIndices: list[int]


class FaqDto(BaseModel):
    question: str = Field(min_length=5)
    category: str = Field(min_length=2)
    answer: str = Field(min_length=5)
