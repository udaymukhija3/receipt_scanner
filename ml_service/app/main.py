"""
Receipt Parser ML Service - FastAPI Application
"""
from fastapi import FastAPI, File, UploadFile, HTTPException
from fastapi.responses import JSONResponse
from pydantic import BaseModel
from typing import List, Optional
import time
from loguru import logger
from prometheus_client import Counter, Histogram, generate_latest, CONTENT_TYPE_LATEST
from fastapi.responses import Response

# Metrics
extraction_duration = Histogram(
    'receipt_extraction_duration_seconds',
    'Time spent extracting receipt data'
)
extraction_success = Counter(
    'receipt_extraction_success_total',
    'Successful extractions'
)
extraction_errors = Counter(
    'receipt_extraction_errors_total',
    'Failed extractions',
    ['error_type']
)

app = FastAPI(
    title="Receipt Parser ML Service",
    description="Production ML service for receipt OCR and information extraction",
    version="1.0.0"
)

# Response Models
class LineItem(BaseModel):
    description: str
    quantity: int = 1
    unit_price: Optional[float] = None
    total_price: float
    confidence: float

class ExtractionResponse(BaseModel):
    merchant_name: Optional[str]
    merchant_confidence: float
    total_amount: Optional[float]
    total_confidence: float
    purchase_date: Optional[str]
    date_confidence: float
    tax_amount: Optional[float]
    tax_confidence: float
    line_items: List[LineItem]
    processing_time_ms: int
    model_version: str = "v1.0-layoutlmv3"

class HealthResponse(BaseModel):
    status: str
    model_loaded: bool
    model_version: str

# Global model holder (loaded on startup)
model = None

@app.on_event("startup")
async def startup_event():
    """Load model on startup"""
    global model
    logger.info("Loading ML model...")
    try:
        # TODO: Load actual LayoutLMv3 model
        # from app.models.layoutlm import ReceiptParserModel
        # model = ReceiptParserModel.from_pretrained("models/layoutlmv3_v1")
        model = "mock_model"  # Placeholder for now
        logger.info("Model loaded successfully")
    except Exception as e:
        logger.error(f"Failed to load model: {e}")
        raise

@app.get("/", response_model=dict)
async def root():
    """Root endpoint"""
    return {
        "service": "Receipt Parser ML Service",
        "version": "1.0.0",
        "status": "running",
        "endpoints": {
            "extract": "POST /extract",
            "health": "GET /health",
            "metrics": "GET /metrics"
        }
    }

@app.post("/extract", response_model=ExtractionResponse)
async def extract_receipt(file: UploadFile = File(...)):
    """
    Extract structured data from receipt image

    **Parameters**:
    - file: Receipt image (JPG, PNG, PDF)

    **Returns**:
    - Structured receipt data with confidence scores
    """
    start_time = time.time()

    try:
        # Validate file type
        if not file.content_type.startswith('image/'):
            extraction_errors.labels(error_type='invalid_file_type').inc()
            raise HTTPException(
                status_code=400,
                detail="File must be an image (JPG, PNG, HEIC, PDF)"
            )

        # Read image
        image_bytes = await file.read()
        logger.info(f"Received image: {file.filename}, size: {len(image_bytes)} bytes")

        # TODO: Replace with actual model inference
        # result = model.predict(image_bytes)

        # Mock response for now
        result = ExtractionResponse(
            merchant_name="Walmart Supercenter",
            merchant_confidence=0.95,
            total_amount=44.53,
            total_confidence=0.98,
            purchase_date="2024-12-05",
            date_confidence=0.93,
            tax_amount=2.50,
            tax_confidence=0.90,
            line_items=[
                LineItem(
                    description="Milk 1 Gal",
                    quantity=1,
                    unit_price=3.49,
                    total_price=3.49,
                    confidence=0.88
                ),
                LineItem(
                    description="Eggs Large Dozen",
                    quantity=1,
                    unit_price=4.29,
                    total_price=4.29,
                    confidence=0.92
                )
            ],
            processing_time_ms=int((time.time() - start_time) * 1000),
            model_version="v1.0-layoutlmv3-mock"
        )

        # Record metrics
        extraction_duration.observe(time.time() - start_time)
        extraction_success.inc()

        logger.info(f"Extraction successful: {result.merchant_name}, ${result.total_amount}")
        return result

    except HTTPException:
        raise
    except Exception as e:
        extraction_errors.labels(error_type='unexpected_error').inc()
        logger.error(f"Extraction failed: {e}", exc_info=True)
        raise HTTPException(
            status_code=500,
            detail=f"Extraction failed: {str(e)}"
        )

@app.get("/health", response_model=HealthResponse)
async def health_check():
    """Health check endpoint"""
    return HealthResponse(
        status="healthy" if model is not None else "unhealthy",
        model_loaded=model is not None,
        model_version="v1.0-layoutlmv3"
    )

@app.get("/metrics")
async def metrics():
    """Prometheus metrics endpoint"""
    return Response(
        content=generate_latest(),
        media_type=CONTENT_TYPE_LATEST
    )

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8001)
