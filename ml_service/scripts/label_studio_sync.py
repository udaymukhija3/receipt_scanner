"""
Label Studio integration for receipt annotation

This script:
1. Exports unlabeled receipts to Label Studio format
2. Imports completed annotations back to PostgreSQL
3. Syncs annotation progress

Usage:
    # Export receipts to Label Studio
    python scripts/label_studio_sync.py export \
        --db-url postgresql://postgres:password@localhost:5432/receipt_db \
        --output data/label_studio/tasks.json \
        --limit 100

    # Import completed annotations
    python scripts/label_studio_sync.py import \
        --db-url postgresql://postgres:password@localhost:5432/receipt_db \
        --input data/label_studio/annotations.json

Setup Label Studio:
    1. Install: pip install label-studio
    2. Start: label-studio start
    3. Create project with ml_service/label_studio_config.xml
    4. Import tasks.json
    5. After labeling, export annotations and run import command
"""
import argparse
import json
from pathlib import Path
from typing import List, Dict
import psycopg2
from psycopg2.extras import RealDictCursor
from loguru import logger
from datetime import datetime


def export_to_label_studio(
    db_url: str,
    output_path: Path,
    limit: int = 100,
    skip_labeled: bool = True
):
    """
    Export unlabeled receipts to Label Studio JSON format

    Args:
        db_url: PostgreSQL connection string
        output_path: Output path for tasks.json
        limit: Maximum number of receipts to export
        skip_labeled: Skip receipts that already have labels
    """
    logger.info(f"Exporting receipts to Label Studio format: {output_path}")

    conn = psycopg2.connect(db_url)
    cursor = conn.cursor(cursor_factory=RealDictCursor)

    # Query for unlabeled receipts
    if skip_labeled:
        query = """
        SELECT r.id, r.image_url, r.raw_ocr_text, r.created_at
        FROM receipts r
        LEFT JOIN receipt_labels rl ON r.id = rl.receipt_id
        WHERE rl.receipt_id IS NULL
          AND r.status = 'COMPLETED'
          AND r.raw_ocr_text IS NOT NULL
        ORDER BY r.created_at DESC
        LIMIT %s
        """
    else:
        query = """
        SELECT r.id, r.image_url, r.raw_ocr_text, r.created_at
        FROM receipts r
        WHERE r.status = 'COMPLETED'
          AND r.raw_ocr_text IS NOT NULL
        ORDER BY r.created_at DESC
        LIMIT %s
        """

    cursor.execute(query, (limit,))
    receipts = cursor.fetchall()

    logger.info(f"Found {len(receipts)} receipts to export")

    # Convert to Label Studio format
    tasks = []
    for receipt in receipts:
        task = {
            "data": {
                "image_url": receipt['image_url'],
                "ocr_text": receipt['raw_ocr_text'],
                "receipt_id": receipt['id']
            },
            "meta": {
                "created_at": receipt['created_at'].isoformat() if receipt['created_at'] else None
            }
        }
        tasks.append(task)

    # Save to file
    output_path.parent.mkdir(parents=True, exist_ok=True)
    with open(output_path, 'w') as f:
        json.dump(tasks, f, indent=2)

    logger.info(f"Exported {len(tasks)} tasks to {output_path}")

    cursor.close()
    conn.close()

    print("\n" + "=" * 70)
    print("LABEL STUDIO EXPORT COMPLETE")
    print("=" * 70)
    print(f"Exported: {len(tasks)} receipts")
    print(f"Output: {output_path}")
    print("\nNext steps:")
    print("1. Start Label Studio: label-studio start")
    print("2. Create new project with ml_service/label_studio_config.xml")
    print(f"3. Import tasks from: {output_path}")
    print("4. Start labeling!")
    print("5. Export annotations when done")
    print("6. Run: python scripts/label_studio_sync.py import --input <annotations.json>")
    print("=" * 70 + "\n")


