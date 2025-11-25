package ai.innergrow.agent.vector.store;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * Result from vector similarity search
 */
@Data
@Builder
public class VectorSearchResult {
    
    /**
     * Document/vector ID
     */
    private String id;
    
    /**
     * Similarity score (0-1, higher is more similar)
     */
    private double score;
    
    /**
     * Original content/text
     */
    private String content;
    
    /**
     * Metadata associated with this vector
     */
    private Map<String, Object> metadata;
    
    /**
     * The embedding vector (optional, usually not returned)
     */
    private float[] embedding;
}
