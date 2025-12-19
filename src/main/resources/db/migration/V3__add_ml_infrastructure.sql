-- Add NEEDS_REVIEW status support
-- Note: PostgreSQL doesn't support adding enum values in migrations directly
-- This is handled at the application level in ReceiptStatus.java

-- Create table for storing ground truth labels for ML training
CREATE TABLE receipt_labels (
    id BIGSERIAL PRIMARY KEY,
    receipt_id BIGINT NOT NULL REFERENCES receipts(id) ON DELETE CASCADE,

    -- Ground truth fields
    labeled_merchant_name VARCHAR(255),
    labeled_total_amount DECIMAL(10, 2),
    labeled_purchase_date DATE,
    labeled_tax_amount DECIMAL(10, 2),

    -- Labeling metadata
    annotator_id VARCHAR(100),
    annotation_time_seconds INTEGER,
    verified BOOLEAN DEFAULT FALSE,
    verification_by VARCHAR(100),
    verification_at TIMESTAMP,

    -- Quality metrics
    label_quality_score DECIMAL(3, 2), -- 0.00 to 1.00
    needs_reannotation BOOLEAN DEFAULT FALSE,

    -- Notes from annotator
    notes TEXT,

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    UNIQUE(receipt_id)
);

CREATE INDEX idx_receipt_labels_receipt_id ON receipt_labels(receipt_id);
CREATE INDEX idx_receipt_labels_verified ON receipt_labels(verified);
CREATE INDEX idx_receipt_labels_annotator_id ON receipt_labels(annotator_id);

-- Create table for storing line item labels
CREATE TABLE receipt_line_item_labels (
    id BIGSERIAL PRIMARY KEY,
    receipt_label_id BIGINT NOT NULL REFERENCES receipt_labels(id) ON DELETE CASCADE,

    -- Line item details
    description VARCHAR(500) NOT NULL,
    quantity INTEGER DEFAULT 1,
    unit_price DECIMAL(10, 2),
    total_price DECIMAL(10, 2) NOT NULL,
    category VARCHAR(100),

    -- Confidence/quality
    confidence DECIMAL(3, 2), -- 0.00 to 1.00

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_line_item_labels_receipt_label_id ON receipt_line_item_labels(receipt_label_id);

-- Create table for tracking extraction errors for analysis
CREATE TABLE extraction_errors (
    id BIGSERIAL PRIMARY KEY,
    receipt_id BIGINT NOT NULL REFERENCES receipts(id) ON DELETE CASCADE,

    -- Error categorization
    error_category VARCHAR(50) NOT NULL, -- OCR, PARSING, VALIDATION, SYSTEM
    error_type VARCHAR(100) NOT NULL, -- TEXT_NOT_DETECTED, MERCHANT_NOT_FOUND, etc.
    error_message TEXT,

    -- Error context (stored as JSONB for flexibility)
    error_context JSONB,

    -- Flags
    requires_human_review BOOLEAN DEFAULT FALSE,
    resolved BOOLEAN DEFAULT FALSE,
    resolution_notes TEXT,

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP
);

CREATE INDEX idx_extraction_errors_receipt_id ON extraction_errors(receipt_id);
CREATE INDEX idx_extraction_errors_category ON extraction_errors(error_category);
CREATE INDEX idx_extraction_errors_type ON extraction_errors(error_type);
CREATE INDEX idx_extraction_errors_requires_review ON extraction_errors(requires_human_review);
CREATE INDEX idx_extraction_errors_created_at ON extraction_errors(created_at DESC);

-- Create table for model performance tracking
CREATE TABLE model_performance_snapshots (
    id BIGSERIAL PRIMARY KEY,
    model_version VARCHAR(50) NOT NULL,
    snapshot_date DATE NOT NULL,

    -- Aggregate metrics
    receipts_processed INTEGER NOT NULL DEFAULT 0,
    merchant_accuracy DECIMAL(5, 4), -- e.g., 0.9234 = 92.34%
    total_accuracy DECIMAL(5, 4),
    date_accuracy DECIMAL(5, 4),
    line_items_f1 DECIMAL(5, 4),

    -- Latency metrics (in milliseconds)
    p50_latency_ms INTEGER,
    p95_latency_ms INTEGER,
    p99_latency_ms INTEGER,

    -- Error metrics
    error_rate DECIMAL(5, 4),
    manual_review_rate DECIMAL(5, 4),

    -- Top errors (stored as JSONB array)
    top_error_types JSONB,

    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    UNIQUE(model_version, snapshot_date)
);

CREATE INDEX idx_model_performance_snapshot_date ON model_performance_snapshots(snapshot_date DESC);
CREATE INDEX idx_model_performance_model_version ON model_performance_snapshots(model_version);

-- Create table for dataset splits (train/val/test)
CREATE TABLE dataset_splits (
    id BIGSERIAL PRIMARY KEY,
    receipt_id BIGINT NOT NULL REFERENCES receipts(id) ON DELETE CASCADE,
    dataset_version VARCHAR(50) NOT NULL DEFAULT 'v1.0',
    split_type VARCHAR(20) NOT NULL, -- TRAIN, VALIDATION, TEST

    -- Metadata for stratification
    receipt_type VARCHAR(50), -- grocery, restaurant, gas_station, retail, etc.
    image_quality VARCHAR(20), -- high, medium, low

    assigned_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    UNIQUE(receipt_id, dataset_version)
);

CREATE INDEX idx_dataset_splits_receipt_id ON dataset_splits(receipt_id);
CREATE INDEX idx_dataset_splits_split_type ON dataset_splits(split_type);
CREATE INDEX idx_dataset_splits_dataset_version ON dataset_splits(dataset_version);

-- Create table for experiment tracking (lightweight MLflow alternative)
CREATE TABLE ml_experiments (
    id BIGSERIAL PRIMARY KEY,
    experiment_name VARCHAR(200) NOT NULL,
    model_type VARCHAR(100), -- e.g., "LayoutLMv3", "Regex-based", "Google Vision"
    model_version VARCHAR(50),

    -- Hyperparameters (stored as JSONB)
    hyperparameters JSONB,

    -- Training metadata
    dataset_version VARCHAR(50),
    training_samples INTEGER,
    validation_samples INTEGER,
    test_samples INTEGER,

    -- Results
    validation_metrics JSONB, -- {"merchant_f1": 0.92, "total_mae": 0.15, ...}
    test_metrics JSONB,

    -- Status
    status VARCHAR(50), -- RUNNING, COMPLETED, FAILED
    started_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,

    -- Notes
    notes TEXT
);

CREATE INDEX idx_ml_experiments_model_version ON ml_experiments(model_version);
CREATE INDEX idx_ml_experiments_status ON ml_experiments(status);
CREATE INDEX idx_ml_experiments_started_at ON ml_experiments(started_at DESC);

COMMENT ON TABLE receipt_labels IS 'Ground truth labels for supervised learning';
COMMENT ON TABLE extraction_errors IS 'Tracks all extraction errors for error analysis and model improvement';
COMMENT ON TABLE model_performance_snapshots IS 'Daily snapshots of model performance metrics';
COMMENT ON TABLE dataset_splits IS 'Manages train/validation/test splits for ML experiments';
COMMENT ON TABLE ml_experiments IS 'Tracks ML experiments and their results';
