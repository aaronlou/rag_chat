#!/bin/bash
# Docker deployment script for the Agent Q&A System

set -e

echo "🚀 Agent Q&A System - Docker Deployment"
echo "========================================"
echo ""

# Check if .env exists
if [ ! -f .env ]; then
    echo "⚠️  .env file not found!"
    echo "📝 Creating .env from template..."
    cp .env.example .env
    echo ""
    echo "⚠️  IMPORTANT: Please edit .env and add your DASHSCOPE_API_KEY"
    echo "   Then run this script again."
    exit 1
fi

# Check if DASHSCOPE_API_KEY is set
source .env
if [ -z "$DASHSCOPE_API_KEY" ] || [ "$DASHSCOPE_API_KEY" = "your-api-key-here" ]; then
    echo "❌ Error: DASHSCOPE_API_KEY not configured in .env"
    echo "   Please edit .env and set your API key"
    exit 1
fi

echo "✅ Configuration validated"
echo ""

# Check if Docker is running
if ! docker info > /dev/null 2>&1; then
    echo "❌ Error: Docker is not running"
    echo "   Please start Docker Desktop and try again"
    exit 1
fi

echo "✅ Docker is running"
echo ""

# Build and start services
echo "🔨 Building and starting services..."
docker-compose up --build -d

echo ""
echo "⏳ Waiting for services to be ready..."
sleep 10

# Check service health
echo ""
echo "🔍 Checking service status..."
docker-compose ps

echo ""
echo "✅ Deployment complete!"
echo ""
echo "📊 Access your services:"
echo "  - Application:      http://localhost:8080"
echo "  - Qdrant Dashboard: http://localhost:6333/dashboard"
echo "  - RedisInsight:     http://localhost:8001"
echo ""
echo "📝 Useful commands:"
echo "  - View logs:        docker-compose logs -f"
echo "  - Stop services:    docker-compose stop"
echo "  - Restart services: docker-compose restart"
echo "  - Remove all:       docker-compose down"
echo ""
