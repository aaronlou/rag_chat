package ai.innergrow.agent.controller;

import ai.innergrow.agent.service.KnowledgeService;
import ai.innergrow.agent.service.DocumentStorageService;
import ai.innergrow.agent.tools.external.PDFParserTool;
import ai.innergrow.agent.core.tool.ToolResult;
import ai.innergrow.agent.vector.store.QdrantVectorStore;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Controller for PDF processing operations
 * Supports two-stage flow: Parse → Store Markdown, then optionally Vectorize
 */
@Slf4j
@RestController
@RequestMapping("/api/pdf")
@RequiredArgsConstructor
public class PDFController {
    
    private final PDFParserTool pdfParserTool;
    private final KnowledgeService knowledgeService;
    private final DocumentStorageService documentStorageService;
    private final QdrantVectorStore qdrantVectorStore;
    
    /**
     * Parse a PDF file
     * POST /api/pdf/parse
     */
    @PostMapping("/parse")
    public ResponseEntity<Map<String, Object>> parsePDF(@RequestBody ParsePDFRequest request) {
        log.info("Parsing PDF: {}", request.getFilePath());
        
        // Build tool parameters
        Map<String, Object> params = new HashMap<>();
        params.put("file_path", request.getFilePath());
        params.put("ocr_mode", request.getOcrMode() != null ? request.getOcrMode() : "auto");
        params.put("language", request.getLanguage() != null ? request.getLanguage() : "eng");
        
        // Execute PDF parser tool
        ToolResult result = pdfParserTool.execute(params);
        
        // Build response
        Map<String, Object> response = new HashMap<>();
        response.put("success", result.isSuccess());
        
        if (result.isSuccess()) {
            response.put("text", result.getData());
            response.put("metadata", result.getMetadata());
            response.put("executionTimeMs", result.getExecutionTimeMs());
        } else {
            response.put("error", result.getError());
        }
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * STAGE 1: Upload and parse PDF to Markdown (no vectorization)
     * POST /api/pdf/parse-to-markdown
     */
    @PostMapping("/parse-to-markdown")
    public ResponseEntity<Map<String, Object>> parseToMarkdown(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "ocrMode", defaultValue = "auto") String ocrMode,
            @RequestParam(value = "language", defaultValue = "eng") String language,
            @RequestParam(value = "documentId", required = false) String documentId) {
        
        log.info("Parsing PDF to Markdown: {}", file.getOriginalFilename());
        
        try {
            // Save uploaded file to temp directory
            Path tempDir = Files.createTempDirectory("pdf_upload_");
            Path tempFile = tempDir.resolve(file.getOriginalFilename());
            Files.copy(file.getInputStream(), tempFile, StandardCopyOption.REPLACE_EXISTING);
            
            log.info("Saved temp file: {}", tempFile.toAbsolutePath());
            
            // Parse PDF to Markdown
            Map<String, Object> params = new HashMap<>();
            params.put("file_path", tempFile.toAbsolutePath().toString());
            params.put("ocr_mode", ocrMode);
            params.put("language", language);
            params.put("output_format", "markdown");
            
            ToolResult parseResult = pdfParserTool.execute(params);
            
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
                response.put("error", "PDF parsing failed: " + parseResult.getError());
                return ResponseEntity.ok(response);
            }
            
            // Store as Markdown document
            String markdownContent = (String) parseResult.getData();
            String docId = documentId != null ? documentId : "pdf_" + System.currentTimeMillis();
            
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("source", file.getOriginalFilename());
            metadata.put("type", "pdf");
            metadata.put("size", file.getSize());
            metadata.putAll(parseResult.getMetadata());
            
            DocumentStorageService.DocumentInfo docInfo = documentStorageService.saveDocument(docId, markdownContent, metadata);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", docId);
            response.put("contentLength", markdownContent.length());
            response.put("contentPath", docInfo.getContentPath());
            response.put("metadata", parseResult.getMetadata());
            response.put("message", "PDF parsed and saved as Markdown successfully");
            response.put("vectorized", false);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Failed to parse PDF to Markdown", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Parse failed: " + e.getMessage());
            return ResponseEntity.ok(response);
        }
    }
    
    /**
     * STAGE 2: Vectorize an already-parsed document
     * POST /api/pdf/vectorize/{documentId}
     */
    @PostMapping("/vectorize/{documentId}")
    public ResponseEntity<Map<String, Object>> vectorizeDocument(@PathVariable String documentId) {
        log.info("Vectorizing document: {}", documentId);
        
        try {
            // Retrieve stored document metadata only (avoid loading large content)
            Optional<Map<String, Object>> metadataOpt = documentStorageService.getDocumentMetadata(documentId);
            
            if (metadataOpt.isEmpty()) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("error", "Document not found: " + documentId);
                return ResponseEntity.ok(response);
            }
            
            Map<String, Object> metadata = metadataOpt.get();
            
            // Check if already vectorized
            if ((Boolean) metadata.getOrDefault("vectorized", false)) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", true);
                response.put("message", "Document already vectorized");
                response.put("documentId", documentId);
                response.put("vectorized", true);
                return ResponseEntity.ok(response);
            }
            
            // Get content file path for streaming
            Optional<Path> contentPathOpt = documentStorageService.getDocumentContentPath(documentId);
            if (contentPathOpt.isEmpty()) {
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("error", "Document content file not found");
                return ResponseEntity.ok(response);
            }
            
            Path contentPath = contentPathOpt.get();
            long fileSize = Files.size(contentPath);
            
            log.info("Streaming vectorization for {} ({} MB)", 
                     documentId, fileSize / (1024.0 * 1024.0));
            
            // Use streaming vectorization (memory-efficient for large files)
            knowledgeService.addDocumentFromFile(documentId, contentPath, metadata);
            
            // Mark as vectorized
            documentStorageService.markAsVectorized(documentId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", documentId);
            response.put("contentLength", (int) fileSize);
            response.put("vectorized", true);
            response.put("message", "Document vectorized successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Failed to vectorize document: {}", documentId, e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Vectorization failed: " + e.getMessage());
            return ResponseEntity.ok(response);
        }
    }
    
    /**
     * Get stored document (Markdown content)
     * GET /api/pdf/document/{documentId}
     */
    @GetMapping("/document/{documentId}")
    public ResponseEntity<Map<String, Object>> getDocument(@PathVariable String documentId) {
        Optional<DocumentStorageService.DocumentInfo> docOpt = documentStorageService.getDocument(documentId);
        
        if (docOpt.isEmpty()) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Document not found");
            return ResponseEntity.status(404).body(response);
        }
        
        DocumentStorageService.DocumentInfo docInfo = docOpt.get();
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("documentId", documentId);
        response.put("content", docInfo.getContent());
        response.put("contentLength", docInfo.getContentLength());
        response.put("metadata", docInfo.getMetadata());
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * List all stored documents
     * GET /api/pdf/documents
     */
    @GetMapping("/documents")
    public ResponseEntity<Map<String, Object>> listDocuments() {
        List<DocumentStorageService.DocumentSummary> documents = documentStorageService.listDocuments();
        
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("count", documents.size());
        response.put("documents", documents);
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * ADMIN: Reset Qdrant collection (WARNING: Deletes all vectors!)
     * POST /api/pdf/admin/reset-vectors
     */
    @PostMapping("/admin/reset-vectors")
    public ResponseEntity<Map<String, Object>> resetVectors() {
        log.warn("Admin endpoint called: reset-vectors");
        
        try {
            qdrantVectorStore.recreateCollection();
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Vector collection recreated successfully with 1024 dimensions");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Failed to reset vectors", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Reset failed: " + e.getMessage());
            return ResponseEntity.status(500).body(response);
        }
    }
    
    /**
     * Upload PDF file and add to knowledge base
     * POST /api/pdf/upload-and-index
     */
    @PostMapping("/upload-and-index")
    public ResponseEntity<Map<String, Object>> uploadAndIndex(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "ocrMode", defaultValue = "auto") String ocrMode,
            @RequestParam(value = "language", defaultValue = "eng") String language,
            @RequestParam(value = "documentId", required = false) String documentId) {
        
        log.info("Uploading and indexing PDF: {}", file.getOriginalFilename());
        
        try {
            // Save uploaded file to temp directory
            Path tempDir = Files.createTempDirectory("pdf_upload_");
            Path tempFile = tempDir.resolve(file.getOriginalFilename());
            Files.copy(file.getInputStream(), tempFile, StandardCopyOption.REPLACE_EXISTING);
            
            log.info("Saved temp file: {}", tempFile.toAbsolutePath());
            
            // Parse PDF
            Map<String, Object> params = new HashMap<>();
            params.put("file_path", tempFile.toAbsolutePath().toString());
            params.put("ocr_mode", ocrMode);
            params.put("language", language);
            
            ToolResult parseResult = pdfParserTool.execute(params);
            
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
                response.put("error", "PDF parsing failed: " + parseResult.getError());
                return ResponseEntity.ok(response);
            }
            
            // Add to knowledge base
            String text = (String) parseResult.getData();
            String docId = documentId != null ? documentId : "pdf_" + System.currentTimeMillis();
            
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("source", file.getOriginalFilename());
            metadata.put("type", "pdf");
            metadata.put("size", file.getSize());
            metadata.putAll(parseResult.getMetadata());
            
            knowledgeService.addDocument(docId, text, metadata);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", docId);
            response.put("textLength", text.length());
            response.put("metadata", parseResult.getMetadata());
            response.put("message", "PDF uploaded and indexed successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Failed to upload and index PDF", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Upload failed: " + e.getMessage());
            return ResponseEntity.ok(response);
        }
    }
    
    /**
     * Parse PDF and add to knowledge base
     * POST /api/pdf/parse-and-index
     */
    @PostMapping("/parse-and-index")
    public ResponseEntity<Map<String, Object>> parseAndIndex(@RequestBody ParseAndIndexRequest request) {
        log.info("Parsing and indexing PDF: {}", request.getFilePath());
        
        // Step 1: Parse PDF
        Map<String, Object> params = new HashMap<>();
        params.put("file_path", request.getFilePath());
        params.put("ocr_mode", request.getOcrMode() != null ? request.getOcrMode() : "auto");
        params.put("language", request.getLanguage() != null ? request.getLanguage() : "eng");
        
        ToolResult parseResult = pdfParserTool.execute(params);
        
        if (!parseResult.isSuccess()) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "PDF parsing failed: " + parseResult.getError());
            return ResponseEntity.ok(response);
        }
        
        // Step 2: Add to knowledge base
        try {
            String text = (String) parseResult.getData();
            String documentId = request.getDocumentId() != null 
                    ? request.getDocumentId() 
                    : "pdf_" + System.currentTimeMillis();
            
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("source", request.getFilePath());
            metadata.put("type", "pdf");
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
            response.put("message", "PDF parsed and indexed successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Failed to index PDF", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", "Indexing failed: " + e.getMessage());
            return ResponseEntity.ok(response);
        }
    }
    
    // Request DTOs
    
    @Data
    public static class ParsePDFRequest {
        private String filePath;
        private String ocrMode;  // auto, force, disable
        private String language; // eng, chi_sim, eng+chi_sim
    }
    
    @Data
    public static class ParseAndIndexRequest {
        private String filePath;
        private String documentId;
        private String ocrMode;
        private String language;
        private Map<String, Object> metadata;
    }
}
