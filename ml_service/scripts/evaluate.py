"""
Evaluation script for trained LayoutLMv3 receipt parser

Generates comprehensive evaluation metrics:
- Overall F1, precision, recall
- Per-entity metrics (merchant, total, date, etc.)
- Confusion matrices
- Error analysis
- Sample predictions

Usage:
    python scripts/evaluate.py \
        --model models/layoutlmv3_v1 \
        --test-data data/processed/test.jsonl \
        --output evaluation/results.json
"""
import argparse
import json
from pathlib import Path
from typing import Dict, List, Tuple
import torch
from transformers import LayoutLMv3Processor, LayoutLMv3ForTokenClassification
from datasets import load_dataset
from seqeval.metrics import (
    f1_score, precision_score, recall_score,
    classification_report
)
from seqeval.scheme import IOB2
from loguru import logger
import numpy as np
from collections import defaultdict, Counter


# Label mapping
LABEL_LIST = [
    "O",
    "B-MERCHANT", "I-MERCHANT",
    "B-TOTAL", "I-TOTAL",
    "B-DATE", "I-DATE",
    "B-TAX", "I-TAX",
    "B-ITEM", "I-ITEM",
    "B-PRICE", "I-PRICE"
]

ID_TO_LABEL = {idx: label for idx, label in enumerate(LABEL_LIST)}


def load_model(model_path: Path):
    """Load trained model and processor"""
    logger.info(f"Loading model from {model_path}")

    processor = LayoutLMv3Processor.from_pretrained(str(model_path))
    model = LayoutLMv3ForTokenClassification.from_pretrained(str(model_path))

    # Move to GPU if available
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    model.to(device)
    model.eval()

    logger.info(f"Model loaded on device: {device}")

    return model, processor, device


def preprocess_examples(examples, processor):
    """Same preprocessing as training"""
    encodings = {
        'input_ids': [],
        'attention_mask': [],
        'bbox': [],
        'labels': []
    }

    for words, boxes, ner_tags in zip(examples['words'], examples['boxes'], examples['ner_tags']):
        tokenized = processor.tokenizer(
            words,
            is_split_into_words=True,
            padding='max_length',
            truncation=True,
            max_length=512
        )

        word_ids = tokenized.word_ids()

        aligned_labels = []
        aligned_boxes = []

        for word_id in word_ids:
            if word_id is None:
                aligned_labels.append(-100)
                aligned_boxes.append([0, 0, 0, 0])
            else:
                aligned_labels.append(ner_tags[word_id])
                aligned_boxes.append(boxes[word_id])

        encodings['input_ids'].append(tokenized['input_ids'])
        encodings['attention_mask'].append(tokenized['attention_mask'])
        encodings['bbox'].append(aligned_boxes)
        encodings['labels'].append(aligned_labels)

    return encodings


def evaluate_model(
    model,
    processor,
    device,
    test_data_path: Path
) -> Dict:
    """
    Run evaluation on test set

    Returns:
        Dictionary with evaluation metrics
    """
    logger.info(f"Loading test data from {test_data_path}")

    # Load test dataset
    dataset = load_dataset("json", data_files={"test": str(test_data_path)})
    test_dataset = dataset["test"]

    logger.info(f"Test samples: {len(test_dataset)}")

    # Preprocess
    logger.info("Preprocessing test data...")
    test_dataset = test_dataset.map(
        lambda examples: preprocess_examples(examples, processor),
        batched=True,
        remove_columns=test_dataset.column_names
    )

    # Set format for PyTorch
    test_dataset.set_format(type='torch', columns=['input_ids', 'attention_mask', 'bbox', 'labels'])

    # Run predictions
    logger.info("Running predictions...")
    all_predictions = []
    all_labels = []

    with torch.no_grad():
        for i in range(len(test_dataset)):
            batch = test_dataset[i]

            # Move to device
            input_ids = batch['input_ids'].unsqueeze(0).to(device)
            attention_mask = batch['attention_mask'].unsqueeze(0).to(device)
            bbox = batch['bbox'].unsqueeze(0).to(device)
            labels = batch['labels']

            # Forward pass
            outputs = model(
                input_ids=input_ids,
                attention_mask=attention_mask,
                bbox=bbox
            )

            # Get predictions
            predictions = torch.argmax(outputs.logits, dim=-1)

            # Convert to labels (remove special tokens)
            pred_labels = []
            true_labels = []

            for pred, label in zip(predictions[0].cpu().numpy(), labels.cpu().numpy()):
                if label != -100:  # Skip special tokens
                    pred_labels.append(ID_TO_LABEL[pred])
                    true_labels.append(ID_TO_LABEL[label])

            all_predictions.append(pred_labels)
            all_labels.append(true_labels)

            if (i + 1) % 10 == 0:
                logger.info(f"Processed {i + 1}/{len(test_dataset)} samples")

    # Compute metrics
    logger.info("Computing metrics...")

    metrics = {
        'overall': {
            'f1': f1_score(all_labels, all_predictions, scheme=IOB2),
            'precision': precision_score(all_labels, all_predictions, scheme=IOB2),
            'recall': recall_score(all_labels, all_predictions, scheme=IOB2)
        },
        'per_entity': {},
        'classification_report': classification_report(
            all_labels, all_predictions, scheme=IOB2, output_dict=True
        ),
        'error_analysis': analyze_errors(all_labels, all_predictions),
        'samples': len(test_dataset)
    }

    # Extract per-entity metrics from classification report
    for entity_type in ['MERCHANT', 'TOTAL', 'DATE', 'TAX', 'ITEM', 'PRICE']:
        if entity_type in metrics['classification_report']:
            metrics['per_entity'][entity_type] = metrics['classification_report'][entity_type]

    return metrics, all_predictions, all_labels


