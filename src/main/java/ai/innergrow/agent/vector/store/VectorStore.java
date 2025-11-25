package ai.innergrow.agent.vector.store;

import java.util.List;
import java.util.Map;

/**
 * Interface for vector storage and similarity search
 */
public interface VectorStore {
    
    /**
     * Store a vector with metadata
     * @param id Unique identifier
     * @param embedding Vector embedding
     * @param metadata Additional metadata (content, source, etc.)
     */
    void store(String id, float[] embedding, Map<String, Object> metadata);
    
    /**
     * Search for similar vectors
     * @param queryEmbedding Query vector
     * @param topK Number of results to return
     * @return List of search results with scores
     */
    List<VectorSearchResult> search(float[] queryEmbedding, int topK);
    
    /**
     * Search with metadata filtering
     * @param queryEmbedding Query vector
     * @param topK Number of results
     * @param filters Metadata filters
     * @return List of search results
     */
    List<VectorSearchResult> search(float[] queryEmbedding, int topK, Map<String, Object> filters);
    
    /**
     * Delete a vector by ID
     * @param id Vector ID
     */
    void delete(String id);
    
    /**
     * Delete all vectors
     */
    void clear();
    
    /**
     * Check if vector exists
     * @param id Vector ID
     * @return true if exists
     */
    boolean exists(String id);
}
