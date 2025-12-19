#!/bin/bash
# End-to-end training pipeline for receipt parser
#
# This script automates:
# 1. Data export from PostgreSQL
# 2. Dataset preparation with OCR
# 3. Data validation
# 4. Model training
# 5. Model evaluation
# 6. Model deployment
#
# Usage:
#   ./scripts/run_training_pipeline.sh [options]
#
# Options:
#   --db-url URL          PostgreSQL connection URL (required)
#   --model-version VER   Model version name (default: v1)
#   --skip-export         Skip data export (use existing raw data)
#   --skip-validation     Skip dataset validation
#   --dry-run             Run without actual training

set -e  # Exit on error

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Default values
DB_URL="postgresql://postgres:password@localhost:5432/receipt_db"
MODEL_VERSION="v1"
SKIP_EXPORT=false
SKIP_VALIDATION=false
DRY_RUN=false

# Parse arguments
while [[ $# -gt 0 ]]; do
    case $1 in
        --db-url)
            DB_URL="$2"
            shift 2
            ;;
        --model-version)
            MODEL_VERSION="$2"
            shift 2
            ;;
        --skip-export)
            SKIP_EXPORT=true
            shift
            ;;
        --skip-validation)
            SKIP_VALIDATION=true
            shift
            ;;
        --dry-run)
            DRY_RUN=true
            shift
            ;;
        *)
            echo "Unknown option: $1"
            exit 1
            ;;
    esac
done

# Paths
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ML_SERVICE_DIR="$(dirname "$SCRIPT_DIR")"
DATA_RAW_DIR="$ML_SERVICE_DIR/data/raw"
DATA_PROCESSED_DIR="$ML_SERVICE_DIR/data/processed"
MODELS_DIR="$ML_SERVICE_DIR/models"
MODEL_DIR="$MODELS_DIR/layoutlmv3_$MODEL_VERSION"
EVAL_DIR="$ML_SERVICE_DIR/evaluation/$MODEL_VERSION"

echo -e "${BLUE}============================================================${NC}"
echo -e "${BLUE}  RECEIPT PARSER TRAINING PIPELINE - Version $MODEL_VERSION${NC}"
echo -e "${BLUE}============================================================${NC}"
echo ""
echo "Configuration:"
echo "  Database: $DB_URL"
echo "  Raw data: $DATA_RAW_DIR"
echo "  Processed data: $DATA_PROCESSED_DIR"
echo "  Model output: $MODEL_DIR"
echo "  Evaluation: $EVAL_DIR"
echo ""

# Create directories
mkdir -p "$DATA_RAW_DIR"
mkdir -p "$DATA_PROCESSED_DIR"
mkdir -p "$MODELS_DIR"
mkdir -p "$EVAL_DIR"

# Step 1: Export training data from PostgreSQL
if [ "$SKIP_EXPORT" = false ]; then
    echo -e "${YELLOW}[1/6] Exporting training data from database...${NC}"
    python "$SCRIPT_DIR/export_training_data.py" \
        --db-url "$DB_URL" \
        --output "$DATA_RAW_DIR/labeled_receipts.jsonl" \
        --unlabeled-output "$DATA_RAW_DIR/unlabeled_receipts.jsonl"

    if [ $? -ne 0 ]; then
        echo -e "${RED}❌ Data export failed${NC}"
        exit 1
    fi
    echo -e "${GREEN}✅ Data export complete${NC}"
    echo ""
else
    echo -e "${YELLOW}[1/6] Skipping data export (using existing data)${NC}"
    echo ""
fi

# Step 2: Prepare dataset (OCR + BIO tagging)
echo -e "${YELLOW}[2/6] Preparing dataset (OCR + preprocessing)...${NC}"
python "$SCRIPT_DIR/prepare_dataset.py" \
    --input "$DATA_RAW_DIR/labeled_receipts.jsonl" \
    --output "$DATA_PROCESSED_DIR" \
    --split 0.7 0.15 0.15 \
    --seed 42

if [ $? -ne 0 ]; then
    echo -e "${RED}❌ Dataset preparation failed${NC}"
    exit 1
fi
echo -e "${GREEN}✅ Dataset preparation complete${NC}"
echo ""

# Step 3: Validate dataset
if [ "$SKIP_VALIDATION" = false ]; then
    echo -e "${YELLOW}[3/6] Validating dataset quality...${NC}"
    python "$SCRIPT_DIR/validate_dataset.py" \
        --input "$DATA_PROCESSED_DIR"

    if [ $? -ne 0 ]; then
        echo -e "${RED}❌ Dataset validation failed${NC}"
        echo -e "${YELLOW}⚠️  Fix data quality issues before training${NC}"
        exit 1
    fi
    echo -e "${GREEN}✅ Dataset validation passed${NC}"
    echo ""
else
    echo -e "${YELLOW}[3/6] Skipping dataset validation${NC}"
    echo ""
fi

# Step 4: Train model
if [ "$DRY_RUN" = false ]; then
    echo -e "${YELLOW}[4/6] Training LayoutLMv3 model...${NC}"
    echo -e "${BLUE}This may take 2-4 hours depending on dataset size and hardware${NC}"

    python "$SCRIPT_DIR/train.py" \
        --data "$DATA_PROCESSED_DIR" \
        --output "$MODEL_DIR" \
        --model "microsoft/layoutlmv3-base" \
        --epochs 10 \
        --batch-size 8 \
        --learning-rate 5e-5

    if [ $? -ne 0 ]; then
        echo -e "${RED}❌ Model training failed${NC}"
        exit 1
    fi
    echo -e "${GREEN}✅ Model training complete${NC}"
    echo ""
else
    echo -e "${YELLOW}[4/6] Skipping training (dry run)${NC}"
    echo ""
fi

# Step 5: Evaluate model
if [ "$DRY_RUN" = false ]; then
    echo -e "${YELLOW}[5/6] Evaluating model on test set...${NC}"
    python "$SCRIPT_DIR/evaluate.py" \
        --model "$MODEL_DIR" \
        --test-data "$DATA_PROCESSED_DIR/test.jsonl" \
        --output "$EVAL_DIR/results.json"

    if [ $? -ne 0 ]; then
        echo -e "${RED}❌ Model evaluation failed${NC}"
        exit 1
    fi
    echo -e "${GREEN}✅ Model evaluation complete${NC}"
    echo ""
else
    echo -e "${YELLOW}[5/6] Skipping evaluation (dry run)${NC}"
    echo ""
fi

# Step 6: Deployment instructions
echo -e "${YELLOW}[6/6] Deployment${NC}"
if [ "$DRY_RUN" = false ]; then
    echo -e "${GREEN}Model is ready for deployment!${NC}"
    echo ""
    echo "Deployment options:"
    echo ""
    echo "1. Local testing:"
    echo "   cd ml_service"
    echo "   MODEL_PATH=$MODEL_DIR uvicorn app.main:app --port 8001"
    echo ""
    echo "2. Docker deployment:"
    echo "   docker-compose up -d ml-service"
    echo ""
    echo "3. Enable in Spring Boot:"
    echo "   Edit application.properties:"
    echo "     ml.service.enabled=true"
    echo "     ml.service.url=http://localhost:8001"
    echo ""
    echo "Evaluation results: $EVAL_DIR/results.json"
    echo "Model location: $MODEL_DIR"
else
    echo -e "${YELLOW}Dry run complete - no model trained${NC}"
fi

echo ""
echo -e "${BLUE}============================================================${NC}"
echo -e "${BLUE}  PIPELINE COMPLETE${NC}"
echo -e "${BLUE}============================================================${NC}"
