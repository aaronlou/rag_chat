#!/Users/lousiyuan/agent/venv/bin/python3
"""
PDF Parser Tool - Extracts text from PDFs with OCR fallback
Supports both text-based and scanned PDFs
"""

import sys
import json
import os
import time
from pathlib import Path

def log(message):
    """Print to stderr and flush immediately for real-time logging"""
    print(message, file=sys.stderr, flush=True)

def parse_arguments():
    """Parse command line arguments"""
    if len(sys.argv) < 2:
        return {
            'success': False,
            'error': 'Usage: pdf_parser.py <file_path> [--ocr-mode auto|force|disable] [--language eng|chi_sim|eng+chi_sim] [--ocr-engine paddleocr|tesseract]'
        }
    
    config = {
        'file_path': sys.argv[1],
        'ocr_mode': 'auto',
        'language': 'eng',
        'ocr_engine': 'paddleocr',  # Default to PaddleOCR (faster, better for Chinese)
        'output_format': 'markdown',  # Default to markdown for better structure
        'dpi': 200  # Default DPI for OCR (balance between speed and quality)
    }
    
    # Parse optional arguments
    i = 2
    while i < len(sys.argv):
        if sys.argv[i] == '--ocr-mode' and i + 1 < len(sys.argv):
            config['ocr_mode'] = sys.argv[i + 1]
            i += 2
        elif sys.argv[i] == '--language' and i + 1 < len(sys.argv):
            config['language'] = sys.argv[i + 1]
            i += 2
        elif sys.argv[i] == '--ocr-engine' and i + 1 < len(sys.argv):
            config['ocr_engine'] = sys.argv[i + 1]
            i += 2
        elif sys.argv[i] == '--output-format' and i + 1 < len(sys.argv):
            config['output_format'] = sys.argv[i + 1]
            i += 2
        elif sys.argv[i] == '--dpi' and i + 1 < len(sys.argv):
            config['dpi'] = int(sys.argv[i + 1])
            i += 2
        else:
            i += 1
    
    return config

def extract_text_pdfplumber(file_path):
    """Extract text using pdfplumber (works well for text-based PDFs)"""
    try:
        import pdfplumber
        
        start_time = time.time()
        log("📄 Using pdfplumber for text extraction...")
        
        text_content = []
        page_count = 0
        
        with pdfplumber.open(file_path) as pdf:
            page_count = len(pdf.pages)
            log(f"📖 Total pages: {page_count}")
            
            for i, page in enumerate(pdf.pages, 1):
                # Progress update every 10 pages or for small PDFs
                if i % 10 == 0 or page_count <= 20:
                    percentage = (i / page_count) * 100
                    log(f"⏳ Processing page {i}/{page_count} ({percentage:.1f}%)...")
                
                text = page.extract_text()
                if text:
                    text_content.append(text)
        
        full_text = '\n\n'.join(text_content)
        elapsed = time.time() - start_time
        
        # Only trigger OCR if we got absolutely no text
        if len(full_text.strip()) == 0:
            log(f"⚠️  No text extracted, will need OCR")
            return None, page_count
        
        log(f"✅ Text extraction completed in {elapsed:.2f}s ({len(full_text)} chars)")
        return full_text, page_count
        
    except ImportError:
        log("⚠️  pdfplumber not installed, trying alternative method")
        return None, 0
    except Exception as e:
        log(f"❌ pdfplumber extraction failed: {str(e)}")
        return None, 0

