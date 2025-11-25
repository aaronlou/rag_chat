package ai.innergrow.agent.config;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.embedding.DashScopeEmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for DashScope Embedding Model
 */
@Configuration
public class EmbeddingConfig {

    @Value("${spring.ai.dashscope.api-key}")
    private String apiKey;

    // Auto-configuration will provide DashScopeEmbeddingModel
}
