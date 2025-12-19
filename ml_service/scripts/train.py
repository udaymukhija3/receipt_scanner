"""
Training script for LayoutLMv3 receipt parser

Usage:
    python scripts/train.py --data data/processed --output models/layoutlmv3_v1
"""
import argparse
import json
from pathlib import Path
from typing import Dict, List
import torch
from torch.utils.data import Dataset
from transformers import (
    LayoutLMv3Processor,
    LayoutLMv3ForTokenClassification,
    TrainingArguments,
    Trainer
)
from datasets import load_dataset
import mlflow
import mlflow.pytorch
from loguru import logger

# Label mapping for token classification
LABEL_LIST = [
    "O",  # Outside
    "B-MERCHANT", "I-MERCHANT",  # Merchant name
    "B-TOTAL", "I-TOTAL",  # Total amount
    "B-DATE", "I-DATE",  # Date
    "B-TAX", "I-TAX",  # Tax
    "B-ITEM", "I-ITEM",  # Line item
    "B-PRICE", "I-PRICE"  # Price
]

LABEL_TO_ID = {label: idx for idx, label in enumerate(LABEL_LIST)}
ID_TO_LABEL = {idx: label for label, idx in LABEL_TO_ID.items()}


def compute_metrics(eval_pred):
    """Compute F1 score for evaluation"""
    predictions, labels = eval_pred
    predictions = predictions.argmax(axis=-1)

    # Remove ignored index (padding)
    true_predictions = [
        [ID_TO_LABEL[p] for (p, l) in zip(prediction, label) if l != -100]
        for prediction, label in zip(predictions, labels)
    ]
    true_labels = [
        [ID_TO_LABEL[l] for (p, l) in zip(prediction, label) if l != -100]
        for prediction, label in zip(predictions, labels)
    ]

    # Calculate metrics per entity type
    from seqeval.metrics import f1_score, precision_score, recall_score

    return {
        "f1": f1_score(true_labels, true_predictions),
        "precision": precision_score(true_labels, true_predictions),
        "recall": recall_score(true_labels, true_predictions)
    }


