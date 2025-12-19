# Quick Start: ML-Enhanced Receipt Scanner

Get the production-ready ML system running in 5 minutes.

---

## Prerequisites

- Docker & Docker Compose
- Java 21+
- Maven 3.9+
- (Optional) Google Cloud Platform account with Vision API enabled

---

## Option 1: Quick Start (Mock OCR - No GCP Required)

Perfect for development and testing without external dependencies.

### 1. Start Infrastructure

```bash
docker-compose up -d
```

This starts:
- PostgreSQL on port 5432
- MinIO (S3) on port 9000

### 2. Run the Application

```bash
mvn spring-boot:run
```

### 3. Verify It's Working

```bash
# Health check
curl http://localhost:8080/actuator/health

# Should return:
# {"status":"UP"}

# Check metrics endpoint
curl http://localhost:8080/actuator/prometheus | grep receipt

# Should show OCR metrics (using mock data)
```

### 4. Upload a Test Receipt

```bash
curl -X POST http://localhost:8080/api/receipts/upload \
  -F "userId=1" \
  -F "file=@/path/to/receipt-image.jpg"
```

**Response:**
```json
{
  "id": 1,
  "status": "PENDING",
  "message": "Receipt uploaded successfully"
}
```

### 5. Check Processing Result

Wait 2-3 seconds, then:

```bash
curl http://localhost:8080/api/receipts?userId=1
```

**Look for:**
- `status`: "COMPLETED" or "NEEDS_REVIEW"
- `merchantName`: Extracted merchant name
- `totalAmount`: Extracted total
- `rawOcrText`: Full OCR output (mock in this mode)

### 6. View ML Metrics

```bash
# Field-level confidence
curl http://localhost:8080/actuator/metrics/receipt.extraction.confidence | json_pp

# Extraction success rate
curl http://localhost:8080/actuator/metrics/receipt.extraction.success | json_pp

# Processing time
curl http://localhost:8080/actuator/metrics/receipt.processing.duration | json_pp
```

### 7. Check Error Tracking

```bash
# Connect to database
docker exec -it receipt-scanner-postgres-1 psql -U postgres receipt_db

# Query extraction errors
SELECT error_category, error_type, COUNT(*)
FROM extraction_errors
GROUP BY error_category, error_type;

# Query receipts needing review
SELECT id, merchant_name, status
FROM receipts
WHERE status = 'NEEDS_REVIEW';
```

---

## Option 2: Production Mode (Real Google Cloud Vision OCR)

### Prerequisites

1. **Google Cloud Platform Account**
2. **Enable Vision API**: https://console.cloud.google.com/apis/library/vision.googleapis.com
3. **Create Service Account**:
   - Go to: https://console.cloud.google.com/iam-admin/serviceaccounts
   - Create service account with "Cloud Vision API User" role
   - Create JSON key and download

### Setup Steps

### 1. Configure Google Cloud Credentials

```bash
export GOOGLE_APPLICATION_CREDENTIALS="/path/to/your-service-account-key.json"
```

### 2. Enable Real OCR

Edit `src/main/resources/application.properties`:

```properties
ocr.google-vision.enabled=true
```

### 3. Start Infrastructure

```bash
docker-compose up -d
```

### 4. Run Application

```bash
mvn spring-boot:run
```

### 5. Test Real OCR

```bash
curl -X POST http://localhost:8080/api/receipts/upload \
  -F "userId=1" \
  -F "file=@real-receipt.jpg"
```

**Expected:**
- Processing takes 2-4 seconds (real OCR API call)
- Confidence scores reflect actual OCR quality
- Text extraction from your actual receipt image

### 6. Monitor Real Performance

```bash
# Check OCR confidence (will be realistic now)
curl http://localhost:8080/actuator/metrics/receipt.extraction.confidence

# Check processing time (includes network latency to Google)
curl http://localhost:8080/actuator/metrics/receipt.ocr.duration
```

---

## Understanding the Output

### Receipt Status Meanings

| Status | Meaning | Action Required |
|--------|---------|-----------------|
| `PENDING` | Just uploaded, not processed yet | Wait 2-5 seconds |
| `PROCESSING` | OCR in progress | Wait |
| `COMPLETED` | Successfully extracted, high confidence | None |
| `NEEDS_REVIEW` | Low confidence extraction | Manual verification recommended |
| `FAILED` | OCR or processing error | Check logs |

### Confidence Score Interpretation

| Score | Quality | Recommendation |
|-------|---------|----------------|
| 0.90 - 1.00 | Excellent | Trust fully |
| 0.80 - 0.89 | Good | Generally reliable |
| 0.70 - 0.79 | Fair | Spot-check recommended |
| 0.00 - 0.69 | Poor | Manual review required |

### Validation Issues

| Issue Type | Meaning | Example |
|------------|---------|---------|
| `LOW_CONFIDENCE` | OCR confidence below threshold | Merchant confidence 0.65 < 0.75 |
| `NOT_FOUND` | Field not extracted | Total amount missing |
| `MATH_MISMATCH` | Line items don't sum to total | Items sum to $50, total is $60 |
| `FUTURE_DATE` | Receipt date is in the future | Date: 2026-01-01 |
| `INVALID_LENGTH` | Field too short/long | Merchant name: "A" |

---

## Metrics Dashboard Setup (Optional)

### Prometheus + Grafana

1. **Add to docker-compose.yml:**

```yaml
prometheus:
  image: prom/prometheus
  ports:
    - "9090:9090"
  volumes:
    - ./prometheus.yml:/etc/prometheus/prometheus.yml

grafana:
  image: grafana/grafana
  ports:
    - "3000:3000"
  environment:
    - GF_SECURITY_ADMIN_PASSWORD=admin
```

2. **Create prometheus.yml:**

