from sqlalchemy import Column, Integer, String, Text
from .database import Base


class DeliverableEntity(Base):
    __tablename__ = "deliverables"

    id = Column(String(80), primary_key=True, index=True)
    title = Column(String(200), nullable=False)
    due_date = Column(String(60), nullable=False)
    status = Column(String(40), nullable=False, default="TODO")
    stage_id = Column(String(60), nullable=False, default="planteamiento")


class ProjectTopicEntity(Base):
    __tablename__ = "project_topics"

    id = Column(String(80), primary_key=True, index=True)
    title = Column(String(300), nullable=False)
    created_at = Column(String(80), nullable=False)


class StageNoteEntity(Base):
    __tablename__ = "stage_notes"

    stage_id = Column(String(60), primary_key=True, index=True)
    note = Column(Text, nullable=False, default="")


class ChecklistItemEntity(Base):
    __tablename__ = "checklist_items"

    id = Column(Integer, primary_key=True, autoincrement=True)
    stage_id = Column(String(60), index=True, nullable=False)
    item_index = Column(Integer, nullable=False)


class FaqEntity(Base):
    __tablename__ = "faqs"

    id = Column(Integer, primary_key=True, autoincrement=True)
    question = Column(String(300), nullable=False)
    category = Column(String(80), nullable=False)
    answer = Column(Text, nullable=False)
