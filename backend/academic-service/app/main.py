from contextlib import asynccontextmanager
from fastapi import Depends, FastAPI, HTTPException, status
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy.orm import Session

from .database import Base, SessionLocal, engine, get_db
from .models import (
    ChecklistItemEntity,
    DeliverableEntity,
    FaqEntity,
    ProjectTopicEntity,
    StageNoteEntity,
)
from .schemas import (
    ChecklistUpdate,
    DeliverableDto,
    DeliverableStatusUpdate,
    FaqDto,
    ProjectTopicDto,
    StageNoteUpdate,
    VALID_STATUSES,
)


def seed_initial_data(db: Session) -> None:
    if db.query(DeliverableEntity).count() == 0:
        defaults = [
            DeliverableEntity(id="d1", title="Avance de planteamiento", due_date="15 nov 2026", status="IN_PROGRESS", stage_id="planteamiento"),
            DeliverableEntity(id="d2", title="Marco teórico preliminar", due_date="29 nov 2026", status="TODO", stage_id="marco"),
            DeliverableEntity(id="d3", title="Propuesta metodológica", due_date="10 dic 2026", status="SUBMITTED", stage_id="metodologia"),
            DeliverableEntity(id="d4", title="Informe final", due_date="20 dic 2026", status="TODO", stage_id="analisis"),
        ]
        db.add_all(defaults)
        db.commit()


@asynccontextmanager
async def lifespan(_: FastAPI):
    Base.metadata.create_all(bind=engine)
    db = SessionLocal()
    try:
        seed_initial_data(db)
    finally:
        db.close()
    yield


