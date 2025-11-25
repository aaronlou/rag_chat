# Python Environment Setup

## Prerequisites

This project requires **Python 3.10** for PaddleOCR support.

### Check Python Version
```bash
python3.10 --version  # Should show Python 3.10.x
```

### Install Python 3.10 (if needed)
```bash
# macOS (using Homebrew)
brew install python@3.10

# Ubuntu/Debian
sudo apt-get install python3.10 python3.10-venv

# Or use pyenv
pyenv install 3.10.18
pyenv local 3.10.18
```

## Setup Steps

1. **Create Virtual Environment**
   ```bash
   python3.10 -m venv venv
   ```

2. **Activate Virtual Environment**
   ```bash
   source venv/bin/activate  # macOS/Linux
   # or
   venv\Scripts\activate  # Windows
   ```

3. **Install Dependencies**
   ```bash
   pip install --upgrade pip
   pip install -r src/main/resources/tools/python/requirements.txt
   ```

## Installed Packages

### PDF Processing
- **pdfplumber** - Text extraction from PDF
- **PyPDF2** - Fallback PDF parser
- **pdf2image** - PDF to image conversion

### OCR Engines
- **PaddlePaddle 3.2.2** - Deep learning framework
- **PaddleOCR 3.3.2** - Chinese OCR engine (3-5x faster than Tesseract, 10-15% better accuracy for Chinese)
- **pytesseract** - Fallback OCR engine

### Excel Processing
- **pandas** - Data manipulation
- **openpyxl** - Excel .xlsx files
- **xlrd** - Excel .xls files

## Verification

Test PaddleOCR installation:
```bash
source venv/bin/activate
python -c "from paddleocr import PaddleOCR; print('✅ PaddleOCR OK')"
```

## Troubleshooting

### Python version mismatch
If you have Python 3.14 virtual environment:
```bash
mv venv venv_old
python3.10 -m venv venv
source venv/bin/activate
pip install -r src/main/resources/tools/python/requirements.txt
```

### PaddleOCR import error
Make sure you're using Python 3.10:
```bash
python --version  # Should be 3.10.x
```

## Notes

- **Why Python 3.10?** PaddleOCR officially supports up to Python 3.10 (as of 2024)
- **PaddleOCR vs Tesseract?** PaddleOCR is 3-5x faster and has 10-15% better accuracy for Chinese text
- **First run**: PaddleOCR will download models (~10-30MB) on first use