def extract_text_pypdf2(file_path):
    """Extract text using PyPDF2 (fallback method)"""
    try:
        import PyPDF2
        
        start_time = time.time()
        log("📄 Using PyPDF2 for text extraction...")
        
        text_content = []
        page_count = 0
        
        with open(file_path, 'rb') as file:
            pdf_reader = PyPDF2.PdfReader(file)
            page_count = len(pdf_reader.pages)
            log(f"📖 Total pages: {page_count}")
            
            for i, page in enumerate(pdf_reader.pages, 1):
                if i % 10 == 0 or page_count <= 20:
                    percentage = (i / page_count) * 100
                    log(f"⏳ Processing page {i}/{page_count} ({percentage:.1f}%)...")
                
                text = page.extract_text()
                if text:
                    text_content.append(text)
        
        full_text = '\n\n'.join(text_content)
        elapsed = time.time() - start_time
        
        # Only trigger OCR if we got absolutely no text
        if len(full_text.strip()) == 0:
            log(f"⚠️  No text extracted, will need OCR")
            return None, page_count
        
        log(f"✅ Text extraction completed in {elapsed:.2f}s ({len(full_text)} chars)")
        return full_text, page_count
        
    except ImportError:
        log("⚠️  PyPDF2 not installed")
        return None, 0
    except Exception as e:
        log(f"❌ PyPDF2 extraction failed: {str(e)}")
        return None, 0

def extract_text_ocr(file_path, language='eng', dpi=200):
    """Extract text using OCR (for scanned PDFs)"""
    try:
        from pdf2image import convert_from_path
        import pytesseract
        from PIL import Image
        
        start_time = time.time()
        log(f"🔍 Starting Tesseract OCR extraction with language: {language}, DPI: {dpi}")
        log("⚠️  Note: OCR is slow, please be patient...")
        
        # Get page count first
        from PyPDF2 import PdfReader
        with open(file_path, 'rb') as f:
            page_count = len(PdfReader(f).pages)
        
        log(f"📖 Total pages: {page_count}")
        
        text_content = []
        
        # OCR each page (convert one page at a time to save memory)
        ocr_start = time.time()
        for i in range(1, page_count + 1):
            percentage = (i / page_count) * 100
            log(f"🔍 OCR processing page {i}/{page_count} ({percentage:.1f}%)...")
            
            page_start = time.time()
            
            # Convert only this page to image
            images = convert_from_path(file_path, dpi=dpi, first_page=i, last_page=i)
            if not images:
                log(f"   ⚠️  Page {i} failed to convert")
                continue
            
            # OCR the page
            text = pytesseract.image_to_string(images[0], lang=language)
            page_elapsed = time.time() - page_start
            
            if text:
                text_content.append(text)
                log(f"   ✓ Page {i} done in {page_elapsed:.2f}s ({len(text)} chars)")
            else:
                log(f"   ⚠️  Page {i} no text extracted")
        
        full_text = '\n\n'.join(text_content)
        total_elapsed = time.time() - start_time
        ocr_elapsed = time.time() - ocr_start
        
        log(f"✅ Tesseract OCR completed in {total_elapsed:.2f}s (OCR: {ocr_elapsed:.2f}s, {len(full_text)} chars)")
        
        return full_text, page_count
        
    except ImportError as e:
        return None, 0, f"OCR libraries not installed: {str(e)}"
    except Exception as e:
        return None, 0, f"OCR extraction failed: {str(e)}"

