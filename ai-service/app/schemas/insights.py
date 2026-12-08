from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, field_validator

from app.schemas.rag import RagDocument, RagSource, check_document_count


class ExplainRequest(BaseModel):
    kind: Literal["record", "prescription"]
    diagnosis: str = Field(default="", max_length=2000)
    treatment: str = Field(default="", max_length=2000)
    medicines: str = Field(default="", max_length=2000)
    dosageInstructions: str = Field(default="", max_length=2000)
    language: Literal["en", "hi", "mr"] = "en"


class ExplainResponse(BaseModel):
    model_config = ConfigDict(extra="forbid")

    explanation: str = Field(min_length=1, max_length=1500)


EXPLAIN_RESPONSE_SCHEMA = {
    "type": "object",
    "properties": {"explanation": {"type": "string", "minLength": 1, "maxLength": 1500}},
    "required": ["explanation"],
}


class SummaryRequest(BaseModel):
    documents: list[RagDocument] = Field(min_length=1)

    @field_validator("documents")
    @classmethod
    def limit_documents(cls, value: list[RagDocument]) -> list[RagDocument]:
        return check_document_count(value)


class SummaryResponse(BaseModel):
    model_config = ConfigDict(extra="forbid")

    bullets: list[str] = Field(default_factory=list, max_length=5)
    sources: list[RagSource] = Field(default_factory=list, max_length=12)
    generatedBy: Literal["ai", "fallback"] = "ai"


SUMMARY_RESPONSE_SCHEMA = {
    "type": "object",
    "properties": {
        "bullets": {"type": "array", "items": {"type": "string", "maxLength": 300}, "maxItems": 5},
        "sources": {
            "type": "array",
            "items": {
                "type": "object",
                "properties": {
                    "recordType": {"type": "string", "enum": ["MEDICAL_RECORD", "PRESCRIPTION"]},
                    "recordId": {"type": "integer"},
                    "date": {"type": "string"},
                },
                "required": ["recordType", "recordId"],
            },
            "maxItems": 12,
        },
    },
    "required": ["bullets", "sources"],
}
