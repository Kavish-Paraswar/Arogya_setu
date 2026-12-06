from fastapi import APIRouter
from starlette.concurrency import run_in_threadpool

from app.schemas.ml import NoShowRequest, NoShowResponse
from app.services import no_show_service


router = APIRouter(prefix="/ml", tags=["ml"])


@router.post("/no-show/score", response_model=NoShowResponse)
async def score_no_show(request: NoShowRequest) -> NoShowResponse:
    return await run_in_threadpool(no_show_service.score, request)
