package ai.innergrow.agent.vector.store;

import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import io.qdrant.client.grpc.Collections.Distance;
import io.qdrant.client.grpc.Collections.VectorParams;
import io.qdrant.client.grpc.Collections.Distance;
import io.qdrant.client.grpc.Collections.VectorParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static io.qdrant.client.ConditionFactory.*;
import static io.qdrant.client.PointIdFactory.id;
import static io.qdrant.client.ValueFactory.value;
import static io.qdrant.client.WithPayloadSelectorFactory.enable;

/**
 * Qdrant implementation of VectorStore
 * High-performance vector database for similarity search
 */
@Slf4j
@Component
public class QdrantVectorStore implements VectorStore {

    private final String host;
    private final int port;
    private final boolean useTls;

    private QdrantClient client;

    private static final String COLLECTION_NAME = "agent_vectors";
    private static final int VECTOR_SIZE = 1024; // DashScope text-embedding-v3 dimension

    public QdrantVectorStore(
            @Value("${qdrant.host:localhost}") String host,
            @Value("${qdrant.grpc-port:6334}") int port,
            @Value("${qdrant.use-tls:false}") boolean useTls) {
        this.host = host;
        this.port = port;
        this.useTls = useTls;
    }

    @PostConstruct
    public void init() {
        try {
            log.info("Initializing Qdrant client at {}:{}", host, port);

            // Create Qdrant client
            QdrantGrpcClient.Builder builder = QdrantGrpcClient.newBuilder(host, port, useTls);
            client = new QdrantClient(builder.build());

            // Create collection if not exists
            createCollectionIfNotExists();

            log.info("Qdrant client initialized successfully");
        } catch (Exception e) {
            log.error("Failed to initialize Qdrant client", e);
            throw new RuntimeException("Qdrant initialization failed", e);
        }
    }

    @PreDestroy
    public void destroy() {
        if (client != null) {
            try {
                client.close();
                log.info("Qdrant client closed");
            } catch (Exception e) {
                log.error("Error closing Qdrant client", e);
            }
        }
    }

    /**
     * Create collection if it doesn't exist
     */
    private void createCollectionIfNotExists() {
        try {
            // Check if collection exists
            boolean exists = client.listCollectionsAsync()
                    .get()
                    .stream()
                    .anyMatch(name -> name.equals(COLLECTION_NAME));

            if (!exists) {
                log.info("Creating Qdrant collection: {}", COLLECTION_NAME);

                VectorParams vectorParams = VectorParams.newBuilder()
                        .setSize(VECTOR_SIZE)
                        .setDistance(Distance.Cosine)
                        .build();

                client.createCollectionAsync(
                        COLLECTION_NAME,
                        vectorParams).get();

                log.info("Collection created successfully with {} dimensions", VECTOR_SIZE);
            } else {
                log.info("Collection already exists: {}", COLLECTION_NAME);
                // Collection exists and is ready to use
                log.info("Using existing collection with {} dimensions", VECTOR_SIZE);
            }
        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to create collection", e);
            throw new RuntimeException("Collection creation failed", e);
        }
    }
    
    /**
     * Recreate collection (drops existing and creates new)
     * WARNING: This deletes all existing vectors!
     */
    public void recreateCollection() {
        try {
            log.warn("Recreating collection: {} (all data will be lost!)", COLLECTION_NAME);
            
            // Delete if exists
            boolean exists = client.listCollectionsAsync()
                    .get()
                    .stream()
                    .anyMatch(name -> name.equals(COLLECTION_NAME));
            
            if (exists) {
                client.deleteCollectionAsync(COLLECTION_NAME).get();
                log.info("Old collection deleted");
            }
            
            // Create new collection
            VectorParams vectorParams = VectorParams.newBuilder()
                    .setSize(VECTOR_SIZE)
                    .setDistance(Distance.Cosine)
                    .build();

            client.createCollectionAsync(
                    COLLECTION_NAME,
                    vectorParams).get();

            log.info("Collection recreated successfully with {} dimensions", VECTOR_SIZE);
            
        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to recreate collection", e);
            throw new RuntimeException("Collection recreation failed", e);
        }
    }

