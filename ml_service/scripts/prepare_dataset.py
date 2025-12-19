"""
Prepare dataset for LayoutLMv3 training

Converts raw OCR text + labels to LayoutLM format with:
- Tokenized text
- Bounding boxes (normalized)
- BIO labels for entities

Usage:
    python scripts/prepare_dataset.py \
        --input data/raw/labeled_receipts.jsonl \
        --output data/processed \
        --split 0.7 0.15 0.15
"""
import argparse
import json
from pathlib import Path
from typing import List, Dict, Tuple
import random
from loguru import logger
from transformers import LayoutLMv3Processor
from PIL import Image
import requests
from io import BytesIO
from google.cloud import vision
import os


# Entity labels for BIO tagging
LABEL_LIST = [
    "O",  # Outside
    "B-MERCHANT", "I-MERCHANT",
    "B-TOTAL", "I-TOTAL",
    "B-DATE", "I-DATE",
    "B-TAX", "I-TAX",
    "B-ITEM", "I-ITEM",
    "B-PRICE", "I-PRICE"
]

LABEL_TO_ID = {label: idx for idx, label in enumerate(LABEL_LIST)}


def download_image(image_url: str) -> Image.Image:
    """Download image from URL"""
    try:
        if image_url.startswith('http'):
            response = requests.get(image_url, timeout=10)
            image = Image.open(BytesIO(response.content))
        else:
            # Local file
            image = Image.open(image_url)

        return image.convert('RGB')
    except Exception as e:
        logger.error(f"Failed to download image {image_url}: {e}")
        return None


def perform_ocr_with_boxes(image: Image.Image, ocr_text: str = None, use_google_vision: bool = True):
    """
    Perform OCR to get words with bounding boxes

    Args:
        image: PIL Image object
        ocr_text: Optional pre-extracted text (for fallback)
        use_google_vision: Whether to use Google Cloud Vision API

    Returns:
        List of {'text': str, 'box': [x0, y0, x1, y1]} with normalized coordinates
    """
    # Check if Google Cloud Vision is configured
    use_google_vision = use_google_vision and os.environ.get('GOOGLE_APPLICATION_CREDENTIALS')

    if use_google_vision:
        try:
            logger.info("Using Google Cloud Vision for OCR with bounding boxes")
            return _google_vision_ocr(image)
        except Exception as e:
            logger.warning(f"Google Cloud Vision failed: {e}. Falling back to mock OCR.")
            return _mock_ocr_with_boxes(image, ocr_text)
    else:
        logger.info("Using mock OCR (set GOOGLE_APPLICATION_CREDENTIALS to use real OCR)")
        return _mock_ocr_with_boxes(image, ocr_text)


def _google_vision_ocr(image: Image.Image):
    """
    Use Google Cloud Vision API to get words with bounding boxes
    """
    client = vision.ImageAnnotatorClient()

    # Convert PIL Image to bytes
    from io import BytesIO
    img_byte_arr = BytesIO()
    image.save(img_byte_arr, format='PNG')
    img_byte_arr = img_byte_arr.getvalue()

    vision_image = vision.Image(content=img_byte_arr)

    # Perform document text detection
    response = client.document_text_detection(image=vision_image)

    if response.error.message:
        raise Exception(f"Google Vision API error: {response.error.message}")

    # Extract words with bounding boxes
    boxes = []
    img_width, img_height = image.size

    for page in response.full_text_annotation.pages:
        for block in page.blocks:
            for paragraph in block.paragraphs:
                for word in paragraph.words:
                    # Get word text
                    word_text = ''.join([symbol.text for symbol in word.symbols])

                    # Get bounding box vertices
                    vertices = word.bounding_box.vertices

                    # Calculate normalized bounding box (0-1000 scale for LayoutLM)
                    x_coords = [v.x for v in vertices]
                    y_coords = [v.y for v in vertices]

                    x0 = min(x_coords)
                    y0 = min(y_coords)
                    x1 = max(x_coords)
                    y1 = max(y_coords)

                    # Normalize to 0-1000 scale
                    norm_box = [
                        int((x0 / img_width) * 1000),
                        int((y0 / img_height) * 1000),
                        int((x1 / img_width) * 1000),
                        int((y1 / img_height) * 1000)
                    ]

                    # Clamp to valid range
                    norm_box = [max(0, min(1000, coord)) for coord in norm_box]

                    boxes.append({
                        'text': word_text,
                        'box': norm_box,
                        'confidence': word.confidence
                    })

    logger.info(f"Extracted {len(boxes)} words using Google Cloud Vision")
    return boxes


