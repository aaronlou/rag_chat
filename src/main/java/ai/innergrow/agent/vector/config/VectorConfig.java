package ai.innergrow.agent.vector.config;

import ai.innergrow.agent.vector.store.QdrantVectorStore;
import ai.innergrow.agent.vector.store.VectorStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Vector Store Configuration
 * Enables switching between different vector database implementations
 */
@Slf4j
@Configuration
public class VectorConfig {

    /**
     * Use Qdrant as primary vector store (default)
     */
    @Bean
    @Primary
    @ConditionalOnProperty(name = "vector.store.type", havingValue = "qdrant", matchIfMissing = true)
    public VectorStore vectorStore(QdrantVectorStore qdrantVectorStore) {
        log.info("Using Qdrant as vector store");
        return qdrantVectorStore;
    }

    /**
     * Uncomment to use Redis as vector store instead
     * Requires RedisVectorStore implementation and lettucemod dependency
     */
    /*
     * @Bean
     * 
     * @ConditionalOnProperty(name = "vector.store.type", havingValue = "redis")
     * public VectorStore redisVectorStore(RedisVectorStore redisVectorStore) {
     * log.info("Using Redis Stack as vector store");
     * return redisVectorStore;
     * }
     */
}
