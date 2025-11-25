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
 * PDF Parser Tool - Extracts text from PDFs with OCR support
 * Delegates to Python script for actual processing
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PDFParserTool implements Tool {
    
    private final PythonExecutor pythonExecutor;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    private static final String SCRIPT_NAME = "pdf_parser.py";
    private static final long PDF_PROCESSING_TIMEOUT = 600; // 10 minutes for large PDFs
    
    @Override
    public String getName() {
        return "pdf_parser";
    }
    
    @Override
    public String getDescription() {
        return "Extracts text from PDF files. Supports both text-based and scanned PDFs with OCR. " +
               "Can handle large PDFs (hundreds of MB) and automatically detects the best extraction method.";
    }
    
    @Override
    public Map<String, ToolParameter> getParameters() {
        return Map.of(
                "file_path", ToolParameter.builder()
                        .name("file_path")
                        .description("Absolute path to the PDF file")
                        .type("string")
                        .required(true)
                        .example("/path/to/document.pdf")
                        .build(),
                
                "ocr_mode", ToolParameter.builder()
                        .name("ocr_mode")
                        .description("OCR mode: 'auto' (try text first, OCR if needed), 'force' (always use OCR), 'disable' (never use OCR)")
                        .type("string")
                        .required(false)
                        .defaultValue("auto")
                        .example("auto")
                        .build(),
                
                "language", ToolParameter.builder()
                        .name("language")
                        .description("OCR language: 'eng' (English), 'chi_sim' (Simplified Chinese), 'eng+chi_sim' (both)")
                        .type("string")
                        .required(false)
                        .defaultValue("eng")
                        .example("eng+chi_sim")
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
            String ocrMode = (String) parameters.getOrDefault("ocr_mode", "auto");
            String language = (String) parameters.getOrDefault("language", "eng");
            
            log.info("Parsing PDF: {} (OCR mode: {}, Language: {})", filePath, ocrMode, language);
            
            // Build script arguments
            List<String> args = new ArrayList<>();
            args.add(filePath);
            args.add("--ocr-mode");
            args.add(ocrMode);
            args.add("--language");
            args.add(language);
            
            // Execute Python script
            PythonExecutor.ExecutionResult execResult = pythonExecutor.executeScript(
                    SCRIPT_NAME, 
                    args, 
                    PDF_PROCESSING_TIMEOUT
            );
            
            long executionTime = System.currentTimeMillis() - startTime;
            
            // Check execution success
            if (!execResult.isSuccess()) {
                log.error("PDF parsing failed: {}", execResult.getError());
                return ToolResult.builder()
                        .success(false)
                        .toolName(getName())
                        .error("PDF parsing failed: " + execResult.getError())
                        .executionTimeMs(executionTime)
                        .build();
            }
            
            // Parse JSON output from Python script
            String output = execResult.getOutput().trim();
            Map<String, Object> result = objectMapper.readValue(output, Map.class);
            
            // Check if Python script succeeded
            if (!(Boolean) result.getOrDefault("success", false)) {
                String error = (String) result.getOrDefault("error", "Unknown error");
                log.error("PDF parsing failed: {}", error);
                return ToolResult.builder()
                        .success(false)
                        .toolName(getName())
                        .error("PDF parsing failed: " + error)
                        .executionTimeMs(executionTime)
                        .build();
            }
            
            // Extract text
            String text = (String) result.get("text");
            Integer pageCount = (Integer) result.get("page_count");
            String methodUsed = (String) result.get("method_used");
            
            log.info("PDF parsed successfully: {} pages, {} chars, method: {}, time: {}ms",
                    pageCount, text.length(), methodUsed, executionTime);
            
            // Build metadata
            Map<String, Object> metadata = Map.of(
                    "page_count", pageCount,
                    "method_used", methodUsed,
                    "text_length", text.length(),
                    "file_size_mb", result.getOrDefault("file_size_mb", 0.0)
            );
            
            // Return result
            ToolResult toolResult = ToolResult.builder()
                    .success(true)
                    .toolName(getName())
                    .data(text)
                    .executionTimeMs(executionTime)
                    .build();
            
            toolResult.getMetadata().putAll(metadata);
            
            return toolResult;
            
        } catch (Exception e) {
            long executionTime = System.currentTimeMillis() - startTime;
            log.error("PDF parser tool failed", e);
            return ToolResult.builder()
                    .success(false)
                    .toolName(getName())
                    .error("PDF parsing error: " + e.getMessage())
                    .executionTimeMs(executionTime)
                    .build();
        }
    }
}
