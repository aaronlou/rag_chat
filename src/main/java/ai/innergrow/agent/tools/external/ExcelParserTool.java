package ai.innergrow.agent.tools.external;

import ai.innergrow.agent.core.tool.Tool;
import ai.innergrow.agent.core.tool.ToolParameter;
import ai.innergrow.agent.core.tool.ToolResult;
import ai.innergrow.agent.tools.executor.PythonExecutor;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Excel Parser Tool - Extracts data from Excel files (.xlsx and .xls)
 * Supports multiple sheets and various output formats
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExcelParserTool implements Tool {
    
    private final PythonExecutor pythonExecutor;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    private static final String SCRIPT_NAME = "excel_parser.py";
    private static final long EXCEL_PROCESSING_TIMEOUT = 300; // 5 minutes
    
    @Override
    public String getName() {
        return "excel_parser";
    }
    
    @Override
    public String getDescription() {
        return "Extracts data from Excel files (.xlsx and .xls). " +
               "Supports multiple sheets, can read all sheets or specific sheet by name/index. " +
               "Returns data in text, JSON, or CSV format.";
    }
    
    @Override
    public Map<String, ToolParameter> getParameters() {
        return Map.of(
                "file_path", ToolParameter.builder()
                        .name("file_path")
                        .description("Absolute path to the Excel file (.xlsx or .xls)")
                        .type("string")
                        .required(true)
                        .example("/path/to/spreadsheet.xlsx")
                        .build(),
                
                "sheet", ToolParameter.builder()
                        .name("sheet")
                        .description("Sheet name or index to read (0-based). If not specified, reads all sheets.")
                        .type("string")
                        .required(false)
                        .example("Sheet1")
                        .build(),
                
                "output_format", ToolParameter.builder()
                        .name("output_format")
                        .description("Output format: 'text' (human-readable), 'json' (structured data), 'csv' (comma-separated)")
                        .type("string")
                        .required(false)
                        .defaultValue("text")
                        .example("text")
                        .build(),
                
                "max_rows", ToolParameter.builder()
                        .name("max_rows")
                        .description("Maximum number of rows to read per sheet (for large files)")
                        .type("integer")
                        .required(false)
                        .example("1000")
                        .build()
        );
    }
    
    @Override
    public ToolResult execute(Map<String, Object> parameters) {
        long startTime = System.currentTimeMillis();
        
        try {
            // Verify Python is available
            if (!pythonExecutor.isPythonAvailable()) {
                return ToolResult.failure(getName(), 
                        "Python is not available. Please ensure Python 3 is installed.");
            }
            
            // Extract parameters
            String filePath = (String) parameters.get("file_path");
            String sheet = (String) parameters.get("sheet");
            String outputFormat = (String) parameters.getOrDefault("output_format", "text");
            Object maxRowsObj = parameters.get("max_rows");
            
            log.info("Parsing Excel: {} (sheet: {}, format: {})", filePath, sheet, outputFormat);
            
            // Build script arguments
            List<String> args = new ArrayList<>();
            args.add(filePath);
            
            if (sheet != null && !sheet.isEmpty()) {
                args.add("--sheet");
                args.add(sheet);
            }
            
            args.add("--format");
            args.add(outputFormat);
            
            if (maxRowsObj != null) {
                args.add("--max-rows");
                args.add(maxRowsObj.toString());
            }
            
            // Execute Python script
            PythonExecutor.ExecutionResult execResult = pythonExecutor.executeScript(
                    SCRIPT_NAME, 
                    args, 
                    EXCEL_PROCESSING_TIMEOUT
            );
            
            long executionTime = System.currentTimeMillis() - startTime;
            
            // Check execution success
            if (!execResult.isSuccess()) {
                log.error("Excel parsing failed: {}", execResult.getError());
                return ToolResult.builder()
                        .success(false)
                        .toolName(getName())
                        .error("Excel parsing failed: " + execResult.getError())
                        .executionTimeMs(executionTime)
                        .build();
            }
            
            // Parse JSON output from Python script
            String output = execResult.getOutput().trim();
            Map<String, Object> result = objectMapper.readValue(output, Map.class);
            
            // Check if Python script succeeded
            if (!(Boolean) result.getOrDefault("success", false)) {
                String error = (String) result.getOrDefault("error", "Unknown error");
                log.error("Excel parsing failed: {}", error);
                return ToolResult.builder()
                        .success(false)
                        .toolName(getName())
                        .error("Excel parsing failed: " + error)
                        .executionTimeMs(executionTime)
                        .build();
            }
            
            // Extract data
            Object data = result.get("data");
            Integer sheetCount = (Integer) result.get("sheet_count");
            List<String> sheetNames = (List<String>) result.get("sheet_names");
            Integer totalRows = (Integer) result.get("total_rows");
            String methodUsed = (String) result.get("method_used");
            
            log.info("Excel parsed successfully: {} sheets, {} total rows, method: {}, time: {}ms",
                    sheetCount, totalRows, methodUsed, executionTime);
            
            // Build metadata
            Map<String, Object> metadata = Map.of(
                    "sheet_count", sheetCount,
                    "sheet_names", sheetNames,
                    "total_rows", totalRows,
                    "method_used", methodUsed,
                    "output_format", outputFormat,
                    "file_size_mb", result.getOrDefault("file_size_mb", 0.0)
            );
            
            // Return result
            ToolResult toolResult = ToolResult.builder()
                    .success(true)
                    .toolName(getName())
                    .data(data)
                    .executionTimeMs(executionTime)
                    .build();
            
            toolResult.getMetadata().putAll(metadata);
            
            return toolResult;
            
        } catch (Exception e) {
            long executionTime = System.currentTimeMillis() - startTime;
            log.error("Excel parser tool failed", e);
            return ToolResult.builder()
                    .success(false)
                    .toolName(getName())
                    .error("Excel parsing error: " + e.getMessage())
                    .executionTimeMs(executionTime)
                    .build();
        }
    }
}