def _mock_ocr_with_boxes(image: Image.Image, ocr_text: str = None):
    """
    Mock OCR with simple bounding box generation
    Used as fallback when Google Cloud Vision is not available
    """
    if ocr_text:
        # Simple mock: split text into words and create fake boxes
        words = ocr_text.split()
        boxes = []

        # Create simple grid layout
        img_width, img_height = image.size
        x, y = 50, 50
        line_height = 30
        max_width = img_width - 100

        for word in words:
            word_width = len(word) * 10  # Approximate
            if x + word_width > max_width:
                x = 50
                y += line_height

            # Normalized coordinates (0-1000 scale for LayoutLM)
            norm_box = [
                int((x / img_width) * 1000),
                int((y / img_height) * 1000),
                int(((x + word_width) / img_width) * 1000),
                int(((y + line_height) / img_height) * 1000)
            ]

            boxes.append({
                'text': word,
                'box': norm_box
            })

            x += word_width + 10

        return boxes
    else:
        return []


def create_bio_labels(words: List[str], labels_dict: Dict) -> List[str]:
    """
    Create BIO labels for words based on ground truth

    This is a simplified version - in production, you'd need
    fuzzy matching and more sophisticated entity alignment.
    """
    bio_labels = ['O'] * len(words)

    # Simple string matching (case-insensitive)
    text = ' '.join(words).lower()

    # Merchant
    if labels_dict.get('merchant_name'):
        merchant = labels_dict['merchant_name'].lower()
        if merchant in text:
            start_idx = text.split().index(merchant.split()[0])
            bio_labels[start_idx] = 'B-MERCHANT'
            for i in range(1, len(merchant.split())):
                if start_idx + i < len(bio_labels):
                    bio_labels[start_idx + i] = 'I-MERCHANT'

    # Total
    if labels_dict.get('total_amount'):
        total_str = str(labels_dict['total_amount'])
        for i, word in enumerate(words):
            if total_str in word:
                bio_labels[i] = 'B-TOTAL'

    # Date
    if labels_dict.get('purchase_date'):
        date = labels_dict['purchase_date']
        for i, word in enumerate(words):
            if date in word or date.replace('-', '/') in word:
                bio_labels[i] = 'B-DATE'

    return bio_labels


def process_receipt(receipt_data: Dict, processor: LayoutLMv3Processor) -> Dict:
    """
    Process a single receipt into LayoutLM format

    Returns:
        {
            'input_ids': [...],
            'attention_mask': [...],
            'bbox': [...],
            'labels': [...]
        }
    """
    try:
        # Download image
        image = download_image(receipt_data['image_url'])
        if image is None:
            return None

        # Get OCR words with boxes
        ocr_results = perform_ocr_with_boxes(image, receipt_data.get('raw_ocr_text'))

        if not ocr_results:
            logger.warning(f"No OCR results for receipt {receipt_data['receipt_id']}")
            return None

        words = [item['text'] for item in ocr_results]
        boxes = [item['box'] for item in ocr_results]

        # Create BIO labels
        labels = create_bio_labels(words, receipt_data['labels'])

        # Convert to LayoutLM format using processor
        # Note: This is simplified - real implementation would use processor properly
        encoding = {
            'receipt_id': receipt_data['receipt_id'],
            'image_url': receipt_data['image_url'],
            'words': words,
            'boxes': boxes,
            'ner_tags': [LABEL_TO_ID[label] for label in labels],
            'image': image
        }

        return encoding

    except Exception as e:
        logger.error(f"Failed to process receipt {receipt_data.get('receipt_id')}: {e}")
        return None