def analyze_errors(true_labels: List[List[str]], pred_labels: List[List[str]]) -> Dict:
    """Analyze prediction errors"""

    error_counts = defaultdict(int)
    entity_confusion = defaultdict(Counter)

    for true_seq, pred_seq in zip(true_labels, pred_labels):
        for true_label, pred_label in zip(true_seq, pred_seq):
            if true_label != pred_label:
                error_counts[f"{true_label} -> {pred_label}"] += 1

                # Track entity-level confusion
                if true_label.startswith('B-'):
                    true_entity = true_label[2:]
                    pred_entity = pred_label[2:] if pred_label.startswith('B-') else 'O'
                    entity_confusion[true_entity][pred_entity] += 1

    # Sort errors by frequency
    top_errors = sorted(error_counts.items(), key=lambda x: x[1], reverse=True)[:20]

    return {
        'total_errors': sum(error_counts.values()),
        'unique_error_types': len(error_counts),
        'top_errors': [
            {'error': error, 'count': count}
            for error, count in top_errors
        ],
        'entity_confusion': {
            entity: dict(confusion.most_common(5))
            for entity, confusion in entity_confusion.items()
        }
    }


def print_evaluation_report(metrics: Dict, output_path: Path = None):
    """Print and optionally save evaluation report"""

    print("\n" + "=" * 80)
    print("EVALUATION REPORT")
    print("=" * 80)

    # Overall metrics
    print("\nOverall Metrics:")
    print(f"  F1 Score:    {metrics['overall']['f1']:.4f}")
    print(f"  Precision:   {metrics['overall']['precision']:.4f}")
    print(f"  Recall:      {metrics['overall']['recall']:.4f}")

    # Per-entity metrics
    print("\nPer-Entity Metrics:")
    print(f"{'Entity':<15} {'F1':<10} {'Precision':<12} {'Recall':<10} {'Support':<10}")
    print("-" * 80)

    for entity, scores in metrics['per_entity'].items():
        print(f"{entity:<15} {scores['f1-score']:.4f}     {scores['precision']:.4f}       "
              f"{scores['recall']:.4f}     {scores['support']:<10}")

    # Error analysis
    print("\nError Analysis:")
    print(f"  Total errors: {metrics['error_analysis']['total_errors']}")
    print(f"  Unique error types: {metrics['error_analysis']['unique_error_types']}")

    print("\nTop 10 Most Common Errors:")
    for i, error_info in enumerate(metrics['error_analysis']['top_errors'][:10], 1):
        print(f"  {i}. {error_info['error']}: {error_info['count']} times")

    # Entity confusion
    print("\nEntity Confusion (what entities are confused with each other):")
    for entity, confusion in metrics['error_analysis']['entity_confusion'].items():
        print(f"  {entity}:")
        for confused_entity, count in confusion.items():
            print(f"    -> {confused_entity}: {count} times")

    print("\n" + "=" * 80)
    print(f"Total test samples: {metrics['samples']}")
    print("=" * 80 + "\n")

    # Save to file
    if output_path:
        output_path.parent.mkdir(parents=True, exist_ok=True)
        with open(output_path, 'w') as f:
            json.dump(metrics, f, indent=2)
        logger.info(f"Evaluation results saved to {output_path}")

        # Also save human-readable report
        report_path = output_path.with_suffix('.txt')
        with open(report_path, 'w') as f:
            f.write("EVALUATION REPORT\n")
            f.write("=" * 80 + "\n\n")
            f.write(f"F1 Score: {metrics['overall']['f1']:.4f}\n")
            f.write(f"Precision: {metrics['overall']['precision']:.4f}\n")
            f.write(f"Recall: {metrics['overall']['recall']:.4f}\n\n")
            f.write(json.dumps(metrics['classification_report'], indent=2))
        logger.info(f"Human-readable report saved to {report_path}")


def main():
    parser = argparse.ArgumentParser(description="Evaluate LayoutLMv3 receipt parser")
    parser.add_argument('--model', type=str, required=True, help='Path to trained model')
    parser.add_argument('--test-data', type=str, required=True, help='Path to test data JSONL')
    parser.add_argument('--output', type=str, help='Output path for results JSON')

    args = parser.parse_args()

    model_path = Path(args.model)
    test_data_path = Path(args.test_data)
    output_path = Path(args.output) if args.output else None

    # Load model
    model, processor, device = load_model(model_path)

    # Evaluate
    metrics, predictions, labels = evaluate_model(
        model, processor, device, test_data_path
    )

    # Print report
    print_evaluation_report(metrics, output_path)


if __name__ == '__main__':
    main()
