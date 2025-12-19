# Receipt Parser - Data Collection & Training Guide

**Version:** 1.0
**Last Updated:** 2025-12-19
**Target Audience:** ML Engineers, Data Scientists, Production Teams

---

## Table of Contents

1. [Overview](#overview)
2. [Data Requirements](#data-requirements)
3. [Collection Methods](#collection-methods)
4. [Annotation Workflow](#annotation-workflow)
5. [Dataset Preparation](#dataset-preparation)
6. [Training Pipeline](#training-pipeline)
7. [Quality Assurance](#quality-assurance)
8. [Public Datasets](#public-datasets)
9. [Troubleshooting](#troubleshooting)

---

## Overview

This guide covers the complete data collection and training workflow for the LayoutLMv3-based receipt parser. The model extracts structured data from receipt images using Named Entity Recognition (NER) with layout awareness.

### Target Metrics

- **Merchant Name**: 93-95% F1 score
- **Total Amount**: 96-98% F1 score
- **Date**: 92-94% F1 score
- **Tax Amount**: 88-92% F1 score
- **Line Items**: 85-90% F1 score

### Training Dataset Size

| Tier | Sample Count | Expected Performance | Use Case |
|------|--------------|---------------------|----------|
| **MVP** | 500+ receipts | 85-90% accuracy | Proof of concept |
| **Optimal** | 1,000+ receipts | 93-95% accuracy | Production deployment |
| **Production** | 5,000+ receipts | 96-98% accuracy | Enterprise-grade |

---

## Data Requirements

### Receipt Image Quality

**Minimum Requirements:**
- **Resolution**: 300 DPI or higher
- **Format**: JPEG, PNG, PDF
- **File size**: < 10MB per image
- **Clarity**: Text must be readable
- **Orientation**: Upright (auto-rotation supported)

**Quality Issues to Avoid:**
- Blurry or out-of-focus images
- Heavily faded receipts
- Torn or partially missing receipts
- Handwritten-only receipts
- Non-English receipts (unless training multilingual model)

### Required Labels Per Receipt

Each receipt must be labeled with:

1. **Merchant Name** (required)
2. **Total Amount** (required)
3. **Purchase Date** (required)
4. **Tax Amount** (optional but recommended)
5. **Line Items** (optional, 0-50 items per receipt)
   - Description
   - Quantity
   - Unit Price
   - Total Price

### Diversity Requirements

For robust model performance, ensure diversity across:

- **Merchant types**: Grocery, restaurants, retail, gas stations, etc.
- **Receipt formats**: Thermal paper, standard paper, digital receipts
- **Countries/regions**: Different tax systems, currencies, formats
- **Languages**: If supporting multilingual extraction
- **Date ranges**: Various date formats and purchase dates

---

## Collection Methods

### Method 1: Production Data Collection (Recommended)

Collect receipts from your production application users.

**Setup:**

1. Add consent flow in your application
2. Store uploaded receipt images in MinIO/S3
3. Track receipts in PostgreSQL database
4. Export unlabeled receipts for annotation

**Export Command:**

```bash
python scripts/export_training_data.py \
    --db-url postgresql://postgres:password@localhost:5432/receipt_db \
    --output data/raw/labeled_receipts.jsonl \
    --unlabeled-output data/raw/unlabeled_receipts.jsonl
```

**Advantages:**
- Real-world data distribution
- Continuous data collection
- User diversity

**Considerations:**
- Privacy compliance (GDPR, CCPA)
- User consent required
- PII handling

### Method 2: Crowdsourcing

Use platforms like Amazon Mechanical Turk or Scale AI.

**Steps:**

1. Upload receipt images to crowdsourcing platform
2. Create annotation tasks using provided templates
3. Set quality thresholds (95%+ agreement)
4. Review and validate annotations
5. Import to PostgreSQL

**Cost Estimate:**
- $0.50 - $2.00 per receipt (depending on complexity)
- $500 - $2,000 for 1,000 receipts

### Method 3: Public Datasets

Use existing receipt datasets (see [Public Datasets](#public-datasets) section).

**Available Datasets:**
- **SROIE**: 1,000 receipts (scanned receipts OCR and IE)
- **CORD**: 1,000 receipts (consolidated receipt dataset)
- **ICDAR**: 1,500+ receipts (various formats)

**Import Public Dataset:**

```bash
# Download SROIE dataset
wget https://github.com/zzzDavid/ICDAR-2019-SROIE/archive/master.zip
unzip master.zip

# Convert to our format
python scripts/import_sroie.py \
    --input ICDAR-2019-SROIE-master \
    --output data/raw/sroie_receipts.jsonl
```

### Method 4: Synthetic Data Generation

Generate synthetic receipts for augmentation.

**Use Cases:**
- Data augmentation
- Edge case testing
- Privacy-safe training data

**Limitations:**
- May not capture real-world complexity
- Should be < 20% of training data

---

## Annotation Workflow

### Option A: Label Studio (Recommended)

Label Studio provides a web-based annotation interface with quality controls.

#### Setup

```bash
# Install Label Studio
pip install label-studio

# Start Label Studio server
label-studio start
```

Access Label Studio at: http://localhost:8080

#### Create Project

1. Create new project: "Receipt Data Extraction"
2. Import labeling config: `ml_service/label_studio_config.xml`
3. This config includes:
   - Image display
   - Merchant name field
   - Total amount field
   - Purchase date picker
   - Tax amount field
   - Line items (repeatable)
   - Quality flags
   - Confidence rating

#### Export Unlabeled Receipts

```bash
python scripts/label_studio_sync.py export \
    --db-url postgresql://postgres:password@localhost:5432/receipt_db \
    --output data/label_studio/tasks.json \
    --limit 100
```

#### Import to Label Studio

1. In Label Studio project, click "Import"
2. Upload `data/label_studio/tasks.json`
3. Start labeling!

#### Labeling Best Practices

1. **Merchant Name**
   - Use exact text as it appears (including capitalization)
   - Include business type if present (e.g., "WALMART SUPERCENTER")
   - Exclude address, phone number

2. **Total Amount**
   - Use final total only (not subtotal)
   - Include decimals (e.g., 45.67 not 45)
   - Verify total = subtotal + tax

3. **Purchase Date**
   - Use transaction date, not print date
   - Standardize to YYYY-MM-DD format
   - Check for multiple date fields

4. **Line Items**
   - Label top 5-10 items minimum
   - Skip promotional lines
   - Verify quantity × unit price = total price

#### Export Completed Annotations

1. In Label Studio, click "Export"
2. Choose format: "JSON"
3. Download annotations

#### Import Back to PostgreSQL

```bash
python scripts/label_studio_sync.py import \
    --db-url postgresql://postgres:password@localhost:5432/receipt_db \
    --input data/label_studio/annotations.json
```

#### Check Progress

```bash
python scripts/label_studio_sync.py progress \
    --db-url postgresql://postgres:password@localhost:5432/receipt_db
```

### Option B: Database Direct Entry

For small-scale annotation, insert labels directly into PostgreSQL.

```sql
-- Insert receipt label
INSERT INTO receipt_labels (
    receipt_id,
    labeled_merchant_name,
    labeled_total_amount,
    labeled_purchase_date,
    labeled_tax_amount,
    labeled_by,
    labeled_at
) VALUES (
    123,
    'WHOLE FOODS MARKET',
    87.45,
    '2024-12-15',
    7.45,
    'annotator@example.com',
    NOW()
);

-- Insert line item labels
INSERT INTO receipt_line_item_labels (
    receipt_id,
    labeled_description,
    labeled_quantity,
    labeled_unit_price,
    labeled_total_price,
    labeled_by,
    labeled_at
) VALUES
    (123, 'ORGANIC BANANAS', 2, 1.99, 3.98, 'annotator@example.com', NOW()),
    (123, 'MILK 2% GALLON', 1, 4.99, 4.99, 'annotator@example.com', NOW());
```

---

## Dataset Preparation

### Step 1: Export Labeled Data

```bash
python scripts/export_training_data.py \
    --db-url postgresql://postgres:password@localhost:5432/receipt_db \
    --output data/raw/labeled_receipts.jsonl \
    --unlabeled-output data/raw/unlabeled_receipts.jsonl
```

**Output:**
- `labeled_receipts.jsonl`: Receipts with ground truth labels
- `unlabeled_receipts.jsonl`: Receipts needing annotation
- `dataset_stats.json`: Dataset statistics

### Step 2: Prepare Dataset (OCR + BIO Tagging)

```bash
python scripts/prepare_dataset.py \
    --input data/raw/labeled_receipts.jsonl \
    --output data/processed \
    --split 0.7 0.15 0.15 \
    --seed 42
```

**This script:**
1. Downloads receipt images from URLs
2. Performs OCR with Google Cloud Vision (or falls back to mock)
3. Extracts words with bounding boxes
4. Creates BIO labels for entity recognition
5. Splits data into train/val/test (70/15/15)
6. Saves in LayoutLM-compatible format

**Output Files:**
- `data/processed/train.jsonl`: Training set
- `data/processed/val.jsonl`: Validation set
- `data/processed/test.jsonl`: Test set
- `data/processed/label_map.json`: Label ID mapping

**BIO Tagging Scheme:**

```
O             - Outside any entity
B-MERCHANT    - Beginning of merchant name
I-MERCHANT    - Inside merchant name
B-TOTAL       - Beginning of total amount
I-TOTAL       - Inside total amount
B-DATE        - Beginning of date
I-DATE        - Inside date
B-TAX         - Beginning of tax amount
I-TAX         - Inside tax amount
B-ITEM        - Beginning of item description
I-ITEM        - Inside item description
B-PRICE       - Beginning of price
I-PRICE       - Inside price
```

**Example:**

```
Text:  WALMART      SUPERCENTER    TOTAL    $45.67
BIO:   B-MERCHANT   I-MERCHANT     B-TOTAL  I-TOTAL
```

### Step 3: Validate Dataset Quality

```bash
python scripts/validate_dataset.py \
    --input data/processed
```

**Validation Checks:**
- Required fields present
- Bounding box validity (0-1000 range, non-degenerate)
- Label consistency (valid BIO transitions)
- Data distribution (split ratios, entity coverage)
- Minimum sample counts

**Quality Metrics:**
- ✅ Pass: Dataset ready for training
- ⚠️ Warning: Dataset usable but has quality issues
- ❌ Fail: Critical errors must be fixed

---

## Training Pipeline

### Option 1: Automated Pipeline (Recommended)

Run the complete end-to-end pipeline:

```bash
./scripts/run_training_pipeline.sh \
    --db-url postgresql://postgres:password@localhost:5432/receipt_db \
    --model-version v1
```

**Pipeline Steps:**
1. Export training data from PostgreSQL
2. Prepare dataset (OCR + preprocessing)
3. Validate dataset quality
4. Train LayoutLMv3 model (2-4 hours)
5. Evaluate on test set
6. Generate deployment instructions

**Options:**
- `--skip-export`: Use existing exported data
- `--skip-validation`: Skip quality checks
- `--dry-run`: Run without actual training

### Option 2: Manual Step-by-Step

#### Step 1: Export Data

```bash
python scripts/export_training_data.py \
    --db-url postgresql://postgres:password@localhost:5432/receipt_db \
    --output data/raw/labeled_receipts.jsonl
```

#### Step 2: Prepare Dataset

```bash
python scripts/prepare_dataset.py \
    --input data/raw/labeled_receipts.jsonl \
    --output data/processed \
    --split 0.7 0.15 0.15
```

#### Step 3: Validate Dataset

```bash
python scripts/validate_dataset.py \
    --input data/processed
```

#### Step 4: Train Model

```bash
python scripts/train.py \
    --data data/processed \
    --output models/layoutlmv3_v1 \
    --epochs 10 \
    --batch-size 8 \
    --learning-rate 5e-5
```

**Training Parameters:**

| Parameter | Default | Description | Tuning Guide |
|-----------|---------|-------------|--------------|
| `--epochs` | 10 | Training epochs | Increase if underfitting (15-20) |
| `--batch-size` | 8 | Batch size | Decrease if OOM, increase if GPU underutilized |
| `--learning-rate` | 5e-5 | Learning rate | Decrease if loss is unstable (1e-5 to 1e-4) |
| `--model` | layoutlmv3-base | Base model | Use layoutlmv3-large for better performance |

**Training Time Estimates:**

| Dataset Size | GPU | Time |
|--------------|-----|------|
| 500 receipts | CPU | 8-12 hours |
| 500 receipts | GPU (T4) | 2-3 hours |
| 1,000 receipts | GPU (T4) | 3-4 hours |
| 5,000 receipts | GPU (A100) | 4-6 hours |

**MLflow Tracking:**

Training metrics are automatically logged to MLflow:

```bash
# View MLflow UI
mlflow ui --backend-store-uri mlruns
```

Access at: http://localhost:5000

#### Step 5: Evaluate Model

```bash
python scripts/evaluate.py \
    --model models/layoutlmv3_v1 \
    --test-data data/processed/test.jsonl \
    --output evaluation/v1/results.json
```

**Evaluation Output:**
- Overall F1, precision, recall
- Per-entity metrics
- Confusion matrix
- Error analysis
- Sample predictions

---

## Quality Assurance

### Dataset Quality Checks

**Before Training:**

1. **Label Coverage**
   - All required entities labeled (merchant, total, date)
   - At least 80% of receipts have tax amount
   - At least 60% have line items

2. **Label Accuracy**
   - Spot-check 50 random samples
   - Verify math: total = subtotal + tax
   - Check date format consistency

3. **Data Balance**
   - Multiple merchant types represented
   - Various receipt formats (thermal, paper, digital)
   - Diverse total amounts ($1 - $500+)

4. **OCR Quality**
   - Word-level confidence > 0.7
   - Bounding boxes align with text
   - No truncated words

### Model Quality Checks

**After Training:**

1. **Metrics Thresholds**
   - Merchant F1 > 0.90
   - Total F1 > 0.93
   - Date F1 > 0.88

2. **Error Analysis**
   - Review top 10 error types
   - Check for systematic failures
   - Test on edge cases

3. **Production Testing**
   - Test on 20 held-out receipts
   - Measure end-to-end latency (< 3 seconds)
   - Verify JSON output format

### Continuous Improvement

**Active Learning Loop:**

1. Deploy model to production
2. Collect low-confidence predictions (< 0.7)
3. Manually review and correct
4. Add to training dataset
5. Retrain model quarterly

**Monitoring:**

Track these metrics in production:
- Average confidence scores per entity
- Manual review rate (target: < 10%)
- Processing time per receipt
- Error rate by merchant type

---

## Public Datasets

### SROIE (Scanned Receipts OCR and Information Extraction)

**Source:** ICDAR 2019 Competition
**Size:** 1,000 receipts
**Language:** English
**License:** Academic use

**Download:**

```bash
git clone https://github.com/zzzDavid/ICDAR-2019-SROIE.git
```

**Fields:**
- Company name
- Address
- Date
- Total

**Import:**

```python
# TODO: Create import_sroie.py script
```

### CORD (Consolidated Receipt Dataset)

**Source:** NAVER Clova
**Size:** 1,000 receipts
**Language:** English
**License:** MIT

**Download:**

```bash
wget https://github.com/clovaai/cord/releases/download/v1.0/CORD.zip
unzip CORD.zip
```

**Fields:**
- Store name
- Total price
- Date
- Address
- Sub-total
- Items (with prices)

### FUNSD (Form Understanding in Noisy Scanned Documents)

**Source:** Guillaume Jaume et al.
**Size:** 199 forms
**Language:** English
**License:** Academic use

**Use Case:** Transfer learning for layout understanding

---

## Troubleshooting

### Common Issues

#### Issue: "No receipts with labels found"

**Solution:**

```bash
# Check database
psql -d receipt_db -c "SELECT COUNT(*) FROM receipt_labels;"

# If 0, you need to label receipts first
# Use Label Studio workflow (see Annotation section)
```

#### Issue: "Google Cloud Vision authentication failed"

**Solution:**

```bash
# Set credentials environment variable
export GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account-key.json

# Verify authentication
gcloud auth application-default login
```

**Alternative:** Use mock OCR (less accurate):

The script automatically falls back to mock OCR if credentials aren't set.

#### Issue: "Dataset validation failed - bounding boxes out of range"

**Solution:**

This indicates OCR issues. Check:

1. Image quality (resolution, clarity)
2. OCR configuration
3. Bounding box normalization

```bash
# Debug single receipt
python scripts/debug_ocr.py --receipt-id 123
```

#### Issue: "Training OOM (Out of Memory)"

**Solution:**

Reduce batch size:

```bash
python scripts/train.py \
    --batch-size 4 \  # Reduce from 8
    --data data/processed \
    --output models/layoutlmv3_v1
```

Or use gradient accumulation:

```python
# In train.py, add to TrainingArguments:
gradient_accumulation_steps=2
```

#### Issue: "Low F1 scores after training"

**Possible Causes:**

1. **Insufficient data**: Need 500+ labeled receipts
2. **Label quality**: Review annotations for errors
3. **Data imbalance**: Check entity distribution
4. **Hyperparameters**: Try different learning rates

**Debug Steps:**

```bash
# Check training curves in MLflow
mlflow ui

# Analyze predictions on validation set
python scripts/evaluate.py \
    --model models/layoutlmv3_v1 \
    --test-data data/processed/val.jsonl \
    --output debug/val_results.json

# Review error analysis
cat debug/val_results.txt
```

### Getting Help

**Documentation:**
- LayoutLMv3 Paper: https://arxiv.org/abs/2204.08387
- Hugging Face Guide: https://huggingface.co/docs/transformers/model_doc/layoutlmv3

**Community:**
- GitHub Issues: [Your repo]/issues
- Stack Overflow: Tag `layoutlm`

---

## Next Steps

After successful training:

1. **Deploy Model**
   ```bash
   # Start ML service
   cd ml_service
   MODEL_PATH=models/layoutlmv3_v1 uvicorn app.main:app --port 8001
   ```

2. **Enable in Spring Boot**
   ```properties
   # application.properties
   ml.service.enabled=true
   ml.service.url=http://localhost:8001
   ```

3. **Monitor Performance**
   - Track confidence scores
   - Collect edge cases for retraining
   - Set up alerts for low accuracy

4. **Iterate**
   - Collect more data (target: 5,000+ receipts)
   - Retrain quarterly
   - A/B test new models vs. current

---

**Last Updated:** 2025-12-19
**Version:** 1.0
**Maintainer:** ML Engineering Team
