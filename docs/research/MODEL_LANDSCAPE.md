# Receipt Parsing Model Landscape - 2025

**Research Date**: December 18, 2025
**Purpose**: Select optimal model architecture for receipt OCR and information extraction

---

## Executive Summary

**Recommendation**: **LayoutLMv3** for initial implementation, with **Donut** as future alternative.

**Rationale**:
- LayoutLMv3 offers best balance of accuracy, training efficiency, and inference speed
- Pre-trained on document understanding tasks
- Proven performance on receipt datasets (SROIE, CORD)
- Active community and excellent tooling
- Donut offers OCR-free approach but requires more training data

---

## Model Categories

### 1. Traditional Pipeline (Baseline)
**Flow**: OCR → Rule-based Parsing

**Current Implementation**:
- Google Cloud Vision API for OCR
- Regex-based field extraction
- No ML training required

**Performance**:
- Merchant Accuracy: ~70-75%
- Total Accuracy: ~80-85%
- Date Accuracy: ~70-80%
- Line Items F1: ~40-50%

**Pros**:
- Fast to implement
- No training data required
- Interpretable

**Cons**:
- Limited accuracy ceiling
- Brittle to format variations
- No learning from errors

**Cost**: $0.0015 per image (Google Vision pricing)

---

### 2. Layout-Aware Models (RECOMMENDED)

#### A. LayoutLMv3 (Microsoft Research)

**Paper**: "LayoutLMv3: Pre-training for Document AI with Unified Text and Image Masking" (2022)

**Architecture**:
- Transformer-based with unified text-image masking
- Pre-trained on 11M documents
- Token classification for entity extraction

**Key Features**:
- Multi-modal (text + layout + image)
- Fine-tunable for custom entities
- Fast inference (<100ms on GPU)

**Performance (SROIE Dataset)**:
- Company: 96.38% F1
- Date: 96.26% F1
- Address: 94.93% F1
- Total: 97.81% F1

**Expected on Our Data**:
- Merchant: 92-95% accuracy
- Total: 95-98% accuracy
- Date: 93-96% accuracy
- Line Items: 75-85% F1

**Training Requirements**:
- Minimum: 200-300 labeled receipts
- Optimal: 500-1000 labeled receipts
- GPU: 1x NVIDIA T4 or better
- Training time: 2-4 hours for 10 epochs

**Pros**:
- SOTA performance on document tasks
- Pre-trained (transfer learning)
- Well-documented (Hugging Face)
- Active community

**Cons**:
- Requires OCR as preprocessing
- GPU needed for training/inference
- Moderate model size (~400MB)

**Cost**:
- Training: $5-10 on Google Colab GPU
- Inference: ~$0.0001 per image (GPU amortized)

**Hugging Face**: `microsoft/layoutlmv3-base`

---

#### B. LayoutLMv2 (Predecessor)

**Similar to v3 but older**:
- Slightly lower accuracy
- Slower inference
- Use v3 instead unless specific constraints

---

### 3. OCR-Free Models

#### A. Donut (NAVER CLOVA)

**Paper**: "OCR-free Document Understanding Transformer" (2022)

**Architecture**:
- End-to-end: Image → Structured Output
- Swin Transformer encoder + BART decoder
- No separate OCR step

**Key Features**:
- OCR-free (learns to read from images)
- Handles complex layouts natively
- Single model for multiple tasks

**Performance (CORD Dataset)**:
- Overall F1: 91.6%
- Works on various document types

**Expected on Our Data**:
- Merchant: 88-92% accuracy
- Total: 92-95% accuracy
- Date: 90-93% accuracy
- Line Items: 70-80% F1

**Training Requirements**:
- Minimum: 500-1000 labeled receipts (more than LayoutLM)
- GPU: 1x NVIDIA V100 or better
- Training time: 8-12 hours for 30 epochs
- More sensitive to training data quality

**Pros**:
- No OCR dependency (one less failure point)
- Handles degraded/rotated images better
- Future-proof architecture

**Cons**:
- Requires MORE training data
- Longer training time
- Larger model size (~600MB)
- Less mature tooling

**Cost**:
- Training: $20-40 on cloud GPU
- Inference: ~$0.0002 per image

**Hugging Face**: `naver-clova-ix/donut-base`

---

#### B. Pix2Struct (Google)

**Similar to Donut**:
- Image-to-text transformer
- Good for charts/figures
- Overkill for receipts
- Not recommended

---

### 4. Classical ML Approaches