    /**
     * Helper to create Qdrant Value from Object
     */
    private io.qdrant.client.grpc.JsonWithInt.Value createValue(Object object) {
        if (object instanceof String) {
            return value((String) object);
        } else if (object instanceof Integer) {
            return value((Integer) object);
        } else if (object instanceof Long) {
            return value((Long) object);
        } else if (object instanceof Double) {
            return value((Double) object);
        } else if (object instanceof Float) {
            return value((Float) object);
        } else if (object instanceof Boolean) {
            return value((Boolean) object);
        } else {
            return value(String.valueOf(object));
        }
    }

    @Override
    public void store(String id, float[] embedding, Map<String, Object> metadata) {
        try {
            log.debug("Storing vector with ID: {}", id);

            // Build payload with metadata
            Map<String, io.qdrant.client.grpc.JsonWithInt.Value> payload = new HashMap<>();
            if (metadata != null) {
                for (Map.Entry<String, Object> entry : metadata.entrySet()) {
                    payload.put(entry.getKey(), createValue(entry.getValue()));
                }
            }
            payload.put("doc_id", value(id));

            // Convert embedding
            List<Float> vector = new ArrayList<>(embedding.length);
            for (float v : embedding) {
                vector.add(v);
            }

            // Upsert point
            client.upsertAsync(
                    COLLECTION_NAME,
                    Collections.singletonList(
                            io.qdrant.client.grpc.Points.PointStruct.newBuilder()
                                    .setId(id(UUID.randomUUID()))
                                    .setVectors(io.qdrant.client.VectorsFactory.vectors(vector))
                                    .putAllPayload(payload)
                                    .build()))
                    .get();

            log.debug("Vector stored successfully: {}", id);

        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to store vector: {}", id, e);
            throw new RuntimeException("Vector storage failed", e);
        }
    }

    @Override
    public List<VectorSearchResult> search(float[] queryEmbedding, int topK) {
        return search(queryEmbedding, topK, null);
    }

    @Override
    public List<VectorSearchResult> search(float[] queryEmbedding, int topK, Map<String, Object> filter) {
        try {
            log.debug("Searching for {} similar vectors", topK);

            // Convert embedding to list
            List<Float> queryVector = new ArrayList<>(queryEmbedding.length);
            for (float v : queryEmbedding) {
                queryVector.add(v);
            }

            // Build and execute search
            io.qdrant.client.grpc.Points.SearchPoints.Builder searchBuilder = io.qdrant.client.grpc.Points.SearchPoints
                    .newBuilder()
                    .setCollectionName(COLLECTION_NAME)
                    .addAllVector(queryVector)
                    .setLimit(topK)
                    .setWithPayload(enable(true));

            if (filter != null && !filter.isEmpty()) {
                searchBuilder.setFilter(buildFilter(filter));
            }

            List<io.qdrant.client.grpc.Points.ScoredPoint> results = client.searchAsync(searchBuilder.build()).get();

            // Convert results
            List<VectorSearchResult> searchResults = results.stream()
                    .map(this::convertToSearchResult)
                    .collect(Collectors.toList());

            log.debug("Found {} results", searchResults.size());

            return searchResults;

        } catch (InterruptedException | ExecutionException e) {
            log.error("Vector search failed", e);
            throw new RuntimeException("Vector search failed", e);
        }
    }

    @Override
    public void delete(String id) {
        try {
            log.debug("Deleting vector: {}", id);

            // Delete by payload filter (doc_id)
            io.qdrant.client.grpc.Points.Filter filter = io.qdrant.client.grpc.Points.Filter.newBuilder()
                    .addMust(matchKeyword("doc_id", id))
                    .build();

            client.deleteAsync(COLLECTION_NAME, filter).get();

            log.debug("Vector deleted successfully: {}", id);

        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to delete vector: {}", id, e);
            throw new RuntimeException("Vector deletion failed", e);
        }
    }