def train_model(
    data_path: Path,
    output_path: Path,
    model_name: str = "microsoft/layoutlmv3-base",
    num_epochs: int = 10,
    batch_size: int = 8,
    learning_rate: float = 5e-5
):
    """Train LayoutLMv3 model"""

    logger.info(f"Starting training with model: {model_name}")
    logger.info(f"Data path: {data_path}")
    logger.info(f"Output path: {output_path}")

    # Start MLflow run
    mlflow.set_experiment("receipt_parser")
    with mlflow.start_run():
        # Log parameters
        mlflow.log_param("model", model_name)
        mlflow.log_param("num_epochs", num_epochs)
        mlflow.log_param("batch_size", batch_size)
        mlflow.log_param("learning_rate", learning_rate)

        # Load processor and model
        logger.info("Loading model and processor...")
        processor = LayoutLMv3Processor.from_pretrained(model_name)
        model = LayoutLMv3ForTokenClassification.from_pretrained(
            model_name,
            num_labels=len(LABEL_LIST)
        )

        # Load datasets
        logger.info("Loading datasets...")
        dataset = load_dataset("json", data_files={
            "train": str(data_path / "train.jsonl"),
            "validation": str(data_path / "val.jsonl"),
            "test": str(data_path / "test.jsonl")
        })

        logger.info(f"Train samples: {len(dataset['train'])}")
        logger.info(f"Validation samples: {len(dataset['validation'])}")
        logger.info(f"Test samples: {len(dataset['test'])}")

        mlflow.log_param("train_samples", len(dataset['train']))
        mlflow.log_param("val_samples", len(dataset['validation']))
        mlflow.log_param("test_samples", len(dataset['test']))

        # Preprocessing function
        def preprocess_function(examples):
            """
            Convert raw receipt data to LayoutLMv3 input format

            Input examples format:
            {
                'words': [['word1', 'word2', ...], ...],
                'boxes': [[[x0, y0, x1, y1], ...], ...],
                'ner_tags': [[0, 1, 2, ...], ...]
            }

            Output format:
            {
                'input_ids': [[101, 1234, ...], ...],
                'attention_mask': [[1, 1, ...], ...],
                'bbox': [[[0, 0, 0, 0], [x0, y0, x1, y1], ...], ...],
                'labels': [[-100, 0, 1, ...], ...]
            }
            """
            # Process each example
            encodings = {
                'input_ids': [],
                'attention_mask': [],
                'bbox': [],
                'labels': []
            }

            for words, boxes, ner_tags in zip(examples['words'], examples['boxes'], examples['ner_tags']):
                # Tokenize words
                tokenized = processor.tokenizer(
                    words,
                    is_split_into_words=True,
                    padding='max_length',
                    truncation=True,
                    max_length=512
                )

                # Get word IDs to align labels
                word_ids = tokenized.word_ids()

                # Align labels with tokens
                aligned_labels = []
                for word_id in word_ids:
                    if word_id is None:
                        # Special tokens (CLS, SEP, PAD) get -100 (ignored in loss)
                        aligned_labels.append(-100)
                    else:
                        # Use the label of the word
                        aligned_labels.append(ner_tags[word_id])

                # Align bounding boxes with tokens
                aligned_boxes = []
                for word_id in word_ids:
                    if word_id is None:
                        # Special tokens get [0, 0, 0, 0]
                        aligned_boxes.append([0, 0, 0, 0])
                    else:
                        # Use the box of the word
                        aligned_boxes.append(boxes[word_id])

                encodings['input_ids'].append(tokenized['input_ids'])
                encodings['attention_mask'].append(tokenized['attention_mask'])
                encodings['bbox'].append(aligned_boxes)
                encodings['labels'].append(aligned_labels)

            return encodings

        # Preprocess datasets
        logger.info("Preprocessing datasets...")
        tokenized_datasets = dataset.map(
            preprocess_function,
            batched=True,
            remove_columns=dataset["train"].column_names,
            desc="Tokenizing and aligning labels"
        )

        # Training arguments
        training_args = TrainingArguments(
            output_dir=str(output_path),
            evaluation_strategy="epoch",
            save_strategy="epoch",
            learning_rate=learning_rate,
            per_device_train_batch_size=batch_size,
            per_device_eval_batch_size=batch_size,
            num_train_epochs=num_epochs,
            weight_decay=0.01,
            load_best_model_at_end=True,
            metric_for_best_model="f1",
            logging_dir=str(output_path / "logs"),
            logging_steps=10,
            save_total_limit=2,
            report_to=["mlflow"],
        )

        # Initialize trainer
        trainer = Trainer(
            model=model,
            args=training_args,
            train_dataset=tokenized_datasets["train"],
            eval_dataset=tokenized_datasets["validation"],
            compute_metrics=compute_metrics
        )

        # Train
        logger.info("Starting training...")
        train_result = trainer.train()

        # Log training metrics
        mlflow.log_metrics({
            "train_loss": train_result.training_loss,
            "train_runtime": train_result.metrics["train_runtime"],
            "train_samples_per_second": train_result.metrics["train_samples_per_second"]
        })

        # Evaluate on test set
        logger.info("Evaluating on test set...")
        test_results = trainer.evaluate(tokenized_datasets["test"])

        # Log test metrics
        mlflow.log_metrics({
            "test_f1": test_results["eval_f1"],
            "test_precision": test_results["eval_precision"],
            "test_recall": test_results["eval_recall"],
            "test_loss": test_results["eval_loss"]
        })

        logger.info(f"Test F1: {test_results['eval_f1']:.4f}")
        logger.info(f"Test Precision: {test_results['eval_precision']:.4f}")
        logger.info(f"Test Recall: {test_results['eval_recall']:.4f}")

        # Save model
        logger.info(f"Saving model to {output_path}")
        trainer.save_model(str(output_path))
        processor.save_pretrained(str(output_path))

        # Log model to MLflow
        mlflow.pytorch.log_model(model, "model")

        # Save label mappings
        with open(output_path / "label_map.json", "w") as f:
            json.dump({
                "label_to_id": LABEL_TO_ID,
                "id_to_label": ID_TO_LABEL
            }, f, indent=2)

        logger.info("Training complete!")

        return test_results


def main():
    parser = argparse.ArgumentParser(description="Train LayoutLMv3 receipt parser")
    parser.add_argument("--data", type=str, required=True, help="Path to processed data directory")
    parser.add_argument("--output", type=str, required=True, help="Path to output model directory")
    parser.add_argument("--model", type=str, default="microsoft/layoutlmv3-base", help="Base model to fine-tune")
    parser.add_argument("--epochs", type=int, default=10, help="Number of training epochs")
    parser.add_argument("--batch-size", type=int, default=8, help="Batch size")
    parser.add_argument("--learning-rate", type=float, default=5e-5, help="Learning rate")

    args = parser.parse_args()

    data_path = Path(args.data)
    output_path = Path(args.output)
    output_path.mkdir(parents=True, exist_ok=True)

    results = train_model(
        data_path=data_path,
        output_path=output_path,
        model_name=args.model,
        num_epochs=args.epochs,
        batch_size=args.batch_size,
        learning_rate=args.learning_rate
    )

    print("\n" + "=" * 50)
    print("TRAINING COMPLETE")
    print("=" * 50)
    print(f"Test F1: {results['eval_f1']:.4f}")
    print(f"Test Precision: {results['eval_precision']:.4f}")
    print(f"Test Recall: {results['eval_recall']:.4f}")
    print(f"Model saved to: {output_path}")
    print("=" * 50)


if __name__ == "__main__":
    main()