#### A. Custom CNN + LSTM

**Architecture**:
- CNN for feature extraction from image regions
- LSTM for sequence modeling (line items)
- CRF for entity tagging

**Performance**:
- Merchant: 75-85% accuracy
- Total: 85-90% accuracy
- Requires significant engineering

**Training Requirements**:
- 300-500 labeled receipts
- Moderate GPU
- 4-8 hours training

**Pros**:
- Full control over architecture
- Can be optimized for inference speed

**Cons**:
- Lower accuracy than modern transformers
- More engineering effort
- Harder to maintain

**Recommendation**: Only if compute constraints are severe

---

### 5. Commercial APIs (Baseline Comparison)

#### A. Google Cloud Vision API (Current)
- General OCR, not receipt-specific
- No entity extraction
- Cost: $1.50 per 1,000 images
- Accuracy: 70-80% for receipts

#### B. AWS Textract
- Receipt-specific features (AnalyzeExpense)
- Extracts key-value pairs
- Cost: $0.015 per page (10x more expensive)
- Accuracy: 85-90% for receipts

#### C. Azure Form Recognizer
- Pre-built receipt model
- Good accuracy (88-92%)
- Cost: $0.01 per page
- Vendor lock-in

#### D. Veryfi, Taggun, OCR.space (Specialized)
- Receipt-specific APIs
- High accuracy (90-95%)
- Expensive: $0.05-0.10 per receipt
- No control over model

---

## Recommended Architecture

### Phase 2A: LayoutLMv3 Fine-tuning (Recommended Start)

**Why**:
- Best accuracy/effort ratio
- Proven on receipt datasets
- Fast to train and deploy
- Good documentation

**Pipeline**:
```
Receipt Image
    ↓
Google Cloud Vision (OCR)
    ↓
Text + Bounding Boxes
    ↓
LayoutLMv3 Fine-tuned Model
    ↓
Structured Extraction
    ↓
Post-processing & Validation
```

**Implementation Plan**:
1. Collect 500 labeled receipts
2. Convert to LayoutLM format (tokens + bounding boxes)
3. Fine-tune `microsoft/layoutlmv3-base` for 10 epochs
4. Deploy via FastAPI
5. A/B test vs Google Vision baseline

**Expected Results**:
- 15-20% accuracy improvement over baseline
- <2s inference time (with GPU)
- 10x cost reduction ($0.0001 vs $0.0015 per image)

---

### Phase 2B: Donut (Future Alternative)

**When to Use**:
- After collecting 1,000+ labeled receipts
- If OCR failures are significant
- If handling rotated/degraded images

**Migration Path**:
- Can run in parallel with LayoutLMv3
- A/B test on subset of traffic
- Gradual rollout based on image quality

---

## Dataset Requirements

### For LayoutLMv3

**Minimum Viable Dataset**:
- Train: 300 receipts
- Validation: 100 receipts
- Test: 100 receipts
- **Total: 500 receipts**

**Optimal Dataset**:
- Train: 700 receipts
- Validation: 150 receipts
- Test: 150 receipts
- **Total: 1,000 receipts**

**Diversity Requirements**:
- Receipt types: Grocery (30%), Restaurant (25%), Gas (15%), Retail (15%), Other (15%)
- Image quality: High (40%), Medium (40%), Low (20%)
- Merchants: 50+ unique merchants
- Date range: Last 12 months

**Labeling Schema**:
```json
{
  "receipt_id": "uuid",
  "image_path": "s3://bucket/path.jpg",
  "ocr_results": {
    "text": "full ocr text",
    "tokens": [
      {"text": "Walmart", "bbox": [x, y, w, h], "label": "B-MERCHANT"},
      {"text": "Supercenter", "bbox": [x, y, w, h], "label": "I-MERCHANT"}
    ]
  },
  "labels": {
    "merchant_name": "Walmart Supercenter",
    "total_amount": 44.53,
    "purchase_date": "2024-12-05",
    "tax_amount": 2.50,
    "line_items": [...]
  }
}
```

---

## Training Infrastructure

### Option 1: Local Training (Budget)

**Requirements**:
- GPU: NVIDIA RTX 3060+ (12GB VRAM)
- RAM: 32GB
- Storage: 50GB for models + data

**Cost**: $0 (if GPU available)

**Time**:
- LayoutLMv3: 2-4 hours
- Donut: 8-12 hours

---

### Option 2: Google Colab (Recommended)