def split_dataset(data: List[Dict], split_ratios: Tuple[float, float, float]) -> Tuple:
    """
    Split dataset into train/val/test

    Args:
        data: List of processed receipts
        split_ratios: (train, val, test) ratios, must sum to 1.0

    Returns:
        (train_data, val_data, test_data)
    """
    train_ratio, val_ratio, test_ratio = split_ratios
    assert abs(sum(split_ratios) - 1.0) < 0.01, "Split ratios must sum to 1.0"

    random.shuffle(data)
    n = len(data)

    train_end = int(n * train_ratio)
    val_end = train_end + int(n * val_ratio)

    train_data = data[:train_end]
    val_data = data[train_end:val_end]
    test_data = data[val_end:]

    return train_data, val_data, test_data


def save_dataset(data: List[Dict], output_path: Path):
    """Save dataset as JSONL"""
    output_path.parent.mkdir(parents=True, exist_ok=True)

    with open(output_path, 'w') as f:
        for item in data:
            # Don't save image in JSON, just reference
            save_item = {k: v for k, v in item.items() if k != 'image'}
            f.write(json.dumps(save_item) + '\n')

    logger.info(f"Saved {len(data)} samples to {output_path}")


def main():
    parser = argparse.ArgumentParser(description="Prepare dataset for LayoutLMv3 training")
    parser.add_argument('--input', type=str, required=True, help='Input JSONL file')
    parser.add_argument('--output', type=str, required=True, help='Output directory')
    parser.add_argument('--split', nargs=3, type=float, default=[0.7, 0.15, 0.15],
                        help='Train/val/test split ratios')
    parser.add_argument('--seed', type=int, default=42, help='Random seed')

    args = parser.parse_args()

    random.seed(args.seed)

    input_path = Path(args.input)
    output_dir = Path(args.output)
    output_dir.mkdir(parents=True, exist_ok=True)

    logger.info(f"Loading data from {input_path}")

    # Load raw data
    with open(input_path, 'r') as f:
        raw_data = [json.loads(line) for line in f]

    logger.info(f"Loaded {len(raw_data)} receipts")

    # Initialize processor
    logger.info("Initializing LayoutLMv3 processor...")
    processor = LayoutLMv3Processor.from_pretrained("microsoft/layoutlmv3-base")

    # Process each receipt
    logger.info("Processing receipts...")
    processed_data = []

    for receipt in raw_data:
        processed = process_receipt(receipt, processor)
        if processed:
            processed_data.append(processed)

    logger.info(f"Successfully processed {len(processed_data)} receipts")

    if len(processed_data) == 0:
        logger.error("No receipts were successfully processed!")
        return

    # Split dataset
    logger.info(f"Splitting dataset: {args.split}")
    train_data, val_data, test_data = split_dataset(processed_data, tuple(args.split))

    # Save splits
    save_dataset(train_data, output_dir / 'train.jsonl')
    save_dataset(val_data, output_dir / 'val.jsonl')
    save_dataset(test_data, output_dir / 'test.jsonl')

    # Save label mapping
    label_map = {
        'label_list': LABEL_LIST,
        'label_to_id': LABEL_TO_ID
    }
    with open(output_dir / 'label_map.json', 'w') as f:
        json.dump(label_map, f, indent=2)

    # Print summary
    print("\n" + "=" * 60)
    print("DATASET PREPARATION COMPLETE")
    print("=" * 60)
    print(f"Total processed: {len(processed_data)}")
    print(f"Train: {len(train_data)} ({len(train_data)/len(processed_data)*100:.1f}%)")
    print(f"Validation: {len(val_data)} ({len(val_data)/len(processed_data)*100:.1f}%)")
    print(f"Test: {len(test_data)} ({len(test_data)/len(processed_data)*100:.1f}%)")
    print("\nOutput files:")
    print(f"  - {output_dir / 'train.jsonl'}")
    print(f"  - {output_dir / 'val.jsonl'}")
    print(f"  - {output_dir / 'test.jsonl'}")
    print(f"  - {output_dir / 'label_map.json'}")
    print("=" * 60)
    print("\nReady for training! Run:")
    print(f"  python scripts/train.py --data {output_dir} --output models/layoutlmv3_v1")
    print("=" * 60)


if __name__ == '__main__':
    main()