def import_from_label_studio(
    db_url: str,
    input_path: Path,
    dry_run: bool = False
):
    """
    Import completed annotations from Label Studio to PostgreSQL

    Args:
        db_url: PostgreSQL connection string
        input_path: Path to Label Studio export JSON
        dry_run: If True, don't actually insert into database
    """
    logger.info(f"Importing annotations from Label Studio: {input_path}")

    if not input_path.exists():
        logger.error(f"Input file not found: {input_path}")
        return

    # Load annotations
    with open(input_path, 'r') as f:
        annotations = json.load(f)

    logger.info(f"Loaded {len(annotations)} annotations")

    conn = psycopg2.connect(db_url)
    cursor = conn.cursor()

    imported_count = 0
    skipped_count = 0

    for annotation in annotations:
        try:
            # Extract data
            receipt_id = annotation['data']['receipt_id']

            # Get annotation results (Label Studio exports the latest annotation)
            if 'annotations' not in annotation or len(annotation['annotations']) == 0:
                logger.warning(f"No annotations found for receipt {receipt_id}")
                skipped_count += 1
                continue

            result = annotation['annotations'][0]['result']

            # Parse labeled data
            labeled_data = {}
            line_items = []

            for item in result:
                value = item.get('value', {})
                from_name = item.get('from_name')

                if from_name == 'merchant_name':
                    labeled_data['merchant_name'] = value.get('text', [''])[0]
                elif from_name == 'total_amount':
                    labeled_data['total_amount'] = value.get('number')
                elif from_name == 'purchase_date':
                    labeled_data['purchase_date'] = value.get('datetime')
                elif from_name == 'tax_amount':
                    labeled_data['tax_amount'] = value.get('number')
                elif from_name == 'line_items':
                    # Parse line items (this depends on Label Studio export format)
                    # This is a simplified version
                    items = value.get('items', [])
                    for li in items:
                        line_items.append({
                            'description': li.get('item_description'),
                            'quantity': li.get('item_quantity', 1),
                            'unit_price': li.get('item_unit_price'),
                            'total_price': li.get('item_total_price')
                        })

            # Insert into receipt_labels
            if not dry_run:
                # Check if label already exists
                cursor.execute(
                    "SELECT id FROM receipt_labels WHERE receipt_id = %s",
                    (receipt_id,)
                )
                existing = cursor.fetchone()

                if existing:
                    # Update existing label
                    cursor.execute("""
                        UPDATE receipt_labels
                        SET labeled_merchant_name = %s,
                            labeled_total_amount = %s,
                            labeled_purchase_date = %s,
                            labeled_tax_amount = %s,
                            labeled_by = %s,
                            labeled_at = NOW()
                        WHERE receipt_id = %s
                    """, (
                        labeled_data.get('merchant_name'),
                        labeled_data.get('total_amount'),
                        labeled_data.get('purchase_date'),
                        labeled_data.get('tax_amount'),
                        'label_studio',
                        receipt_id
                    ))
                    logger.info(f"Updated label for receipt {receipt_id}")
                else:
                    # Insert new label
                    cursor.execute("""
                        INSERT INTO receipt_labels (
                            receipt_id,
                            labeled_merchant_name,
                            labeled_total_amount,
                            labeled_purchase_date,
                            labeled_tax_amount,
                            labeled_by,
                            labeled_at
                        ) VALUES (%s, %s, %s, %s, %s, %s, NOW())
                    """, (
                        receipt_id,
                        labeled_data.get('merchant_name'),
                        labeled_data.get('total_amount'),
                        labeled_data.get('purchase_date'),
                        labeled_data.get('tax_amount'),
                        'label_studio'
                    ))
                    logger.info(f"Inserted label for receipt {receipt_id}")

                # Insert line items
                for li in line_items:
                    cursor.execute("""
                        INSERT INTO receipt_line_item_labels (
                            receipt_id,
                            labeled_description,
                            labeled_quantity,
                            labeled_unit_price,
                            labeled_total_price,
                            labeled_by,
                            labeled_at
                        ) VALUES (%s, %s, %s, %s, %s, %s, NOW())
                    """, (
                        receipt_id,
                        li.get('description'),
                        li.get('quantity'),
                        li.get('unit_price'),
                        li.get('total_price'),
                        'label_studio'
                    ))

                conn.commit()
                imported_count += 1
            else:
                logger.info(f"[DRY RUN] Would import label for receipt {receipt_id}")
                imported_count += 1

        except Exception as e:
            logger.error(f"Failed to import annotation for receipt {receipt_id}: {e}")
            skipped_count += 1
            continue

    cursor.close()
    conn.close()

    print("\n" + "=" * 70)
    print("LABEL STUDIO IMPORT COMPLETE")
    print("=" * 70)
    print(f"Imported: {imported_count} annotations")
    print(f"Skipped: {skipped_count} annotations")
    if dry_run:
        print("\n[DRY RUN] No data was actually inserted")
    print("\nNext steps:")
    print("1. Run: python scripts/export_training_data.py to export labeled data")
    print("2. Run: python scripts/prepare_dataset.py to prepare training data")
    print("3. Run: python scripts/train.py to train the model")
    print("=" * 70 + "\n")