def extract_text_paddle_ocr(file_path, language='eng', dpi=200):
    """Extract text using PaddleOCR (faster and better for Chinese)"""
    try:
        from pdf2image import convert_from_path
        from paddleocr import PaddleOCR
        import numpy as np
        
        start_time = time.time()
        
        # Map language codes: tesseract format -> PaddleOCR format
        lang_map = {
            'eng': 'en',
            'chi_sim': 'ch',
            'eng+chi_sim': 'ch'  # PaddleOCR handles Chinese+English automatically
        }
        paddle_lang = lang_map.get(language, 'en')
        
        log(f"🚀 Starting PaddleOCR extraction with language: {language} ({paddle_lang}), DPI: {dpi}")
        log("💡 PaddleOCR is faster than Tesseract, especially for Chinese text")
        
        # Initialize PaddleOCR (suppress verbose output)
        log("⚙️  Initializing PaddleOCR engine...")
        init_start = time.time()
        ocr = PaddleOCR(use_angle_cls=True, lang=paddle_lang, show_log=False)
        init_elapsed = time.time() - init_start
        log(f"✅ PaddleOCR initialized in {init_elapsed:.2f}s")
        
        # Get page count first
        from PyPDF2 import PdfReader
        with open(file_path, 'rb') as f:
            page_count = len(PdfReader(f).pages)
        
        log(f"📖 Total pages: {page_count}")
        
        text_content = []
        
        # OCR each page (convert one page at a time to save memory)
        ocr_start = time.time()
        for i in range(1, page_count + 1):
            percentage = (i / page_count) * 100
            log(f"🔍 OCR processing page {i}/{page_count} ({percentage:.1f}%)...")
            
            page_start = time.time()
            
            # Convert only this page to image
            images = convert_from_path(file_path, dpi=dpi, first_page=i, last_page=i)
            if not images:
                log(f"   ⚠️  Page {i} failed to convert")
                continue
            
            # Convert PIL Image to numpy array
            img_array = np.array(images[0])
            
            # Perform OCR
            result = ocr.ocr(img_array, cls=True)
            
            # Extract text from result
            page_text = []
            if result and result[0]:
                for line in result[0]:
                    if line and len(line) >= 2:
                        text = line[1][0]  # line[1][0] contains the text
                        if text:
                            page_text.append(text)
            
            page_text_str = '\n'.join(page_text)
            page_elapsed = time.time() - page_start
            
            if page_text_str:
                text_content.append(page_text_str)
                log(f"   ✓ Page {i} done in {page_elapsed:.2f}s ({len(page_text_str)} chars, {len(page_text)} lines)")
            else:
                log(f"   ⚠️  Page {i} no text extracted")
        
        full_text = '\n\n'.join(text_content)
        total_elapsed = time.time() - start_time
        ocr_elapsed = time.time() - ocr_start
        
        log(f"✅ PaddleOCR completed in {total_elapsed:.2f}s (OCR: {ocr_elapsed:.2f}s, {len(full_text)} chars)")
        
        return full_text, page_count
        
    except ImportError as e:
        log(f"⚠️  PaddleOCR not installed: {str(e)}")
        log("💡 Falling back to Tesseract OCR...")
        return None, 0
    except Exception as e:
        log(f"⚠️  PaddleOCR failed: {str(e)}")
        log("💡 Falling back to Tesseract OCR...")
        return None, 0

def extract_text_pymupdf(file_path):
    """Extract text using PyMuPDF (fitz) – fast and reliable for many PDFs"""
    try:
        import fitz  # PyMuPDF
        start_time = time.time()
        log("📄 Using PyMuPDF for text extraction...")
        doc = fitz.open(file_path)
        page_count = doc.page_count
        log(f"📖 Total pages: {page_count}")
        text_content = []
        for i in range(page_count):
            page = doc.load_page(i)
            text = page.get_text()
            if text:
                text_content.append(text)
            if (i + 1) % 10 == 0 or page_count <= 20:
                percentage = ((i + 1) / page_count) * 100
                log(f"⏳ Processing page {i + 1}/{page_count} ({percentage:.1f}%)...")
        full_text = "\n\n".join(text_content)
        elapsed = time.time() - start_time
        if len(full_text.strip()) == 0:
            log("⚠️  No text extracted with PyMuPDF, will need OCR")
            return None, page_count
        log(f"✅ PyMuPDF extraction completed in {elapsed:.2f}s ({len(full_text)} chars)")
        return full_text, page_count
    except ImportError:
        log("⚠️  PyMuPDF not installed, skipping this method")
        return None, 0
    except Exception as e:
        log(f"❌ PyMuPDF extraction failed: {str(e)}")
        return None, 0

