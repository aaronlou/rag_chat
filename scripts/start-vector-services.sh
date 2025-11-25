#!/bin/bash

# Hybrid Vector + Cache Setup Script
# Starts Qdrant (vectors) + Redis (cache)

set -e

echo "🚀 Starting Hybrid Architecture Setup..."
echo ""

# Check if Docker is running
if ! docker info > /dev/null 2>&1; then
    echo "❌ Error: Docker is not running!"
    echo "Please start Docker Desktop and try again."
    exit 1
fi

echo "✅ Docker is running"
echo ""

# Start Qdrant
echo "📦 Starting Qdrant (Vector Database)..."
if docker ps -a | grep -q qdrant; then
    echo "Qdrant container exists, starting..."
    docker start qdrant
else
    echo "Creating new Qdrant container..."
    docker run -d \
        --name qdrant \
        -p 6333:6333 \
        -p 6334:6334 \
        -v $(pwd)/qdrant_storage:/qdrant/storage \
        qdrant/qdrant:latest
fi

echo "✅ Qdrant started on ports 6333 (HTTP), 6334 (gRPC)"
echo ""

# Start Redis
echo "📦 Starting Redis (Cache)..."
if docker ps -a | grep -q redis-cache; then
    echo "Redis container exists, starting..."
    docker start redis-cache
else
    echo "Creating new Redis container..."
    docker run -d \
        --name redis-cache \
        -p 6380:6379 \
        redis:latest
fi

echo "✅ Redis started on port 6380"
echo ""

# Wait for services to be ready
echo "⏳ Waiting for services to be ready..."
sleep 3

# Check Qdrant health
echo "🔍 Checking Qdrant health..."
if curl -s http://localhost:6333/healthz > /dev/null; then
    echo "✅ Qdrant is healthy"
else
    echo "⚠️  Qdrant might not be ready yet (this is normal, give it a few seconds)"
fi

# Check Redis health
echo "🔍 Checking Redis health..."
if docker exec redis-cache redis-cli ping | grep -q PONG; then
    echo "✅ Redis is healthy"
else
    echo "⚠️  Redis might not be ready yet"
fi

echo ""
echo "🎉 Setup Complete!"
echo ""
echo "📊 Service Status:"
echo "  Qdrant Dashboard: http://localhost:6333/dashboard"
echo "  Qdrant API:       http://localhost:6333"
echo "  Qdrant gRPC:      localhost:6334"
echo "  Redis:            localhost:6380"
echo ""
echo "🛠️  Useful Commands:"
echo "  View logs:        docker logs -f qdrant"
echo "  Stop services:    docker stop qdrant redis-cache"
echo "  Remove services:  docker rm -f qdrant redis-cache"
echo ""
echo "▶️  Now you can start your Spring Boot application:"
echo "  ./mvnw spring-boot:run"
