package ai.innergrow.agent.vector.embedding;

import com.alibaba.cloud.ai.dashscope.embedding.DashScopeEmbeddingModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Service for generating text embeddings using DashScope
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmbeddingService {

    private final DashScopeEmbeddingModel embeddingModel;
    
    // DashScope API batch size limit (max 10 per request)
    private static final int MAX_BATCH_SIZE = 10;

    /**
     * Generate embedding for a single text
     * 
     * @param text Input text
     * @return Embedding vector
     */
    public float[] embed(String text) {
        try {
            log.debug("Generating embedding for text: {}", text.substring(0, Math.min(50, text.length())));

            EmbeddingResponse response = embeddingModel.embedForResponse(List.of(text));

            if (response.getResults().isEmpty()) {
                throw new RuntimeException("No embedding generated");
            }

            // Output is already float[] in newer versions
            float[] result = response.getResults().get(0).getOutput();

            log.debug("Generated embedding with dimension: {}", result.length);
            return result;

        } catch (Exception e) {
            log.error("Failed to generate embedding", e);
            throw new RuntimeException("Embedding generation failed", e);
        }
    }

    /**
     * Generate embeddings for multiple texts (batch) with automatic batching
     * 
     * @param texts List of input texts
     * @return List of embedding vectors
     */
    public List<float[]> embedBatch(List<String> texts) {
        try {
            if (texts.isEmpty()) {
                return new ArrayList<>();
            }
            
            int totalTexts = texts.size();
            log.info("Generating embeddings for {} texts in batches of {}", totalTexts, MAX_BATCH_SIZE);

            List<float[]> allEmbeddings = new ArrayList<>(totalTexts);
            
            // Process in batches to avoid memory issues and API limits
            for (int i = 0; i < totalTexts; i += MAX_BATCH_SIZE) {
                int end = Math.min(i + MAX_BATCH_SIZE, totalTexts);
                List<String> batch = texts.subList(i, end);
                
                log.debug("Processing batch {}/{}: {} texts", 
                         (i / MAX_BATCH_SIZE) + 1, 
                         (totalTexts + MAX_BATCH_SIZE - 1) / MAX_BATCH_SIZE,
                         batch.size());
                
                EmbeddingResponse response = embeddingModel.embedForResponse(batch);
                
                List<float[]> batchEmbeddings = response.getResults().stream()
                        .map(result -> result.getOutput())
                        .toList();
                
                allEmbeddings.addAll(batchEmbeddings);
                
                // Small delay between batches to avoid rate limiting
                if (end < totalTexts) {
                    try {
                        Thread.sleep(100); // 100ms delay
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            
            log.info("Generated {} embeddings successfully", allEmbeddings.size());
            return allEmbeddings;

        } catch (Exception e) {
            log.error("Failed to generate batch embeddings", e);
            throw new RuntimeException("Batch embedding generation failed", e);
        }
    }
}
