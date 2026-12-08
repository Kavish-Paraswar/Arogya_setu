import logging
from io import BytesIO

from fastapi import HTTPException, UploadFile, status
from starlette.concurrency import run_in_threadpool

from app.core.config import Settings, format_megabytes, get_settings


logger = logging.getLogger(__name__)

SUPPORTED_IMAGE_TYPES = {
    "image/png",
    "image/jpeg",
    "image/jpg",
}


class OcrService:
    def __init__(self, settings: Settings | None = None):
        self.settings = settings or get_settings()

    async def extract_text(self, file: UploadFile) -> str:
        content = await self.read_image(file)
        return await self.text_from_bytes(content)

    async def read_image(self, file: UploadFile) -> bytes:
        """Validate type and size and return the image bytes."""
        if file.content_type not in SUPPORTED_IMAGE_TYPES:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Unsupported image type. Upload a PNG or JPG prescription image.",
            )

        content = await file.read()
        if not content:
            raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Prescription image is empty.")
        limit = self.settings.ocr_max_image_bytes
        if len(content) > limit:
            raise HTTPException(
                status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                detail=f"Prescription image must be {format_megabytes(limit)} or smaller.",
            )
        return content

    async def text_from_bytes(self, content: bytes) -> str:
        try:
            from PIL import Image, UnidentifiedImageError
            import pytesseract
        except Exception as exception:
            logger.exception("OCR dependencies are not available")
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Local OCR engine is not available. Install Pillow, pytesseract, and the Tesseract binary.",
            ) from exception

        try:
            image = Image.open(BytesIO(content))
            image.verify()
            image = Image.open(BytesIO(content))
        except UnidentifiedImageError as exception:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Uploaded file is not a readable prescription image.",
            ) from exception
        except Exception as exception:
            logger.exception("Prescription image validation failed")
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Prescription image appears to be corrupted.",
            ) from exception

        try:
            raw_text = await run_in_threadpool(self._tesseract, pytesseract, image)
        except pytesseract.TesseractNotFoundError as exception:
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Tesseract OCR binary is not installed or not on PATH.",
            ) from exception
        except Exception as exception:
            logger.exception("Prescription OCR failed")
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Prescription OCR failed. Please try a clearer image.",
            ) from exception

        cleaned = self._clean_text(raw_text)
        if not cleaned:
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
                detail="No readable prescription text was found in the image.",
            )
        return cleaned

    def _tesseract(self, pytesseract, image) -> str:
        langs = (self.settings.ocr_tesseract_langs or "eng").strip() or "eng"
        try:
            return pytesseract.image_to_string(image, lang=langs)
        except pytesseract.TesseractError:
            if langs == "eng":
                raise
            logger.warning("Tesseract language packs %r are unavailable; falling back to eng", langs)
            return pytesseract.image_to_string(image, lang="eng")

    @staticmethod
    def _clean_text(value: str) -> str:
        lines = [" ".join(line.split()) for line in value.splitlines()]
        return "\n".join(line for line in lines if line)
