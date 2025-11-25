#!/usr/bin/env python3
"""
Excel Parser Tool - Extracts data from Excel files (both .xlsx and .xls)
Supports multiple sheets, formulas, and various output formats
"""

import sys
import json
import os
from pathlib import Path

def parse_arguments():
    """Parse command line arguments"""
    if len(sys.argv) < 2:
        return {
            'success': False,
            'error': 'Usage: excel_parser.py <file_path> [--sheet <sheet_name|sheet_index>] [--format text|json|csv]'
        }
    
    config = {
        'file_path': sys.argv[1],
        'sheet': None,  # None means all sheets
        'output_format': 'text',  # text, json, csv
        'include_formulas': False,
        'max_rows': None  # None means all rows
    }
    
    # Parse optional arguments
    i = 2
    while i < len(sys.argv):
        if sys.argv[i] == '--sheet' and i + 1 < len(sys.argv):
            config['sheet'] = sys.argv[i + 1]
            i += 2
        elif sys.argv[i] == '--format' and i + 1 < len(sys.argv):
            config['output_format'] = sys.argv[i + 1]
            i += 2
        elif sys.argv[i] == '--include-formulas':
            config['include_formulas'] = True
            i += 1
        elif sys.argv[i] == '--max-rows' and i + 1 < len(sys.argv):
            config['max_rows'] = int(sys.argv[i + 1])
            i += 2
        else:
            i += 1
    
    return config

def parse_excel_openpyxl(file_path, config):
    """Parse Excel file using openpyxl (for .xlsx files)"""
    try:
        import openpyxl
        
        print(f"Opening Excel file with openpyxl: {file_path}", file=sys.stderr)
        
        workbook = openpyxl.load_workbook(file_path, data_only=not config['include_formulas'])
        
        sheet_data = {}
        sheet_names = workbook.sheetnames
        
        # Determine which sheets to process
        if config['sheet'] is not None:
            # Check if it's a sheet name or index
            try:
                sheet_index = int(config['sheet'])
                if 0 <= sheet_index < len(sheet_names):
                    sheets_to_process = [sheet_names[sheet_index]]
                else:
                    return None, f"Sheet index {sheet_index} out of range (0-{len(sheet_names)-1})"
            except ValueError:
                # It's a sheet name
                if config['sheet'] in sheet_names:
                    sheets_to_process = [config['sheet']]
                else:
                    return None, f"Sheet '{config['sheet']}' not found. Available: {', '.join(sheet_names)}"
        else:
            # Process all sheets
            sheets_to_process = sheet_names
        
        # Extract data from each sheet
        for sheet_name in sheets_to_process:
            worksheet = workbook[sheet_name]
            
            rows_data = []
            row_count = 0
            
            for row in worksheet.iter_rows(values_only=True):
                # Skip empty rows
                if all(cell is None or str(cell).strip() == '' for cell in row):
                    continue
                
                # Convert None to empty string for consistency
                row_data = [str(cell) if cell is not None else '' for cell in row]
                rows_data.append(row_data)
                
                row_count += 1
                if config['max_rows'] and row_count >= config['max_rows']:
                    break
            
            sheet_data[sheet_name] = {
                'rows': rows_data,
                'row_count': row_count,
                'col_count': len(rows_data[0]) if rows_data else 0
            }
        
        return sheet_data, None
        
    except ImportError:
        print("Warning: openpyxl not installed", file=sys.stderr)
        return None, "openpyxl library not installed"
    except Exception as e:
        print(f"openpyxl parsing failed: {str(e)}", file=sys.stderr)
        return None, str(e)

