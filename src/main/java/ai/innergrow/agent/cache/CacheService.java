package ai.innergrow.agent.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Cache Service using Redis
 * Provides caching for conversation history, temporary results, and session data
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CacheService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    
    private static final String CONVERSATION_PREFIX = "conversation:";
    private static final String TEMP_RESULT_PREFIX = "temp:";
    private static final String SESSION_PREFIX = "session:";
    
    private static final Duration DEFAULT_TTL = Duration.ofHours(24);
    private static final Duration SESSION_TTL = Duration.ofHours(2);
    private static final Duration TEMP_TTL = Duration.ofMinutes(30);
    
    /**
     * Store conversation history
     */
    public void saveConversation(String userId, String conversationId, Object data) {
        String key = CONVERSATION_PREFIX + userId + ":" + conversationId;
        redisTemplate.opsForValue().set(key, data, DEFAULT_TTL);
        log.debug("Saved conversation: {}", key);
    }
    
    /**
     * Get conversation history
     */
    public Optional<Object> getConversation(String userId, String conversationId) {
        String key = CONVERSATION_PREFIX + userId + ":" + conversationId;
        Object data = redisTemplate.opsForValue().get(key);
        log.debug("Retrieved conversation: {}, found: {}", key, data != null);
        return Optional.ofNullable(data);
    }
    
    /**
     * Store temporary result (e.g., intermediate agent results)
     */
    public void saveTempResult(String taskId, Object result) {
        String key = TEMP_RESULT_PREFIX + taskId;
        redisTemplate.opsForValue().set(key, result, TEMP_TTL);
        log.debug("Saved temp result: {}", key);
    }
    
    /**
     * Get temporary result
     */
    public Optional<Object> getTempResult(String taskId) {
        String key = TEMP_RESULT_PREFIX + taskId;
        Object data = redisTemplate.opsForValue().get(key);
        return Optional.ofNullable(data);
    }
    
    /**
     * Store session data
     */
    public void saveSession(String sessionId, Object sessionData) {
        String key = SESSION_PREFIX + sessionId;
        redisTemplate.opsForValue().set(key, sessionData, SESSION_TTL);
        log.debug("Saved session: {}", key);
    }
    
    /**
     * Get session data
     */
    public Optional<Object> getSession(String sessionId) {
        String key = SESSION_PREFIX + sessionId;
        Object data = redisTemplate.opsForValue().get(key);
        return Optional.ofNullable(data);
    }
    
    /**
     * Delete cache entry
     */
    public void delete(String key) {
        redisTemplate.delete(key);
        log.debug("Deleted cache: {}", key);
    }
    
    /**
     * Check if key exists
     */
    public boolean exists(String key) {
        Boolean exists = redisTemplate.hasKey(key);
        return exists != null && exists;
    }
    
    /**
     * Set expiration time
     */
    public void expire(String key, Duration duration) {
        redisTemplate.expire(key, duration);
        log.debug("Set expiration for {}: {}", key, duration);
    }
}
