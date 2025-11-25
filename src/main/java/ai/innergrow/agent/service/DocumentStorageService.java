package ai.innergrow.agent.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service for storing and retrieving parsed documents in Markdown format
 * Separates document parsing from vectorization
 */
@Slf4j
@Service
public class DocumentStorageService {
    
    private final Path storageRoot;
    
    public DocumentStorageService(@Value("${app.document.storage.path:./data/documents}") String storagePath) {
        this.storageRoot = Paths.get(storagePath);
        initializeStorage();
    }
    
    private void initializeStorage() {
        try {
            Files.createDirectories(storageRoot);
            log.info("Document storage initialized at: {}", storageRoot.toAbsolutePath());
        } catch (IOException e) {
            log.error("Failed to initialize document storage", e);
            throw new RuntimeException("Storage initialization failed", e);
        }
    }
    
    /**
     * Save a parsed document in Markdown format
     * @param documentId Unique document ID
     * @param content Document content in Markdown
     * @param metadata Document metadata
     * @return Saved document info
     */
    public DocumentInfo saveDocument(String documentId, String content, Map<String, Object> metadata) {
        try {
            // Create document-specific directory
            Path docDir = storageRoot.resolve(sanitizeFilename(documentId));
            Files.createDirectories(docDir);
            
            // Save markdown content
            Path contentPath = docDir.resolve("content.md");
            Files.writeString(contentPath, content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            
            // Save metadata as JSON
            Path metadataPath = docDir.resolve("metadata.json");
            Map<String, Object> enrichedMetadata = new HashMap<>(metadata);
            enrichedMetadata.put("document_id", documentId);
            enrichedMetadata.put("stored_at", LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME));
            enrichedMetadata.put("content_length", content.length());
            enrichedMetadata.put("vectorized", false); // Not vectorized yet
            
            String metadataJson = new com.fasterxml.jackson.databind.ObjectMapper()
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(enrichedMetadata);
            Files.writeString(metadataPath, metadataJson, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            
            log.info("Document saved: {} ({} chars)", documentId, content.length());
            
            return DocumentInfo.builder()
                    .documentId(documentId)
                    .contentPath(contentPath.toString())
                    .metadataPath(metadataPath.toString())
                    .contentLength(content.length())
                    .metadata(enrichedMetadata)
                    .build();
            
        } catch (Exception e) {
            log.error("Failed to save document: {}", documentId, e);
            throw new RuntimeException("Document save failed", e);
        }
    }
    
    /**
     * Retrieve a document by ID (loads full content - use with caution for large files)
     * @param documentId Document ID
     * @return Document info with content
     */
    public Optional<DocumentInfo> getDocument(String documentId) {
        try {
            Path docDir = storageRoot.resolve(sanitizeFilename(documentId));
            if (!Files.exists(docDir)) {
                return Optional.empty();
            }
            
            Path contentPath = docDir.resolve("content.md");
            Path metadataPath = docDir.resolve("metadata.json");
            
            if (!Files.exists(contentPath)) {
                return Optional.empty();
            }
            
            // Read content (warning: loads entire file into memory)
            String content = Files.readString(contentPath);
            
            Map<String, Object> metadata = new HashMap<>();
            if (Files.exists(metadataPath)) {
                String metadataJson = Files.readString(metadataPath);
                metadata = new com.fasterxml.jackson.databind.ObjectMapper()
                        .readValue(metadataJson, Map.class);
            }
            
            return Optional.of(DocumentInfo.builder()
                    .documentId(documentId)
                    .content(content)
                    .contentPath(contentPath.toString())
                    .metadataPath(metadataPath.toString())
                    .contentLength(content.length())
                    .metadata(metadata)
                    .build());
            
        } catch (Exception e) {
            log.error("Failed to retrieve document: {}", documentId, e);
            return Optional.empty();
        }
    }
    
    /**
     * Get document content path for streaming access
     * @param documentId Document ID
     * @return Path to content file
     */
    public Optional<Path> getDocumentContentPath(String documentId) {
        try {
            Path docDir = storageRoot.resolve(sanitizeFilename(documentId));
            Path contentPath = docDir.resolve("content.md");
            
            if (Files.exists(contentPath)) {
                return Optional.of(contentPath);
            }
            return Optional.empty();
        } catch (Exception e) {
            log.error("Failed to get document path: {}", documentId, e);
            return Optional.empty();
        }
    }
    
    /**
     * Get document metadata without loading content
     * @param documentId Document ID
     * @return Metadata map
     */
    public Optional<Map<String, Object>> getDocumentMetadata(String documentId) {
        try {
            Path metadataPath = storageRoot.resolve(sanitizeFilename(documentId)).resolve("metadata.json");
            
            if (Files.exists(metadataPath)) {
                String metadataJson = Files.readString(metadataPath);
                Map<String, Object> metadata = new com.fasterxml.jackson.databind.ObjectMapper()
                        .readValue(metadataJson, Map.class);
                return Optional.of(metadata);
            }
            return Optional.empty();
        } catch (Exception e) {
            log.error("Failed to get document metadata: {}", documentId, e);
            return Optional.empty();
        }
    }
    
    /**
     * List all documents
     * @return List of document IDs with basic info
     */
    public List<DocumentSummary> listDocuments() {
        try {
            return Files.list(storageRoot)
                    .filter(Files::isDirectory)
                    .map(dir -> {
                        String docId = dir.getFileName().toString();
                        Path metadataPath = dir.resolve("metadata.json");
                        
                        Map<String, Object> metadata = new HashMap<>();
                        if (Files.exists(metadataPath)) {
                            try {
                                String metadataJson = Files.readString(metadataPath);
                                metadata = new com.fasterxml.jackson.databind.ObjectMapper()
                                        .readValue(metadataJson, Map.class);
                            } catch (Exception e) {
                                log.warn("Failed to read metadata for: {}", docId);
                            }
                        }
                        
                        return DocumentSummary.builder()
                                .documentId(docId)
                                .source((String) metadata.get("source"))
                                .storedAt((String) metadata.get("stored_at"))
                                .contentLength((Integer) metadata.getOrDefault("content_length", 0))
                                .vectorized((Boolean) metadata.getOrDefault("vectorized", false))
                                .build();
                    })
                    .collect(Collectors.toList());
            
        } catch (Exception e) {
            log.error("Failed to list documents", e);
            return Collections.emptyList();
        }
    }
    
    /**
     * Mark document as vectorized
     * @param documentId Document ID
     */
    public void markAsVectorized(String documentId) {
        try {
            Path metadataPath = storageRoot.resolve(sanitizeFilename(documentId)).resolve("metadata.json");
            if (Files.exists(metadataPath)) {
                String metadataJson = Files.readString(metadataPath);
                Map<String, Object> metadata = new com.fasterxml.jackson.databind.ObjectMapper()
                        .readValue(metadataJson, Map.class);
                
                metadata.put("vectorized", true);
                metadata.put("vectorized_at", LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME));
                
                String updatedJson = new com.fasterxml.jackson.databind.ObjectMapper()
                        .writerWithDefaultPrettyPrinter()
                        .writeValueAsString(metadata);
                Files.writeString(metadataPath, updatedJson, StandardOpenOption.TRUNCATE_EXISTING);
                
                log.info("Document marked as vectorized: {}", documentId);
            }
        } catch (Exception e) {
            log.error("Failed to mark document as vectorized: {}", documentId, e);
        }
    }
    
    /**
     * Delete a document
     * @param documentId Document ID
     */
    public void deleteDocument(String documentId) {
        try {
            Path docDir = storageRoot.resolve(sanitizeFilename(documentId));
            if (Files.exists(docDir)) {
                Files.walk(docDir)
                        .sorted(Comparator.reverseOrder())
                        .forEach(path -> {
                            try {
                                Files.delete(path);
                            } catch (IOException e) {
                                log.warn("Failed to delete: {}", path);
                            }
                        });
                log.info("Document deleted: {}", documentId);
            }
        } catch (Exception e) {
            log.error("Failed to delete document: {}", documentId, e);
        }
    }
    
    private String sanitizeFilename(String filename) {
        return filename.replaceAll("[^a-zA-Z0-9_-]", "_");
    }
    
    // DTOs
    
    @lombok.Data
    @lombok.Builder
    public static class DocumentInfo {
        private String documentId;
        private String content;
        private String contentPath;
        private String metadataPath;
        private int contentLength;
        private Map<String, Object> metadata;
    }
    
    @lombok.Data
    @lombok.Builder
    public static class DocumentSummary {
        private String documentId;
        private String source;
        private String storedAt;
        private int contentLength;
        private boolean vectorized;
    }
}