def parse_excel_pandas(file_path, config):
    """Parse Excel file using pandas (supports both .xlsx and .xls)"""
    try:
        import pandas as pd
        
        print(f"Opening Excel file with pandas: {file_path}", file=sys.stderr)
        
        # Read all sheets or specific sheet
        if config['sheet'] is not None:
            try:
                # Try as sheet index first
                sheet_param = int(config['sheet'])
            except ValueError:
                # It's a sheet name
                sheet_param = config['sheet']
            
            df_dict = pd.read_excel(file_path, sheet_name=sheet_param, nrows=config['max_rows'])
            
            # Pandas returns DataFrame if single sheet, dict if multiple
            if not isinstance(df_dict, dict):
                df_dict = {config['sheet']: df_dict}
        else:
            # Read all sheets
            df_dict = pd.read_excel(file_path, sheet_name=None, nrows=config['max_rows'])
        
        sheet_data = {}
        
        for sheet_name, df in df_dict.items():
            # Convert DataFrame to list of lists
            # Replace NaN with empty string
            df_filled = df.fillna('')
            
            # Include column headers
            rows_data = [df.columns.tolist()] + df_filled.values.tolist()
            
            # Convert all values to strings
            rows_data = [[str(cell) for cell in row] for row in rows_data]
            
            sheet_data[sheet_name] = {
                'rows': rows_data,
                'row_count': len(df),
                'col_count': len(df.columns)
            }
        
        return sheet_data, None
        
    except ImportError:
        print("Warning: pandas not installed", file=sys.stderr)
        return None, "pandas library not installed"
    except Exception as e:
        print(f"pandas parsing failed: {str(e)}", file=sys.stderr)
        return None, str(e)

def format_output(sheet_data, output_format):
    """Format the extracted data according to the specified format"""
    
    if output_format == 'json':
        # Return as JSON (already in dict format)
        return sheet_data
    
    elif output_format == 'csv':
        # Convert to CSV format
        csv_output = {}
        for sheet_name, data in sheet_data.items():
            csv_lines = []
            for row in data['rows']:
                # Escape commas and quotes
                escaped_row = [f'"{cell}"' if ',' in cell or '"' in cell else cell for cell in row]
                csv_lines.append(','.join(escaped_row))
            csv_output[sheet_name] = '\n'.join(csv_lines)
        return csv_output
    
    else:  # text format
        # Convert to readable text
        text_output = {}
        for sheet_name, data in sheet_data.items():
            lines = [f"=== Sheet: {sheet_name} ===", ""]
            
            for i, row in enumerate(data['rows']):
                # Format as tab-separated for readability
                line = '\t'.join(row)
                lines.append(f"Row {i+1}: {line}")
            
            lines.append("")
            lines.append(f"Total rows: {data['row_count']}, Total columns: {data['col_count']}")
            
            text_output[sheet_name] = '\n'.join(lines)
        
        return text_output

def parse_excel(config):
    """Main Excel parsing function"""
    file_path = config['file_path']
    
    # Verify file exists
    if not os.path.exists(file_path):
        return {
            'success': False,
            'error': f'File not found: {file_path}'
        }
    
    # Get file info
    file_size = os.path.getsize(file_path)
    file_size_mb = file_size / (1024 * 1024)
    file_ext = Path(file_path).suffix.lower()
    
    print(f"Processing Excel file: {file_path} ({file_size_mb:.2f} MB, {file_ext})", file=sys.stderr)
    
    # Try parsing with pandas first (supports both .xlsx and .xls)
    sheet_data, error = parse_excel_pandas(file_path, config)
    method_used = 'pandas'
    
    # Fallback to openpyxl if pandas failed (only for .xlsx)
    if not sheet_data and file_ext == '.xlsx':
        print("Trying openpyxl as fallback...", file=sys.stderr)
        sheet_data, error = parse_excel_openpyxl(file_path, config)
        method_used = 'openpyxl'
    
    if not sheet_data:
        return {
            'success': False,
            'error': f'Failed to parse Excel file: {error}'
        }
    
    # Format output
    formatted_data = format_output(sheet_data, config['output_format'])
    
    # Calculate total rows
    total_rows = sum(data['row_count'] for data in sheet_data.values())
    
    # Return result
    return {
        'success': True,
        'data': formatted_data,
        'sheet_count': len(sheet_data),
        'sheet_names': list(sheet_data.keys()),
        'total_rows': total_rows,
        'method_used': method_used,
        'file_size_mb': file_size_mb,
        'output_format': config['output_format']
    }

def main():
    """Main entry point"""
    try:
        # Parse arguments
        config = parse_arguments()
        
        if 'error' in config:
            print(json.dumps(config))
            sys.exit(1)
        
        # Parse Excel
        result = parse_excel(config)
        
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