```yaml
global:
  scrape_interval: 15s

scrape_configs:
  - job_name: 'receipt-scanner'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['host.docker.internal:8080']
```

3. **Start Dashboard:**

```bash
docker-compose up -d prometheus grafana
```

4. **Access:**
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3000 (admin/admin)

5. **Import Dashboard:**
- Add Prometheus datasource: http://prometheus:9090
- Create dashboard with queries:
  - `receipt_extraction_confidence{field="merchant"}` - Merchant confidence
  - `rate(receipt_extraction_success_total[5m])` - Success rate
  - `histogram_quantile(0.95, rate(receipt_processing_duration_bucket[5m]))` - p95 latency

---

## Troubleshooting

### Issue: "OCR failed with error"

**Check:**
```bash
# View logs
docker logs -f receipt-scanner-app

# Common causes:
# 1. Google Cloud credentials not set
echo $GOOGLE_APPLICATION_CREDENTIALS

# 2. Vision API not enabled
# Go to: https://console.cloud.google.com/apis/library/vision.googleapis.com

# 3. Service account lacks permissions
# Add "Cloud Vision API User" role
```

### Issue: "Receipt status stuck on PENDING"

**Check async processing:**
```bash
# Check logs for errors
docker logs -f receipt-scanner-app | grep "ReceiptProcessor"

# Check database
docker exec -it receipt-scanner-postgres-1 psql -U postgres receipt_db
SELECT id, status, updated_at FROM receipts ORDER BY id DESC LIMIT 10;
```

### Issue: "Low confidence scores"

**Expected for:**
- Blurry images
- Crumpled receipts
- Faded thermal paper
- Poor lighting

**Solutions:**
- Retake photo with better lighting
- Use higher resolution image
- Flatten receipt before scanning

### Issue: "Math mismatch validation error"

**Common causes:**
- Line items not fully extracted (parser limitation)
- Tax calculation differences
- Discounts not captured

**Resolution:**
- This is a known limitation in Phase 1
- Will be improved in Phase 2 with ML-based line item extraction

---

## Development Workflow

### Adding New Validation Rules

1. Edit `EnhancedParsingEngine.java`
2. Add validation check in `parse()` method
3. Add validation issue to list
4. Rebuild and test

### Adding New Metrics

1. Edit `OcrMetricsCollector.java`
2. Add metric definition in constructor
3. Call metric recording method
4. View in `/actuator/prometheus`

### Testing Error Tracking

```java
// In a service or controller
@Autowired
private ErrorTrackingService errorTrackingService;

// Get error analysis
ErrorAnalysisReport report = errorTrackingService.getErrorAnalysis(
    LocalDateTime.now().minusDays(7)
);
log.info("Errors last 7 days: {}", report.getTotalErrors());
```

---

## API Endpoints Reference

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/receipts/upload` | POST | Upload receipt image |
| `/api/receipts` | GET | List receipts (query: ?userId=X) |
| `/api/receipts/{id}` | GET | Get single receipt |
| `/actuator/health` | GET | Health check |
| `/actuator/metrics` | GET | List all metrics |
| `/actuator/prometheus` | GET | Prometheus-format metrics |

---

## Database Access

```bash
# Connect to PostgreSQL
docker exec -it receipt-scanner-postgres-1 psql -U postgres receipt_db

# Useful queries

# 1. Recent receipts with status
SELECT id, merchant_name, total_amount, status, created_at
FROM receipts
ORDER BY created_at DESC
LIMIT 10;

# 2. Receipts needing review
SELECT * FROM receipts WHERE status = 'NEEDS_REVIEW';

# 3. Error analysis
SELECT error_category, error_type, COUNT(*) as count
FROM extraction_errors
WHERE created_at > NOW() - INTERVAL '1 day'
GROUP BY error_category, error_type
ORDER BY count DESC;

# 4. Dataset labels (for ML training)
SELECT r.id, r.merchant_name, rl.labeled_merchant_name, rl.verified
FROM receipts r
LEFT JOIN receipt_labels rl ON r.id = rl.receipt_id
LIMIT 10;
```

---

## Next Steps

1. **Collect Real Data**: Upload 50-100 receipts to build initial dataset
2. **Label Ground Truth**: Use database to create labels for training
3. **Monitor Metrics**: Watch Prometheus for patterns
4. **Analyze Errors**: Query `extraction_errors` to find improvements
5. **Phase 2**: Train custom ML model for better accuracy

---

## Getting Help

**Documentation:**
- Phase 1 Implementation: `docs/PHASE_1_IMPLEMENTATION.md`
- ML System Assessment: `docs/ML_SYSTEM_ASSESSMENT.md`
- README: `README.md`

**Logs:**
```bash
# Application logs
docker logs -f receipt-scanner-app

# Database logs
docker logs -f receipt-scanner-postgres-1
```

**Health Checks:**
```bash
# Application
curl http://localhost:8080/actuator/health

# Database
docker exec receipt-scanner-postgres-1 pg_isready

# MinIO
curl http://localhost:9000/minio/health/live
```

---

## Production Deployment Checklist

Before deploying to production:

- [ ] Enable Google Cloud Vision (`ocr.google-vision.enabled=true`)
- [ ] Set `GOOGLE_APPLICATION_CREDENTIALS` environment variable
- [ ] Configure production database (not localhost)
- [ ] Set up MinIO/S3 with proper IAM policies
- [ ] Enable HTTPS
- [ ] Implement authentication (JWT)
- [ ] Set up Prometheus + Grafana
- [ ] Configure alerts for low accuracy
- [ ] Set up backup schedule for PostgreSQL
- [ ] Review and adjust confidence thresholds
- [ ] Load test with 100+ concurrent uploads

---

**Happy Scanning! 🧾**