    @Override
    public boolean exists(String id) {
        try {
            // Search by doc_id
            io.qdrant.client.grpc.Points.Filter filter = io.qdrant.client.grpc.Points.Filter.newBuilder()
                    .addMust(matchKeyword("doc_id", id))
                    .build();

            io.qdrant.client.grpc.Points.ScrollPoints scrollRequest = io.qdrant.client.grpc.Points.ScrollPoints
                    .newBuilder()
                    .setCollectionName(COLLECTION_NAME)
                    .setFilter(filter)
                    .setLimit(1)
                    .build();

            List<io.qdrant.client.grpc.Points.RetrievedPoint> results = client.scrollAsync(scrollRequest).get()
                    .getResultList();

            return !results.isEmpty();

        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to check vector existence: {}", id, e);
            return false;
        }
    }

    @Override
    public void clear() {
        try {
            log.info("Clearing all vectors from collection: {}", COLLECTION_NAME);

            // Delete the collection and recreate it
            client.deleteCollectionAsync(COLLECTION_NAME).get();
            createCollectionIfNotExists();

            log.info("Collection cleared successfully");
        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to clear collection", e);
            throw new RuntimeException("Collection clear failed", e);
        }
    }

    /**
     * Build Qdrant filter from metadata filter
     */
    private io.qdrant.client.grpc.Points.Filter buildFilter(Map<String, Object> filterMap) {
        io.qdrant.client.grpc.Points.Filter.Builder filterBuilder = io.qdrant.client.grpc.Points.Filter.newBuilder();

        for (Map.Entry<String, Object> entry : filterMap.entrySet()) {
            if (entry.getValue() instanceof String) {
                filterBuilder.addMust(matchKeyword(entry.getKey(), (String) entry.getValue()));
            } else if (entry.getValue() instanceof Long) {
                filterBuilder.addMust(match(entry.getKey(), (Long) entry.getValue()));
            } else if (entry.getValue() instanceof Integer) {
                filterBuilder.addMust(match(entry.getKey(), (Integer) entry.getValue()));
            } else if (entry.getValue() instanceof Boolean) {
                filterBuilder.addMust(match(entry.getKey(), (Boolean) entry.getValue()));
            } else {
                // Default to keyword match for other types
                filterBuilder.addMust(matchKeyword(entry.getKey(), String.valueOf(entry.getValue())));
            }
        }

        return filterBuilder.build();
    }

    /**
     * Convert Qdrant ScoredPoint to VectorSearchResult
     */
    private VectorSearchResult convertToSearchResult(io.qdrant.client.grpc.Points.ScoredPoint point) {
        Map<String, Object> metadata = new HashMap<>();

        // Extract payload
        Map<String, io.qdrant.client.grpc.JsonWithInt.Value> payload = point.getPayloadMap();
        for (Map.Entry<String, io.qdrant.client.grpc.JsonWithInt.Value> entry : payload.entrySet()) {
            metadata.put(entry.getKey(), extractValue(entry.getValue()));
        }

        String docId = (String) metadata.getOrDefault("doc_id", "");
        String content = (String) metadata.getOrDefault("content", "");

        return VectorSearchResult.builder()
                .id(docId)
                .score(point.getScore())
                .content(content)
                .metadata(metadata)
                .build();
    }

    /**
     * Helper: Extract Java object from Qdrant value
     */
    private Object extractValue(io.qdrant.client.grpc.JsonWithInt.Value value) {
        if (value.hasStringValue()) {
            return value.getStringValue();
        } else if (value.hasIntegerValue()) {
            return value.getIntegerValue();
        } else if (value.hasDoubleValue()) {
            return value.getDoubleValue();
        } else if (value.hasBoolValue()) {
            return value.getBoolValue();
        } else {
            return null;
        }
    }
}