def show_progress(db_url: str):
    """Show labeling progress statistics"""
    conn = psycopg2.connect(db_url)
    cursor = conn.cursor()

    # Total receipts
    cursor.execute("SELECT COUNT(*) FROM receipts WHERE status = 'COMPLETED'")
    total_receipts = cursor.fetchone()[0]

    # Labeled receipts
    cursor.execute("SELECT COUNT(DISTINCT receipt_id) FROM receipt_labels")
    labeled_receipts = cursor.fetchone()[0]

    # Labeled with line items
    cursor.execute("""
        SELECT COUNT(DISTINCT rl.receipt_id)
        FROM receipt_labels rl
        INNER JOIN receipt_line_item_labels li ON rl.receipt_id = li.receipt_id
    """)
    with_line_items = cursor.fetchone()[0]

    # Recent labels
    cursor.execute("""
        SELECT COUNT(*)
        FROM receipt_labels
        WHERE labeled_at > NOW() - INTERVAL '7 days'
    """)
    recent_labels = cursor.fetchone()[0]

    cursor.close()
    conn.close()

    print("\n" + "=" * 70)
    print("LABELING PROGRESS")
    print("=" * 70)
    print(f"Total receipts: {total_receipts}")
    print(f"Labeled receipts: {labeled_receipts} ({labeled_receipts / max(1, total_receipts) * 100:.1f}%)")
    print(f"With line items: {with_line_items} ({with_line_items / max(1, labeled_receipts) * 100:.1f}% of labeled)")
    print(f"Labeled this week: {recent_labels}")
    print("\nTarget: 500 labeled receipts for MVP")
    print(f"Progress: {labeled_receipts}/500 ({labeled_receipts / 5:.1f}%)")
    print(f"Remaining: {max(0, 500 - labeled_receipts)} receipts")
    print("=" * 70 + "\n")


def main():
    parser = argparse.ArgumentParser(description="Label Studio integration for receipt annotation")
    subparsers = parser.add_subparsers(dest='command', help='Command to run')

    # Export command
    export_parser = subparsers.add_parser('export', help='Export receipts to Label Studio')
    export_parser.add_argument('--db-url', type=str, required=True, help='PostgreSQL connection URL')
    export_parser.add_argument('--output', type=str, required=True, help='Output JSON file path')
    export_parser.add_argument('--limit', type=int, default=100, help='Max receipts to export')
    export_parser.add_argument('--include-labeled', action='store_true', help='Include already labeled receipts')

    # Import command
    import_parser = subparsers.add_parser('import', help='Import annotations from Label Studio')
    import_parser.add_argument('--db-url', type=str, required=True, help='PostgreSQL connection URL')
    import_parser.add_argument('--input', type=str, required=True, help='Input JSON file path')
    import_parser.add_argument('--dry-run', action='store_true', help='Dry run (do not insert into DB)')

    # Progress command
    progress_parser = subparsers.add_parser('progress', help='Show labeling progress')
    progress_parser.add_argument('--db-url', type=str, required=True, help='PostgreSQL connection URL')

    args = parser.parse_args()

    if args.command == 'export':
        export_to_label_studio(
            db_url=args.db_url,
            output_path=Path(args.output),
            limit=args.limit,
            skip_labeled=not args.include_labeled
        )
    elif args.command == 'import':
        import_from_label_studio(
            db_url=args.db_url,
            input_path=Path(args.input),
            dry_run=args.dry_run
        )
    elif args.command == 'progress':
        show_progress(db_url=args.db_url)
    else:
        parser.print_help()


if __name__ == '__main__':
    main()