**Plan**: Colab Pro ($10/month)
- GPU: NVIDIA T4 (16GB)
- Session: 24 hours max
- Storage: Google Drive

**Cost**: $10-20 total for Phase 2

**Time**:
- LayoutLMv3: 3-5 hours
- Donut: 10-15 hours

---

### Option 3: Cloud GPU (Production)

**Providers**:
- AWS SageMaker: $0.526/hour (ml.g4dn.xlarge)
- Google Cloud AI Platform: $0.45/hour (n1-standard-4 + T4)
- Lambda Labs: $0.50/hour (RTX A6000)

**Cost**: $20-50 for complete training pipeline

**Best for**: Production retraining automation

---

## Evaluation Metrics

### Field-Level Metrics

**Exact Match Accuracy**:
- Merchant: % of receipts with exact merchant name match
- Total: % within $0.10 of true total
- Date: % of exact date matches

**Target**:
- Merchant: >90%
- Total: >95%
- Date: >90%

**Token-Level F1 (for line items)**:
- Precision: Correct extracted items / Total extracted items
- Recall: Correct extracted items / Total true items
- F1: Harmonic mean

**Target**: F1 > 0.80

---

### System-Level Metrics

**Perfect Extraction Rate**:
- % of receipts with ALL fields correct
- Target: >70%

**Partial Extraction Rate**:
- % of receipts with ≥80% fields correct
- Target: >90%

**Manual Review Rate**:
- % requiring human verification
- Target: <15%

---

## Comparison Matrix

| Model | Accuracy | Training Data | Training Time | Inference | Cost/Image | Recommendation |
|-------|----------|---------------|---------------|-----------|------------|----------------|
| **Google Vision + Regex** | 75% | 0 | 0 | 1-2s | $0.0015 | Baseline |
| **LayoutLMv3** | 93% | 500 | 3h | 100ms | $0.0001 | ⭐ START HERE |
| **Donut** | 91% | 1000 | 10h | 150ms | $0.0002 | Future |
| **Custom CNN+LSTM** | 82% | 500 | 6h | 50ms | $0.00005 | If GPU limited |
| **AWS Textract** | 88% | 0 | 0 | 2s | $0.015 | Too expensive |
| **Veryfi API** | 94% | 0 | 0 | 3s | $0.08 | 80x cost |

---

## Implementation Roadmap

### Week 1: Data Collection & Labeling
- [ ] Collect 500 receipt images (diverse sources)
- [ ] Set up Label Studio for annotation
- [ ] Create labeling guidelines document
- [ ] Hire/train annotators
- [ ] Complete 100 receipt labels (20% of target)

### Week 2: Data Preparation & Baseline
- [ ] Complete remaining 400 labels
- [ ] Convert to LayoutLM format
- [ ] Create train/val/test splits (70/15/15)
- [ ] Evaluate baseline (Google Vision + Regex)
- [ ] Document baseline metrics

### Week 3: Model Training
- [ ] Set up Google Colab with GPU
- [ ] Install Hugging Face Transformers
- [ ] Fine-tune LayoutLMv3 on training set
- [ ] Experiment tracking with MLflow
- [ ] Hyperparameter tuning (learning rate, batch size)

### Week 4: Deployment & Integration
- [ ] Build FastAPI serving endpoint
- [ ] Dockerize model service
- [ ] Integrate with Java backend
- [ ] A/B testing infrastructure
- [ ] Monitor accuracy in production

---

## Next Steps

1. **Set up Python ML environment** (requirements.txt, virtual env)
2. **Create dataset labeling workflow** (Label Studio + database integration)
3. **Implement data preprocessing** (OCR → LayoutLM format converter)
4. **Build training script** (Hugging Face Trainer + MLflow)
5. **Create model serving API** (FastAPI with inference endpoint)

---

## References

**Papers**:
- LayoutLMv3: https://arxiv.org/abs/2204.08387
- Donut: https://arxiv.org/abs/2111.15664
- LayoutLMv2: https://arxiv.org/abs/2012.14740

**Datasets**:
- SROIE 2019: https://rrc.cvc.uab.es/?ch=13
- CORD: https://github.com/clovaai/cord
- RVL-CDIP: https://adamharley.com/rvl-cdip/

**Tools**:
- Hugging Face Transformers: https://huggingface.co/docs/transformers
- Label Studio: https://labelstud.io/
- MLflow: https://mlflow.org/

---

**Last Updated**: December 18, 2025
**Next**: Python environment setup and data labeling workflow
