"""
Export training data from PostgreSQL to JSON format for ML training

Usage:
    python scripts/export_training_data.py --output data/raw/receipts.jsonl
"""
import argparse
import json
from pathlib import Path
from typing import List, Dict
import psycopg2
from psycopg2.extras import RealDictCursor
from loguru import logger
import os
from datetime import datetime


def connect_to_database(db_url: str = None):
    """Connect to PostgreSQL database"""
    if db_url is None:
        db_url = os.getenv(
            'DATABASE_URL',
            'postgresql://postgres:password@localhost:5432/receipt_db'
        )

    try:
        conn = psycopg2.connect(db_url)
        logger.info(f"Connected to database successfully")
        return conn
    except Exception as e:
        logger.error(f"Failed to connect to database: {e}")
        raise


def export_receipts_with_labels(conn, output_path: Path):
    """
    Export receipts that have ground truth labels

    Queries receipts + receipt_labels tables and exports in format:
    {
        "receipt_id": 1,
        "image_url": "s3://...",
        "raw_ocr_text": "Walmart Supercenter...",
        "labels": {
            "merchant_name": "Walmart Supercenter",
            "total_amount": 44.53,
            "purchase_date": "2024-12-05",
            "tax_amount": 2.50,
            "line_items": [...]
        }
    }
    """
    cursor = conn.cursor(cursor_factory=RealDictCursor)

    # Query receipts with labels
    query = """
    SELECT
        r.id as receipt_id,
        r.image_url,
        r.raw_ocr_text,
        r.merchant_name as extracted_merchant,
        r.total_amount as extracted_total,
        r.purchase_date as extracted_date,
        rl.labeled_merchant_name,
        rl.labeled_total_amount,
        rl.labeled_purchase_date,
        rl.labeled_tax_amount,
        rl.verified,
        rl.annotator_id,
        rl.label_quality_score,
        r.created_at
    FROM receipts r
    INNER JOIN receipt_labels rl ON r.id = rl.receipt_id
    WHERE r.raw_ocr_text IS NOT NULL
    ORDER BY r.id;
    """

    cursor.execute(query)
    receipts = cursor.fetchall()

    logger.info(f"Found {len(receipts)} labeled receipts")

    # Query line item labels for each receipt
    line_items_query = """
    SELECT
        description,
        quantity,
        unit_price,
        total_price,
        category,
        confidence
    FROM receipt_line_item_labels
    WHERE receipt_label_id = (
        SELECT id FROM receipt_labels WHERE receipt_id = %s
    )
    ORDER BY id;
    """

    exported_count = 0
    output_path.parent.mkdir(parents=True, exist_ok=True)

    with open(output_path, 'w') as f:
        for receipt in receipts:
            # Get line items
            cursor.execute(line_items_query, (receipt['receipt_id'],))
            line_items = cursor.fetchall()

            # Build export format
            export_data = {
                'receipt_id': receipt['receipt_id'],
                'image_url': receipt['image_url'],
                'raw_ocr_text': receipt['raw_ocr_text'],
                'extracted': {
                    'merchant': receipt['extracted_merchant'],
                    'total': float(receipt['extracted_total']) if receipt['extracted_total'] else None,
                    'date': receipt['extracted_date'].isoformat() if receipt['extracted_date'] else None
                },
                'labels': {
                    'merchant_name': receipt['labeled_merchant_name'],
                    'total_amount': float(receipt['labeled_total_amount']) if receipt['labeled_total_amount'] else None,
                    'purchase_date': receipt['labeled_purchase_date'].isoformat() if receipt['labeled_purchase_date'] else None,
                    'tax_amount': float(receipt['labeled_tax_amount']) if receipt['labeled_tax_amount'] else None,
                    'line_items': [
                        {
                            'description': item['description'],
                            'quantity': item['quantity'],
                            'unit_price': float(item['unit_price']) if item['unit_price'] else None,
                            'total_price': float(item['total_price']),
                            'category': item['category']
                        }
                        for item in line_items
                    ]
                },
                'metadata': {
                    'verified': receipt['verified'],
                    'annotator_id': receipt['annotator_id'],
                    'quality_score': float(receipt['label_quality_score']) if receipt['label_quality_score'] else None,
                    'created_at': receipt['created_at'].isoformat()
                }
            }

            # Write as JSON line
            f.write(json.dumps(export_data) + '\n')
            exported_count += 1

    cursor.close()
    logger.info(f"Exported {exported_count} receipts to {output_path}")

    return exported_count


