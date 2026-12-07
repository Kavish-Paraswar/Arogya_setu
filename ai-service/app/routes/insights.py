from fastapi import APIRouter, Depends

from app.schemas.insights import ExplainRequest, ExplainResponse, SummaryRequest, SummaryResponse
from app.services.insights_service import InsightsService, get_insights_service


router = APIRouter(prefix="/insights", tags=["insights"])


@router.post("/explain", response_model=ExplainResponse)
async def explain(request: ExplainRequest, service: InsightsService = Depends(get_insights_service)) -> ExplainResponse:
    return await service.explain(request)


@router.post("/summary", response_model=SummaryResponse)
async def summary(request: SummaryRequest, service: InsightsService = Depends(get_insights_service)) -> SummaryResponse:
    return await service.summarize(request)
