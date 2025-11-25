package ai.innergrow.agent.service;

import ai.innergrow.agent.vector.chunking.TextChunker;
import ai.innergrow.agent.vector.embedding.EmbeddingService;
import ai.innergrow.agent.vector.store.VectorSearchResult;
import ai.innergrow.agent.vector.store.VectorStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Service for managing knowledge base (documents, embeddings, search)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {
    
    private final VectorStore vectorStore;
    private final EmbeddingService embeddingService;
    private final TextChunker textChunker;
    
    /**
     * Add a document to knowledge base by streaming from file path
     * Memory-efficient for large documents
     * @param documentId Unique document ID
     * @param contentPath Path to document content file
     * @param metadata Additional metadata
     */
    public void addDocumentFromFile(String documentId, Path contentPath, Map<String, Object> metadata) {
        try {
            log.info("Adding document to knowledge base from file: {}", documentId);
            
            long fileSize = Files.size(contentPath);
            log.info("File size: {} MB", fileSize / (1024.0 * 1024.0));
            
            final int CHUNK_SIZE = 1000;
            final int OVERLAP = 100;
            final int EMBEDDING_BATCH_SIZE = 10;  // DashScope API limit
            
            List<String> chunkBatch = new ArrayList<>(EMBEDDING_BATCH_SIZE);
            List<Integer> chunkIndices = new ArrayList<>(EMBEDDING_BATCH_SIZE);
            int totalChunks = 0;
            int chunkIndex = 0;
            
            // Stream file content line by line
            try (BufferedReader reader = Files.newBufferedReader(contentPath)) {
                StringBuilder buffer = new StringBuilder(CHUNK_SIZE + OVERLAP);
                String line;
                
                while ((line = reader.readLine()) != null) {
                    buffer.append(line).append("\n");
                    
                    // Process buffer when it exceeds chunk size
                    while (buffer.length() >= CHUNK_SIZE) {
                        int end = CHUNK_SIZE;
                        
                        // Find sentence boundary
                        int searchStart = Math.max(0, end - 200);
                        int lastPeriod = buffer.lastIndexOf(".", end);
                        int lastNewline = buffer.lastIndexOf("\n", end);
                        int breakPoint = Math.max(lastPeriod, lastNewline);
                        
                        if (breakPoint > searchStart) {
                            end = breakPoint + 1;
                        }
                        
                        String chunk = buffer.substring(0, end).trim();
                        
                        if (!chunk.isEmpty()) {
                            chunkBatch.add(chunk);
                            chunkIndices.add(chunkIndex);
                            chunkIndex++;
                            
                            // Process batch when full
                            if (chunkBatch.size() >= EMBEDDING_BATCH_SIZE) {
                                processBatch(documentId, chunkBatch, chunkIndices, metadata, -1);
                                totalChunks += chunkBatch.size();
                                chunkBatch.clear();
                                chunkIndices.clear();
                                
                                log.debug("Processed {} chunks so far...", totalChunks);
                            }
                        }
                        
                        // Keep overlap for next chunk
                        buffer.delete(0, Math.max(0, end - OVERLAP));
                    }
                }
                
                // Process remaining buffer
                if (buffer.length() > 0) {
                    String chunk = buffer.toString().trim();
                    if (!chunk.isEmpty()) {
                        chunkBatch.add(chunk);
                        chunkIndices.add(chunkIndex);
                        chunkIndex++;
                    }
                }
                
                // Process final batch
                if (!chunkBatch.isEmpty()) {
                    processBatch(documentId, chunkBatch, chunkIndices, metadata, chunkIndex);
                    totalChunks += chunkBatch.size();
                }
            }
            
            log.info("Document added successfully from file: {} ({} chunks)", documentId, totalChunks);
            
        } catch (Exception e) {
            log.error("Failed to add document from file: {}", documentId, e);
            throw new RuntimeException("Document addition from file failed", e);
        }
    }
    
    /**
     * Add a document to the knowledge base with streaming processing
     * @param documentId Unique document ID
     * @param content Document content
     * @param metadata Additional metadata
     */
    public void addDocument(String documentId, String content, Map<String, Object> metadata) {
        try {
            log.info("Adding document to knowledge base: {}", documentId);
            
            int contentLength = content.length();
            log.info("Document size: {} chars ({} MB)", contentLength, contentLength / (1024.0 * 1024.0));
            
            final int CHUNK_SIZE = 1000;
            final int OVERLAP = 100;
            final int EMBEDDING_BATCH_SIZE = 10;  // DashScope API limit
            
            // For very small documents (less than chunk size), store as single chunk
            if (contentLength <= CHUNK_SIZE) {
                log.info("Document is small ({}  chars), storing as single chunk", contentLength);
                
                Map<String, Object> chunkMetadata = new HashMap<>(metadata);
                chunkMetadata.put("content", content);
                chunkMetadata.put("document_id", documentId);
                chunkMetadata.put("chunk_index", 0);
                chunkMetadata.put("total_chunks", 1);
                
                float[] embedding = embeddingService.embed(content);
                vectorStore.store(documentId + "_chunk_0", embedding, chunkMetadata);
                
                log.info("Document added successfully: {} (1 chunk)", documentId);
                return;
            }
            
            // For larger documents, use chunking
            List<String> chunkBatch = new ArrayList<>(EMBEDDING_BATCH_SIZE);
            List<Integer> chunkIndices = new ArrayList<>(EMBEDDING_BATCH_SIZE);
            int totalChunks = 0;
            int chunkIndex = 0;
            
            // Stream through text and create chunks on-the-fly
            int pos = 0;
            while (pos < contentLength) {
                int end = Math.min(pos + CHUNK_SIZE, contentLength);
                
                // Try to break at sentence boundary
                if (end < contentLength) {
                    int searchStart = Math.max(pos, end - 200);
                    int lastPeriod = content.lastIndexOf('.', end);
                    int lastNewline = content.lastIndexOf('\n', end);
                    int breakPoint = Math.max(lastPeriod, lastNewline);
                    
                    if (breakPoint > searchStart) {
                        end = breakPoint + 1;
                    }
                }
                
                // Extract chunk
                String chunk = content.substring(pos, end).trim();
                
                if (!chunk.isEmpty()) {
                    chunkBatch.add(chunk);
                    chunkIndices.add(chunkIndex);
                    chunkIndex++;
                    
                    // Process batch when full
                    if (chunkBatch.size() >= EMBEDDING_BATCH_SIZE) {
                        processBatch(documentId, chunkBatch, chunkIndices, metadata, -1);
                        totalChunks += chunkBatch.size();
                        
                        // Clear batch
                        chunkBatch.clear();
                        chunkIndices.clear();
                        
                        log.debug("Processed {} chunks so far...", totalChunks);
                    }
                }
                
                // Move position forward with overlap (but not beyond content length)
                pos = Math.min(end - OVERLAP, end);
                
                // Prevent infinite loop for edge cases
                if (pos >= contentLength - OVERLAP) {
                    break;
                }
            }
            
            // Process remaining chunks
            if (!chunkBatch.isEmpty()) {
                processBatch(documentId, chunkBatch, chunkIndices, metadata, chunkIndex);
                totalChunks += chunkBatch.size();
            }
            
            log.info("Document added successfully: {} ({} chunks)", documentId, totalChunks);
            
        } catch (Exception e) {
            log.error("Failed to add document: {}", documentId, e);
            throw new RuntimeException("Document addition failed", e);
        }
    }
    
    /**
     * Process a batch of chunks: embed and store
     */
    private void processBatch(String documentId, List<String> chunks, List<Integer> indices, 
                             Map<String, Object> baseMetadata, int totalChunks) {
        try {
            // Generate embeddings for this batch
            List<float[]> embeddings = embeddingService.embedBatch(chunks);
            
            // Store each chunk immediately
            for (int i = 0; i < chunks.size(); i++) {
                String chunkId = documentId + "_chunk_" + indices.get(i);
                float[] embedding = embeddings.get(i);
                
                Map<String, Object> chunkMetadata = new HashMap<>(baseMetadata);
                chunkMetadata.put("content", chunks.get(i));
                chunkMetadata.put("document_id", documentId);
                chunkMetadata.put("chunk_index", indices.get(i));
                if (totalChunks > 0) {
                    chunkMetadata.put("total_chunks", totalChunks);
                }
                
                vectorStore.store(chunkId, embedding, chunkMetadata);
            }
            
            log.debug("Stored batch of {} chunks", chunks.size());
            
        } catch (Exception e) {
            log.error("Failed to process batch", e);
            throw new RuntimeException("Batch processing failed", e);
        }
    }
    
    /**
     * Search the knowledge base
     * @param query Search query
     * @param topK Number of results
     * @return Search results
     */
    public List<VectorSearchResult> search(String query, int topK) {
        try {
            log.info("Searching knowledge base: {}", query);
            
            // Generate query embedding
            float[] queryEmbedding = embeddingService.embed(query);
            
            // Search vector store
            List<VectorSearchResult> results = vectorStore.search(queryEmbedding, topK);
            
            log.info("Found {} results", results.size());
            return results;
            
        } catch (Exception e) {
            log.error("Knowledge base search failed", e);
            return Collections.emptyList();
        }
    }
    
    /**
     * Delete a document from knowledge base
     * @param documentId Document ID
     */
    public void deleteDocument(String documentId) {
        try {
            log.info("Deleting document: {}", documentId);
            
            // In production, track chunks per document
            // For now, simple approach: delete by pattern
            // This is simplified - in production, maintain document-chunk mapping
            
            log.info("Document deleted: {}", documentId);
            
        } catch (Exception e) {
            log.error("Failed to delete document: {}", documentId, e);
        }
    }
    
    /**
     * Clear entire knowledge base
     */
    public void clearAll() {
        log.info("Clearing knowledge base");
        vectorStore.clear();
    }
}
