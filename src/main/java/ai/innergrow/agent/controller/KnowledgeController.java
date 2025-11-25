package ai.innergrow.agent.controller;

import ai.innergrow.agent.service.KnowledgeService;
import ai.innergrow.agent.vector.store.VectorSearchResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST API for knowledge base management
 */
@Slf4j
@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {
    
    private final KnowledgeService knowledgeService;
    
    /**
     * Add a document to the knowledge base
     * POST /api/knowledge/documents
     */
    @PostMapping("/documents")
    public ResponseEntity<Map<String, String>> addDocument(@RequestBody AddDocumentRequest request) {
        log.info("Adding document: {}", request.getDocumentId());
        
        knowledgeService.addDocument(
                request.getDocumentId(),
                request.getContent(),
                request.getMetadata() != null ? request.getMetadata() : new HashMap<>()
        );
        
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "documentId", request.getDocumentId(),
                "message", "Document added to knowledge base"
        ));
    }
    
    /**
     * Search the knowledge base
     * POST /api/knowledge/search
     */
    @PostMapping("/search")
    public ResponseEntity<SearchResponse> search(@RequestBody SearchRequest request) {
        log.info("Searching knowledge base: {}", request.getQuery());
        
        int topK = request.getTopK() != null ? request.getTopK() : 5;
        List<VectorSearchResult> results = knowledgeService.search(request.getQuery(), topK);
        
        return ResponseEntity.ok(SearchResponse.builder()
                .query(request.getQuery())
                .results(results)
                .totalResults(results.size())
                .build());
    }
    
    /**
     * Delete a document
     * DELETE /api/knowledge/documents/{documentId}
     */
    @DeleteMapping("/documents/{documentId}")
    public ResponseEntity<Map<String, String>> deleteDocument(@PathVariable String documentId) {
        log.info("Deleting document: {}", documentId);
        
        knowledgeService.deleteDocument(documentId);
        
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "documentId", documentId,
                "message", "Document deleted"
        ));
    }
    
    /**
     * Clear all documents
     * DELETE /api/knowledge/documents
     */
    @DeleteMapping("/documents")
    public ResponseEntity<Map<String, String>> clearAll() {
        log.info("Clearing all documents");
        
        knowledgeService.clearAll();
        
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Knowledge base cleared"
        ));
    }
    
    // Request/Response DTOs
    
    @Data
    public static class AddDocumentRequest {
        private String documentId;
        private String content;
        private Map<String, Object> metadata;
    }
    
    @Data
    public static class SearchRequest {
        private String query;
        private Integer topK;
    }
    
    @Data
    @lombok.Builder
    public static class SearchResponse {
        private String query;
        private List<VectorSearchResult> results;
        private int totalResults;
    }
}
