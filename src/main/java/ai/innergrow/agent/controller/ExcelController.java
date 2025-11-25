package ai.innergrow.agent.controller;

import ai.innergrow.agent.service.DocumentStorageService;
import ai.innergrow.agent.service.KnowledgeService;
import ai.innergrow.agent.tools.external.ExcelParserTool;
import ai.innergrow.agent.core.tool.ToolResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/**
 * Controller for Excel file processing operations
 */
@Slf4j
@RestController
@RequestMapping("/api/excel")
@RequiredArgsConstructor
public class ExcelController {
    
    private final ExcelParserTool excelParserTool;
    private final KnowledgeService knowledgeService;
    private final DocumentStorageService documentStorageService;
    
    /**
     * Parse an Excel file
     * POST /api/excel/parse
     */
    @PostMapping("/parse")
    public ResponseEntity<Map<String, Object>> parseExcel(@RequestBody ParseExcelRequest request) {
        log.info("Parsing Excel: {}", request.getFilePath());
        
        // Build tool parameters
        Map<String, Object> params = new HashMap<>();
        params.put("file_path", request.getFilePath());
        
        if (request.getSheet() != null) {
            params.put("sheet", request.getSheet());
        }
        if (request.getOutputFormat() != null) {
            params.put("output_format", request.getOutputFormat());
        }
        if (request.getMaxRows() != null) {
            params.put("max_rows", request.getMaxRows());
        }
        
        // Execute Excel parser tool
        ToolResult result = excelParserTool.execute(params);
        
        // Build response
        Map<String, Object> response = new HashMap<>();
        response.put("success", result.isSuccess());
        
        if (result.isSuccess()) {
            response.put("data", result.getData());
            response.put("metadata", result.getMetadata());
            response.put("executionTimeMs", result.getExecutionTimeMs());
        } else {
            response.put("error", result.getError());
        }
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * STAGE 1: Parse Excel to text and store (no vectorization yet)
     * POST /api/excel/parse-to-text
     */
    @PostMapping("/parse-to-text")
    public ResponseEntity<Map<String, Object>> parseToText(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "sheet", required = false) String sheet,
            @RequestParam(value = "maxRows", required = false) Integer maxRows,
            @RequestParam(value = "documentId") String documentId) {
        
        log.info("Parsing Excel to text: {}", file.getOriginalFilename());
        
        try {
            // Save uploaded file to temp directory
            Path tempDir = Files.createTempDirectory("excel_upload_");
            Path tempFile = tempDir.resolve(file.getOriginalFilename());
            Files.copy(file.getInputStream(), tempFile, StandardCopyOption.REPLACE_EXISTING);
            
            // Parse Excel
            Map<String, Object> params = new HashMap<>();
            params.put("file_path", tempFile.toAbsolutePath().toString());
            params.put("output_format", "text");
            if (sheet != null) params.put("sheet", sheet);
            if (maxRows != null) params.put("max_rows", maxRows);
            
            ToolResult parseResult = excelParserTool.execute(params);
            
            // Clean up temp file
            try {
                Files.deleteIfExists(tempFile);
                Files.deleteIfExists(tempDir);
            } catch (IOException e) {
                log.warn("Failed to delete temp file: {}", e.getMessage());
            }
            
            if (!parseResult.isSuccess()) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("error", "Excel parsing failed: " + parseResult.getError());
                return ResponseEntity.ok(response);
            }
            
            // Combine all sheets into text
            @SuppressWarnings("unchecked")
            Map<String, String> sheetData = (Map<String, String>) parseResult.getData();
            StringBuilder combinedText = new StringBuilder();
            for (Map.Entry<String, String> entry : sheetData.entrySet()) {
                combinedText.append(entry.getValue()).append("\n\n");
            }
            String text = combinedText.toString();
            
            // Store document (STAGE 1 - not vectorized yet)
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("source", file.getOriginalFilename());
            metadata.put("type", "excel");
            metadata.put("size", file.getSize());
            metadata.put("method_used", parseResult.getMetadata().get("method_used"));
            metadata.putAll(parseResult.getMetadata());
            
            documentStorageService.saveDocument(documentId, text, metadata);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", documentId);
            response.put("textLength", text.length());
            response.put("metadata", metadata);
            response.put("message", "Excel parsed and stored successfully (not vectorized yet)");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Failed to parse Excel", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Parse failed: " + e.getMessage());
            return ResponseEntity.ok(response);
        }
    }
    
    /**
     * STAGE 2: Vectorize an already-parsed document
     * POST /api/excel/vectorize/{documentId}
     */
    @PostMapping("/vectorize/{documentId}")
    public ResponseEntity<Map<String, Object>> vectorizeDocument(@PathVariable String documentId) {
        log.info("Vectorizing document: {}", documentId);
        
        try {
            // Retrieve stored document
            var docInfoOpt = documentStorageService.getDocument(documentId);
            if (docInfoOpt.isEmpty()) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("error", "Document not found: " + documentId);
                return ResponseEntity.status(404).body(response);
            }
            
            DocumentStorageService.DocumentInfo docInfo = docInfoOpt.get();
            
            // Add to knowledge base (vectorize)
            knowledgeService.addDocument(documentId, docInfo.getContent(), docInfo.getMetadata());
            
            // Mark as vectorized
            documentStorageService.markAsVectorized(documentId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", documentId);
            response.put("message", "Document vectorized successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Failed to vectorize document", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Vectorization failed: " + e.getMessage());
            return ResponseEntity.ok(response);
        }
    }
    
    /**
     * Upload Excel file and add to knowledge base
     * POST /api/excel/upload-and-index
     */
    @PostMapping("/upload-and-index")
    public ResponseEntity<Map<String, Object>> uploadAndIndex(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "sheet", required = false) String sheet,
            @RequestParam(value = "maxRows", required = false) Integer maxRows,
            @RequestParam(value = "documentId", required = false) String documentId) {
        
        log.info("Uploading and indexing Excel: {}", file.getOriginalFilename());
        
        try {
            // Save uploaded file to temp directory
            Path tempDir = Files.createTempDirectory("excel_upload_");
            Path tempFile = tempDir.resolve(file.getOriginalFilename());
            Files.copy(file.getInputStream(), tempFile, StandardCopyOption.REPLACE_EXISTING);
            
            log.info("Saved temp file: {}", tempFile.toAbsolutePath());
            
            // Parse Excel
            Map<String, Object> params = new HashMap<>();
            params.put("file_path", tempFile.toAbsolutePath().toString());
            params.put("output_format", "text");
            if (sheet != null) params.put("sheet", sheet);
            if (maxRows != null) params.put("max_rows", maxRows);
            
            ToolResult parseResult = excelParserTool.execute(params);
            
            // Clean up temp file
            try {
                Files.deleteIfExists(tempFile);
                Files.deleteIfExists(tempDir);
            } catch (IOException e) {
                log.warn("Failed to delete temp file: {}", e.getMessage());
            }
            
            if (!parseResult.isSuccess()) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("error", "Excel parsing failed: " + parseResult.getError());
                return ResponseEntity.ok(response);
            }
            
            // Add to knowledge base
            @SuppressWarnings("unchecked")
            Map<String, String> sheetData = (Map<String, String>) parseResult.getData();
            
            String docId = documentId != null ? documentId : "excel_" + System.currentTimeMillis();
            
            // Combine all sheets into one text
            StringBuilder combinedText = new StringBuilder();
            for (Map.Entry<String, String> entry : sheetData.entrySet()) {
                combinedText.append(entry.getValue()).append("\n\n");
            }
            
            String text = combinedText.toString();
            
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("source", file.getOriginalFilename());
            metadata.put("type", "excel");
            metadata.put("size", file.getSize());
            metadata.putAll(parseResult.getMetadata());
            
            knowledgeService.addDocument(docId, text, metadata);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", docId);
            response.put("textLength", text.length());
            response.put("metadata", parseResult.getMetadata());
            response.put("message", "Excel uploaded and indexed successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Failed to upload and index Excel", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Upload failed: " + e.getMessage());
            return ResponseEntity.ok(response);
        }
    }
    
    /**
     * Parse Excel and add to knowledge base
     * POST /api/excel/parse-and-index
     */
    @PostMapping("/parse-and-index")
    public ResponseEntity<Map<String, Object>> parseAndIndex(@RequestBody ParseAndIndexRequest request) {
        log.info("Parsing and indexing Excel: {}", request.getFilePath());
        
        // Step 1: Parse Excel (force text format for indexing)
        Map<String, Object> params = new HashMap<>();
        params.put("file_path", request.getFilePath());
        params.put("output_format", "text");
        
        if (request.getSheet() != null) {
            params.put("sheet", request.getSheet());
        }
        if (request.getMaxRows() != null) {
            params.put("max_rows", request.getMaxRows());
        }
        
        ToolResult parseResult = excelParserTool.execute(params);
        
        if (!parseResult.isSuccess()) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Excel parsing failed: " + parseResult.getError());
            return ResponseEntity.ok(response);
        }
        
        // Step 2: Add to knowledge base
        try {
            @SuppressWarnings("unchecked")
            Map<String, String> sheetData = (Map<String, String>) parseResult.getData();
            
            String documentId = request.getDocumentId() != null 
                    ? request.getDocumentId() 
                    : "excel_" + System.currentTimeMillis();
            
            // Combine all sheets into one text
            StringBuilder combinedText = new StringBuilder();
            for (Map.Entry<String, String> entry : sheetData.entrySet()) {
                combinedText.append(entry.getValue()).append("\n\n");
            }
            
            String text = combinedText.toString();
            
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("source", request.getFilePath());
            metadata.put("type", "excel");
            metadata.putAll(parseResult.getMetadata());
            
            if (request.getMetadata() != null) {
                metadata.putAll(request.getMetadata());
            }
            
            knowledgeService.addDocument(documentId, text, metadata);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", documentId);
            response.put("textLength", text.length());
            response.put("metadata", parseResult.getMetadata());
            response.put("message", "Excel parsed and indexed successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Failed to index Excel", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Indexing failed: " + e.getMessage());
            return ResponseEntity.ok(response);
        }
    }
    
    // Request DTOs
    
    @Data
    public static class ParseExcelRequest {
        private String filePath;
        private String sheet;        // Sheet name or index
        private String outputFormat; // text, json, csv
        private Integer maxRows;
    }
    
    @Data
    public static class ParseAndIndexRequest {
        private String filePath;
        private String documentId;
        private String sheet;
        private Integer maxRows;
        private Map<String, Object> metadata;
    }
}
