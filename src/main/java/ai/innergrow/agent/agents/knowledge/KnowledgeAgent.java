package ai.innergrow.agent.agents.knowledge;

import ai.innergrow.agent.core.agent.*;
import ai.innergrow.agent.service.KnowledgeService;
import ai.innergrow.agent.vector.store.VectorSearchResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Knowledge Agent - Searches the knowledge base using RAG (Retrieval-Augmented Generation)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeAgent implements Agent {
    
    private final KnowledgeService knowledgeService;
    
    private static final String AGENT_ID = "knowledge-agent";
    private static final int DEFAULT_TOP_K = 5;
    
    @Override
    public String getId() {
        return AGENT_ID;
    }
    
    @Override
    public AgentCapability getCapability() {
        return AgentCapability.builder()
                .name(AGENT_ID)
                .description("Searches the knowledge base for relevant information using semantic search")
                .skills(Arrays.asList("knowledge-retrieval", "semantic-search", "RAG"))
                .inputType(String.class)
                .outputType(List.class)
                .priority(75)
                .build();
    }
    
    @Override
    public AgentResult execute(AgentContext context) {
        try {
            String userQuery = context.getUserQuery();
            log.info("Knowledge agent searching for: {}", userQuery);
            
            // Search knowledge base
            List<VectorSearchResult> results = knowledgeService.search(userQuery, DEFAULT_TOP_K);
            
            log.info("Search returned {} results", results.size());
            if (!results.isEmpty()) {
                log.info("Top result - Score: {}, Content preview: {}", 
                         results.get(0).getScore(), 
                         results.get(0).getContent().substring(0, Math.min(100, results.get(0).getContent().length())));
            }
            
            if (results.isEmpty()) {
                log.warn("No knowledge base results found for query: {}", userQuery);
                context.setState("knowledge_results", "No relevant information found in knowledge base.");
                return AgentResult.success(AGENT_ID, "No results found");
            }
            
            // Format results for context
            String formattedResults = formatResults(results);
            log.info("Found {} knowledge base results", results.size());
            
            // Store in context for answer agent
            context.setState("knowledge_results", formattedResults);
            
            // Extract detailed sources with document and chunk info
            List<String> sources = results.stream()
                    .map(r -> {
                        String source = (String) r.getMetadata().getOrDefault("source", "Unknown");
                        Object chunkIndexObj = r.getMetadata().getOrDefault("chunk_index", -1);
                        int chunkIndex = chunkIndexObj instanceof Number ? ((Number) chunkIndexObj).intValue() : -1;
                        String documentId = (String) r.getMetadata().getOrDefault("document_id", "Unknown");
                        return String.format("%s (Document: %s, Chunk: %d, Score: %.2f)", 
                                           source, documentId, chunkIndex, r.getScore());
                    })
                    .toList();
            context.setState("sources", sources);
            
            return AgentResult.success(AGENT_ID, results);
            
        } catch (Exception e) {
            log.error("Knowledge agent failed", e);
            return AgentResult.failure(AGENT_ID, e.getMessage());
        }
    }
    
    @Override
    public boolean canHandle(AgentContext context) {
        return true;
    }
    
    /**
     * Format search results into readable text
     * Truncate long content to avoid overwhelming the LLM
     */
    private String formatResults(List<VectorSearchResult> results) {
        final int MAX_CONTENT_LENGTH = 500; // Max chars per result
        
        StringBuilder formatted = new StringBuilder();
        formatted.append("=== Knowledge Base Search Results ===\n\n");
        
        for (int i = 0; i < results.size(); i++) {
            VectorSearchResult result = results.get(i);
            String content = result.getContent();
            
            // Truncate if too long
            if (content.length() > MAX_CONTENT_LENGTH) {
                content = content.substring(0, MAX_CONTENT_LENGTH) + "...";
            }
            
            // Extract source metadata
            String source = (String) result.getMetadata().getOrDefault("source", "Unknown");
            Object chunkIndexObj = result.getMetadata().getOrDefault("chunk_index", -1);
            int chunkIndex = chunkIndexObj instanceof Number ? ((Number) chunkIndexObj).intValue() : -1;
            String documentId = (String) result.getMetadata().getOrDefault("document_id", "Unknown");
            
            formatted.append(String.format("Result %d [Score: %.2f]\n", i + 1, result.getScore()));
            formatted.append(String.format("Source: %s\n", source));
            formatted.append(String.format("Document: %s (Chunk %d)\n", documentId, chunkIndex));
            formatted.append(String.format("Content: %s\n\n", content));
        }
        
        return formatted.toString();
    }
}
