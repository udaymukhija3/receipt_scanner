"""
Data validation script for receipt training dataset

Checks for:
- Label quality and consistency
- Bounding box validity
- Data distribution
- Missing/corrupted data
- Dataset statistics

Usage:
    python scripts/validate_dataset.py --input data/processed
"""
import argparse
import json
from pathlib import Path
from typing import List, Dict, Tuple
from collections import defaultdict, Counter
from loguru import logger
import sys


# Expected label set
EXPECTED_LABELS = {
    "O",
    "B-MERCHANT", "I-MERCHANT",
    "B-TOTAL", "I-TOTAL",
    "B-DATE", "I-DATE",
    "B-TAX", "I-TAX",
    "B-ITEM", "I-ITEM",
    "B-PRICE", "I-PRICE"
}


class DatasetValidator:
    def __init__(self):
        self.errors = []
        self.warnings = []
        self.stats = defaultdict(int)

    def validate_sample(self, sample: Dict, index: int, split: str) -> bool:
        """Validate a single sample"""
        is_valid = True

        # Check required fields
        required_fields = ['receipt_id', 'words', 'boxes', 'ner_tags']
        for field in required_fields:
            if field not in sample:
                self.errors.append(f"[{split}:{index}] Missing required field: {field}")
                return False

        # Check data consistency
        words = sample['words']
        boxes = sample['boxes']
        ner_tags = sample['ner_tags']

        if not (len(words) == len(boxes) == len(ner_tags)):
            self.errors.append(
                f"[{split}:{index}] Length mismatch: words={len(words)}, boxes={len(boxes)}, ner_tags={len(ner_tags)}"
            )
            is_valid = False

        # Validate bounding boxes
        for i, box in enumerate(boxes):
            if not self._validate_bbox(box):
                self.errors.append(
                    f"[{split}:{index}] Invalid bounding box at word {i}: {box}"
                )
                is_valid = False

        # Validate NER tags
        for i, tag in enumerate(ner_tags):
            # Convert tag ID to label if it's an integer
            if isinstance(tag, int):
                # We'll validate the ID range later when we have label_map.json
                if tag < 0 or tag > 13:  # 13 labels total
                    self.errors.append(
                        f"[{split}:{index}] Invalid NER tag ID at word {i}: {tag}"
                    )
                    is_valid = False
            else:
                if tag not in EXPECTED_LABELS:
                    self.errors.append(
                        f"[{split}:{index}] Unknown NER tag at word {i}: {tag}"
                    )
                    is_valid = False

        # Check for empty words
        for i, word in enumerate(words):
            if not word or not word.strip():
                self.warnings.append(
                    f"[{split}:{index}] Empty word at index {i}"
                )

        # Statistics
        self.stats[f'{split}_samples'] += 1
        self.stats[f'{split}_total_words'] += len(words)

        # Count entity types
        entity_found = False
        for tag in ner_tags:
            if isinstance(tag, int):
                continue  # Skip for now
            if tag.startswith('B-'):
                entity_type = tag[2:]  # Remove 'B-'
                self.stats[f'{split}_entity_{entity_type}'] += 1
                entity_found = True

        if not entity_found:
            self.warnings.append(
                f"[{split}:{index}] No entities found in sample {sample.get('receipt_id')}"
            )

        return is_valid

    def _validate_bbox(self, box: List[int]) -> bool:
        """Validate bounding box format and values"""
        if not isinstance(box, list) or len(box) != 4:
            return False

        x0, y0, x1, y1 = box

        # Check all coordinates are in valid range (0-1000 for LayoutLM)
        if not all(0 <= coord <= 1000 for coord in box):
            return False

        # Check box is not degenerate
        if x1 <= x0 or y1 <= y0:
            return False

        return True

    def validate_split(self, split_path: Path, split_name: str) -> int:
        """Validate a dataset split"""
        logger.info(f"Validating {split_name} split: {split_path}")

        if not split_path.exists():
            self.errors.append(f"Split file not found: {split_path}")
            return 0

        valid_count = 0
        total_count = 0

        with open(split_path, 'r') as f:
            for i, line in enumerate(f):
                total_count += 1
                try:
                    sample = json.loads(line)
                    if self.validate_sample(sample, i, split_name):
                        valid_count += 1
                except json.JSONDecodeError as e:
                    self.errors.append(f"[{split_name}:{i}] JSON decode error: {e}")

        logger.info(f"{split_name}: {valid_count}/{total_count} valid samples")
        return valid_count

    def validate_label_distribution(self):
        """Check if label distribution is reasonable"""

        # Check if we have samples in all splits
        for split in ['train', 'val', 'test']:
            if self.stats[f'{split}_samples'] == 0:
                self.errors.append(f"No samples found in {split} split")

        # Check split ratios
        total_samples = sum(
            self.stats[f'{split}_samples'] for split in ['train', 'val', 'test']
        )

        if total_samples == 0:
            self.errors.append("No samples found in dataset")
            return

        train_ratio = self.stats['train_samples'] / total_samples
        val_ratio = self.stats['val_samples'] / total_samples
        test_ratio = self.stats['test_samples'] / total_samples

        logger.info(f"Split ratios - Train: {train_ratio:.2%}, Val: {val_ratio:.2%}, Test: {test_ratio:.2%}")

        # Warn if split ratios are unusual
        if train_ratio < 0.6 or train_ratio > 0.8:
            self.warnings.append(f"Unusual train ratio: {train_ratio:.2%} (expected 60-80%)")

        if val_ratio < 0.1 or val_ratio > 0.25:
            self.warnings.append(f"Unusual validation ratio: {val_ratio:.2%} (expected 10-25%)")

        # Check minimum sample counts
        if self.stats['train_samples'] < 100:
            self.warnings.append(
                f"Low training sample count: {self.stats['train_samples']} (recommended: 500+)"
            )

        if self.stats['val_samples'] < 20:
            self.warnings.append(
                f"Low validation sample count: {self.stats['val_samples']} (recommended: 50+)"
            )

        # Check entity distribution
        logger.info("\nEntity distribution:")
        for split in ['train', 'val', 'test']:
            logger.info(f"\n{split.upper()}:")
            for entity_type in ['MERCHANT', 'TOTAL', 'DATE', 'TAX', 'ITEM', 'PRICE']:
                count = self.stats.get(f'{split}_entity_{entity_type}', 0)
                logger.info(f"  {entity_type}: {count}")

                # Warn if critical entities are missing
                if entity_type in ['MERCHANT', 'TOTAL'] and count == 0:
                    self.warnings.append(
                        f"No {entity_type} entities found in {split} split"
                    )

    def print_summary(self):
        """Print validation summary"""
        print("\n" + "=" * 70)
        print("DATASET VALIDATION SUMMARY")
        print("=" * 70)

        # Overall stats
        print("\nDataset Statistics:")
        print(f"  Total samples: {sum(self.stats[f'{s}_samples'] for s in ['train', 'val', 'test'])}")
        print(f"  Train: {self.stats['train_samples']}")
        print(f"  Validation: {self.stats['val_samples']}")
        print(f"  Test: {self.stats['test_samples']}")
        print(f"  Avg words per sample: {sum(self.stats[f'{s}_total_words'] for s in ['train', 'val', 'test']) / max(1, sum(self.stats[f'{s}_samples'] for s in ['train', 'val', 'test'])):.1f}")

        # Errors
        if self.errors:
            print(f"\n❌ ERRORS FOUND: {len(self.errors)}")
            for error in self.errors[:20]:  # Show first 20
                print(f"  - {error}")
            if len(self.errors) > 20:
                print(f"  ... and {len(self.errors) - 20} more errors")
        else:
            print("\n✅ No errors found")

        # Warnings
        if self.warnings:
            print(f"\n⚠️  WARNINGS: {len(self.warnings)}")
            for warning in self.warnings[:20]:  # Show first 20
                print(f"  - {warning}")
            if len(self.warnings) > 20:
                print(f"  ... and {len(self.warnings) - 20} more warnings")
        else:
            print("\n✅ No warnings")

        # Recommendation
        print("\n" + "=" * 70)
        if len(self.errors) == 0:
            if len(self.warnings) == 0:
                print("✅ Dataset is ready for training!")
            else:
                print("⚠️  Dataset can be used for training, but consider addressing warnings")
        else:
            print("❌ Dataset has errors that must be fixed before training")

        print("=" * 70 + "\n")

        return len(self.errors) == 0


def main():
    parser = argparse.ArgumentParser(description="Validate receipt training dataset")
    parser.add_argument('--input', type=str, required=True, help='Path to processed data directory')
    parser.add_argument('--verbose', action='store_true', help='Show all warnings and errors')

    args = parser.parse_args()

    data_dir = Path(args.input)

    if not data_dir.exists():
        logger.error(f"Data directory not found: {data_dir}")
        sys.exit(1)

    validator = DatasetValidator()

    # Validate each split
    validator.validate_split(data_dir / 'train.jsonl', 'train')
    validator.validate_split(data_dir / 'val.jsonl', 'val')
    validator.validate_split(data_dir / 'test.jsonl', 'test')

    # Check label distribution
    validator.validate_label_distribution()

    # Print summary
    is_valid = validator.print_summary()

    # Exit with appropriate code
    sys.exit(0 if is_valid else 1)


if __name__ == '__main__':
    main()