def parse_pdf(config):
    """Main PDF parsing function"""
    file_path = config['file_path']
    ocr_mode = config['ocr_mode']
    language = config['language']
    ocr_engine = config.get('ocr_engine', 'paddleocr')
    dpi = config.get('dpi', 200)
    
    # Verify file exists
    if not os.path.exists(file_path):
        return {
            'success': False,
            'error': f'File not found: {file_path}'
        }
    
    # Get file info
    file_size = os.path.getsize(file_path)
    file_size_mb = file_size / (1024 * 1024)
    
    log("=" * 60)
    log(f"📄 Processing PDF: {os.path.basename(file_path)}")
    log(f"📊 File size: {file_size_mb:.2f} MB")
    log(f"⚙️  OCR mode: {ocr_mode}, Language: {language}, Engine: {ocr_engine}, DPI: {dpi}")
    log("=" * 60)
    
    overall_start = time.time()
    text = None
    page_count = 0
    method_used = None
    
    # Try text extraction first (unless OCR is forced)
    if ocr_mode != 'force':
        log("🔄 Step 1: Attempting text extraction...")
        
        # Try PyMuPDF first (fastest and most reliable)
        text, page_count = extract_text_pymupdf(file_path)
        if text:
            method_used = 'text_extraction_pymupdf'
            log("✅ Text extraction successful with PyMuPDF")
        
        # Fallback to pdfplumber
        if not text:
            log("🔄 Falling back to pdfplumber...")
            text, page_count = extract_text_pdfplumber(file_path)
            if text:
                method_used = 'text_extraction_pdfplumber'
                log("✅ Text extraction successful with pdfplumber")
        
        # Fallback to PyPDF2
        if not text:
            log("🔄 Falling back to PyPDF2...")
            text, page_count = extract_text_pypdf2(file_path)
            if text:
                method_used = 'text_extraction_pypdf2'
                log("✅ Text extraction successful with PyPDF2")
    
    # Use OCR if text extraction failed or OCR is forced
    if (not text and ocr_mode != 'disable') or ocr_mode == 'force':
        log("🔄 Step 2: Using OCR extraction...")
        
        # Try PaddleOCR first (if selected)
        if ocr_engine == 'paddleocr':
            text, page_count = extract_text_paddle_ocr(file_path, language, dpi)
            if text:
                method_used = 'ocr_paddleocr'
                log("✅ OCR extraction successful with PaddleOCR")
        
        # Fallback to Tesseract (or use directly if selected)
        if not text:
            if ocr_engine == 'paddleocr':
                log("🔄 PaddleOCR failed, falling back to Tesseract...")
            text, page_count = extract_text_ocr(file_path, language, dpi)
            method_used = 'ocr_tesseract'
        if text:
            log("✅ OCR extraction successful")
    
    overall_elapsed = time.time() - overall_start
    
    # Check if we got any text
    if not text or len(text.strip()) < 10:
        log("=" * 60)
        log("❌ FAILED: No text could be extracted from the PDF")
        log("=" * 60)
        return {
            'success': False,
            'error': 'No text could be extracted from the PDF',
            'page_count': page_count,
            'file_size_mb': file_size_mb
        }
    
    # Success summary
    log("=" * 60)
    log(f"✅ SUCCESS: PDF parsed in {overall_elapsed:.2f}s")
    log(f"📄 Pages: {page_count}")
    log(f"📝 Text length: {len(text):,} characters")
    log(f"🔧 Method: {method_used}")
    log("=" * 60)
    
    # Return result
    return {
        'success': True,
        'text': text,
        'page_count': page_count,
        'method_used': method_used,
        'file_size_mb': file_size_mb,
        'text_length': len(text),
        'processing_time_seconds': overall_elapsed
    }

def main():
    """Main entry point"""
    try:
        # Parse arguments
        config = parse_arguments()
        
        if 'error' in config:
            print(json.dumps(config))
            sys.exit(1)
        
        # Parse PDF
        result = parse_pdf(config)
        
        # Output JSON result
        print(json.dumps(result, ensure_ascii=False))
        
        # Exit with appropriate code
        sys.exit(0 if result['success'] else 1)
        
    except Exception as e:
        error_result = {
            'success': False,
            'error': f'Unexpected error: {str(e)}'
        }
        print(json.dumps(error_result))
        sys.exit(1)

if __name__ == '__main__':
    main()

