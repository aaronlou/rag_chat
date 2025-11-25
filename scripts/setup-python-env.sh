#!/bin/bash

# Setup script for Python PDF parsing environment

echo "Setting up Python environment for PDF parsing..."

# Check if Python3 is installed
if ! command -v python3 &> /dev/null; then
    echo "Error: Python 3 is not installed. Please install Python 3 first."
    exit 1
fi

echo "Python 3 found: $(python3 --version)"

# Create virtual environment (optional but recommended)
if [ ! -d "venv" ]; then
    echo "Creating Python virtual environment..."
    python3 -m venv venv
fi

# Activate virtual environment
source venv/bin/activate

# Upgrade pip
echo "Upgrading pip..."
pip install --upgrade pip

# Install Python dependencies
echo "Installing Python dependencies..."
pip install -r src/main/resources/tools/python/requirements.txt

# Install Tesseract OCR (macOS)
if [[ "$OSTYPE" == "darwin"* ]]; then
    echo "Detected macOS, checking for Tesseract..."
    if ! command -v tesseract &> /dev/null; then
        echo "Tesseract not found. Installing via Homebrew..."
        if command -v brew &> /dev/null; then
            brew install tesseract
            brew install tesseract-lang  # For additional language support
        else
            echo "Homebrew not found. Please install Tesseract manually:"
            echo "  brew install tesseract"
            echo "  brew install tesseract-lang"
        fi
    else
        echo "Tesseract already installed: $(tesseract --version | head -n 1)"
    fi
fi

# Install poppler (required for pdf2image)
if [[ "$OSTYPE" == "darwin"* ]]; then
    if ! command -v pdfinfo &> /dev/null; then
        echo "Installing poppler (required for PDF to image conversion)..."
        if command -v brew &> /dev/null; then
            brew install poppler
        else
            echo "Please install poppler manually: brew install poppler"
        fi
    else
        echo "Poppler already installed"
    fi
fi

echo ""
echo "Setup complete!"
echo ""
echo "To use the PDF parser:"
echo "1. Make sure Redis Stack is running:"
echo "   docker run -d --name redis-stack -p 6379:6379 -p 8001:8001 redis/redis-stack:latest"
echo ""
echo "2. Set your DashScope API key in application.properties"
echo ""
echo "3. Start the application:"
echo "   ./mvnw spring-boot:run"
echo ""
echo "4. Test PDF parsing:"
echo "   curl -X POST http://localhost:8080/api/chat/send \\"
echo "     -H \"Content-Type: application/json\" \\"
echo "     -d '{\"query\": \"Parse the PDF at /path/to/your/document.pdf\"}'"
echo ""