app = FastAPI(
    title="Tutor Virtual ESUCAR - Academic Microservice",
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
    return {"status": "ok", "service": "academic-service"}


# --- Deliverables CRUD ---

@app.get("/api/deliverables", response_model=list[DeliverableDto])
def get_deliverables(db: Session = Depends(get_db)):
    rows = db.query(DeliverableEntity).all()
    return [
        DeliverableDto(
            id=r.id, title=r.title, dueDate=r.due_date, status=r.status, stageId=r.stage_id
        )
        for r in rows
    ]


@app.post("/api/deliverables", response_model=DeliverableDto, status_code=status.HTTP_201_CREATED)
def create_deliverable(payload: DeliverableDto, db: Session = Depends(get_db)):
    if payload.status not in VALID_STATUSES:
        raise HTTPException(status_code=400, detail="Estado de hito inválido.")
    existing = db.query(DeliverableEntity).filter(DeliverableEntity.id == payload.id).first()
    if existing:
        existing.title = payload.title.strip()
        existing.due_date = payload.dueDate.strip()
        existing.status = payload.status
        existing.stage_id = payload.stageId
    else:
        db.add(
            DeliverableEntity(
                id=payload.id,
                title=payload.title.strip(),
                due_date=payload.dueDate.strip(),
                status=payload.status,
                stage_id=payload.stageId,
            )
        )
    db.commit()
    return payload


@app.put("/api/deliverables/{deliverable_id}", response_model=DeliverableDto)
def update_deliverable(deliverable_id: str, payload: DeliverableDto, db: Session = Depends(get_db)):
    row = db.query(DeliverableEntity).filter(DeliverableEntity.id == deliverable_id).first()
    if not row:
        raise HTTPException(status_code=404, detail="Hito no encontrado.")
    if payload.status not in VALID_STATUSES:
        raise HTTPException(status_code=400, detail="Estado inválido.")
    row.title = payload.title.strip()
    row.due_date = payload.dueDate.strip()
    row.status = payload.status
    row.stage_id = payload.stageId
    db.commit()
    return DeliverableDto(
        id=row.id, title=row.title, dueDate=row.due_date, status=row.status, stageId=row.stage_id
    )


@app.patch("/api/deliverables/{deliverable_id}/status", response_model=DeliverableDto)
def update_deliverable_status(deliverable_id: str, payload: DeliverableStatusUpdate, db: Session = Depends(get_db)):
    row = db.query(DeliverableEntity).filter(DeliverableEntity.id == deliverable_id).first()
    if not row:
        raise HTTPException(status_code=404, detail="Hito no encontrado.")
    if payload.status not in VALID_STATUSES:
        raise HTTPException(status_code=400, detail="Estado inválido.")
    row.status = payload.status
    db.commit()
    return DeliverableDto(
        id=row.id, title=row.title, dueDate=row.due_date, status=row.status, stageId=row.stage_id
    )


@app.delete("/api/deliverables/{deliverable_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_deliverable(deliverable_id: str, db: Session = Depends(get_db)):
    row = db.query(DeliverableEntity).filter(DeliverableEntity.id == deliverable_id).first()
    if not row:
        raise HTTPException(status_code=404, detail="Hito no encontrado.")
    db.delete(row)
    db.commit()
    return None


# --- Project Topics CRUD ---

@app.get("/api/topics", response_model=list[ProjectTopicDto])
def get_topics(db: Session = Depends(get_db)):
    rows = db.query(ProjectTopicEntity).all()
    return [ProjectTopicDto(id=r.id, title=r.title, createdAt=r.created_at) for r in reversed(rows)]


@app.post("/api/topics", response_model=ProjectTopicDto, status_code=status.HTTP_201_CREATED)
def create_topic(payload: ProjectTopicDto, db: Session = Depends(get_db)):
    if not db.query(ProjectTopicEntity).filter(ProjectTopicEntity.id == payload.id).first():
        db.add(ProjectTopicEntity(id=payload.id, title=payload.title.strip(), created_at=payload.createdAt))
        db.commit()
    return payload


@app.delete("/api/topics/{topic_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_topic(topic_id: str, db: Session = Depends(get_db)):
    row = db.query(ProjectTopicEntity).filter(ProjectTopicEntity.id == topic_id).first()
    if not row:
        raise HTTPException(status_code=404, detail="Tema no encontrado.")
    db.delete(row)
    db.commit()
    return None


# --- Stage Notes & Checklist ---

@app.get("/api/stages/notes", response_model=dict[str, str])
def get_stage_notes(db: Session = Depends(get_db)):
    return {row.stage_id: row.note for row in db.query(StageNoteEntity).all()}


@app.put("/api/stages/{stage_id}/notes")
def upsert_stage_note(stage_id: str, payload: StageNoteUpdate, db: Session = Depends(get_db)):
    row = db.query(StageNoteEntity).filter(StageNoteEntity.stage_id == stage_id).first()
    if row:
        row.note = payload.note
    else:
        db.add(StageNoteEntity(stage_id=stage_id, note=payload.note))
    db.commit()
    return {"stageId": stage_id, "note": payload.note}


@app.get("/api/stages/checklist", response_model=dict[str, list[int]])
def get_checklist(db: Session = Depends(get_db)):
    result: dict[str, list[int]] = {}
    for row in db.query(ChecklistItemEntity).all():
        result.setdefault(row.stage_id, []).append(row.item_index)
    return result


@app.put("/api/stages/{stage_id}/checklist")
def replace_stage_checklist(stage_id: str, payload: ChecklistUpdate, db: Session = Depends(get_db)):
    db.query(ChecklistItemEntity).filter(ChecklistItemEntity.stage_id == stage_id).delete()
    for idx in sorted(set(payload.completedIndices)):
        db.add(ChecklistItemEntity(stage_id=stage_id, item_index=idx))
    db.commit()
    return {"stageId": stage_id, "completedIndices": sorted(set(payload.completedIndices))}


# --- FAQs ---

@app.get("/api/faqs", response_model=list[FaqDto])
def get_faqs(db: Session = Depends(get_db)):
    rows = db.query(FaqEntity).all()
    return [FaqDto(question=r.question, category=r.category, answer=r.answer) for r in rows]


@app.post("/api/faqs", response_model=FaqDto, status_code=status.HTTP_201_CREATED)
def create_faq(payload: FaqDto, db: Session = Depends(get_db)):
    db.add(FaqEntity(question=payload.question.strip(), category=payload.category.strip(), answer=payload.answer.strip()))
    db.commit()
    return payload
