from typing import Literal

from pydantic import BaseModel, Field


class AppointmentFeatures(BaseModel):
    leadDays: float = Field(ge=0, le=3650)
    weekday: int = Field(ge=0, le=6)  # Monday = 0
    priorNoShowRate: float = Field(ge=0, le=1)
    priorCancelRate: float = Field(ge=0, le=1)
    firstVisit: bool
    specializationId: int | None = None


class LabelledAppointment(AppointmentFeatures):
    noShow: bool


class UpcomingAppointment(AppointmentFeatures):
    id: int


class NoShowRequest(BaseModel):
    history: list[LabelledAppointment] = Field(default_factory=list, max_length=20000)
    upcoming: list[UpcomingAppointment] = Field(default_factory=list, max_length=2000)


class NoShowScore(BaseModel):
    id: int
    risk: float
    level: Literal["LOW", "MEDIUM", "HIGH"]


class NoShowResponse(BaseModel):
    method: Literal["logistic_regression", "heuristic"]
    trainedOn: int
    scores: list[NoShowScore]