def export_unlabeled_receipts(conn, output_path: Path, limit: int = None):
    """
    Export receipts without labels for annotation

    These are receipts that have been processed but don't have ground truth yet.
    """
    cursor = conn.cursor(cursor_factory=RealDictCursor)

    query = """
    SELECT
        r.id as receipt_id,
        r.image_url,
        r.raw_ocr_text,
        r.merchant_name as extracted_merchant,
        r.total_amount as extracted_total,
        r.purchase_date as extracted_date,
        r.status,
        r.created_at
    FROM receipts r
    LEFT JOIN receipt_labels rl ON r.id = rl.receipt_id
    WHERE rl.id IS NULL
    AND r.raw_ocr_text IS NOT NULL
    AND r.status IN ('COMPLETED', 'NEEDS_REVIEW')
    ORDER BY r.created_at DESC
    """

    if limit:
        query += f" LIMIT {limit};"
    else:
        query += ";"

    cursor.execute(query)
    receipts = cursor.fetchall()

    logger.info(f"Found {len(receipts)} unlabeled receipts")

    output_path.parent.mkdir(parents=True, exist_ok=True)

    with open(output_path, 'w') as f:
        for receipt in receipts:
            export_data = {
                'receipt_id': receipt['receipt_id'],
                'image_url': receipt['image_url'],
                'raw_ocr_text': receipt['raw_ocr_text'],
                'extracted': {
                    'merchant': receipt['extracted_merchant'],
                    'total': float(receipt['extracted_total']) if receipt['extracted_total'] else None,
                    'date': receipt['extracted_date'].isoformat() if receipt['extracted_date'] else None
                },
                'status': receipt['status'],
                'created_at': receipt['created_at'].isoformat()
            }

            f.write(json.dumps(export_data) + '\n')

    cursor.close()
    logger.info(f"Exported {len(receipts)} unlabeled receipts to {output_path}")

    return len(receipts)


def generate_dataset_statistics(labeled_path: Path, unlabeled_path: Path = None):
    """Generate statistics about the dataset"""

    # Count labeled data
    with open(labeled_path, 'r') as f:
        labeled_data = [json.loads(line) for line in f]

    stats = {
        'labeled_count': len(labeled_data),
        'verified_count': sum(1 for r in labeled_data if r['metadata'].get('verified')),
        'with_line_items': sum(1 for r in labeled_data if r['labels'].get('line_items')),
        'merchants': len(set(r['labels']['merchant_name'] for r in labeled_data if r['labels'].get('merchant_name'))),
    }

    # Count unlabeled if provided
    if unlabeled_path and unlabeled_path.exists():
        with open(unlabeled_path, 'r') as f:
            unlabeled_data = [json.loads(line) for line in f]
        stats['unlabeled_count'] = len(unlabeled_data)

    # Calculate needs
    current = stats['labeled_count']
    stats['needs'] = {
        'for_mvp': max(0, 500 - current),
        'for_optimal': max(0, 1000 - current),
        'progress_percent': min(100, (current / 500) * 100)
    }

    return stats


def main():
    parser = argparse.ArgumentParser(description="Export training data from database")
    parser.add_argument('--output', type=str, default='data/raw', help='Output directory')
    parser.add_argument('--db-url', type=str, help='Database URL (default: from env)')
    parser.add_argument('--unlabeled-limit', type=int, help='Limit unlabeled export')

    args = parser.parse_args()

    output_dir = Path(args.output)
    output_dir.mkdir(parents=True, exist_ok=True)

    # Connect to database
    conn = connect_to_database(args.db_url)

    try:
        # Export labeled data
        labeled_path = output_dir / 'labeled_receipts.jsonl'
        labeled_count = export_receipts_with_labels(conn, labeled_path)

        # Export unlabeled data for annotation
        unlabeled_path = output_dir / 'unlabeled_receipts.jsonl'
        unlabeled_count = export_unlabeled_receipts(
            conn,
            unlabeled_path,
            limit=args.unlabeled_limit
        )

        # Generate statistics
        stats = generate_dataset_statistics(labeled_path, unlabeled_path)

        # Save statistics
        stats_path = output_dir / 'dataset_stats.json'
        with open(stats_path, 'w') as f:
            json.dump(stats, f, indent=2)

        # Print summary
        print("\n" + "=" * 60)
        print("DATASET EXPORT SUMMARY")
        print("=" * 60)
        print(f"Labeled receipts: {stats['labeled_count']}")
        print(f"  - Verified: {stats['verified_count']}")
        print(f"  - With line items: {stats['with_line_items']}")
        print(f"  - Unique merchants: {stats['merchants']}")
        print(f"Unlabeled receipts: {stats.get('unlabeled_count', 0)}")
        print(f"\nProgress to MVP (500 receipts): {stats['needs']['progress_percent']:.1f}%")
        print(f"Need {stats['needs']['for_mvp']} more receipts for MVP training")
        print(f"Need {stats['needs']['for_optimal']} more receipts for optimal training")
        print("=" * 60)
        print(f"\nFiles saved to: {output_dir}")
        print(f"  - {labeled_path.name}")
        print(f"  - {unlabeled_path.name}")
        print(f"  - {stats_path.name}")
        print("=" * 60)

    finally:
        conn.close()


if __name__ == '__main__':
    main()
