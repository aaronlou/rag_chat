# Docker Deployment Guide

## Prerequisites

- Docker Desktop or Docker Engine installed
- Docker Compose (included in Docker Desktop)
- DashScope API Key

## Quick Start

### 1. Configure Environment Variables

```bash
# Copy the example environment file
cp .env.example .env

# Edit .env and add your DashScope API key
# DASHSCOPE_API_KEY=sk-xxxxxx
```

### 2. Build and Start All Services

```bash
# Build and start (first time or after code changes)
docker-compose up --build -d

# Or just start (if already built)
docker-compose up -d
```

### 3. Check Status

```bash
# View running containers
docker-compose ps

# View logs
docker-compose logs -f

# View specific service logs
docker-compose logs -f agent-app
```

### 4. Access the Application

- **Application**: http://localhost:8080
- **Qdrant Dashboard**: http://localhost:6333/dashboard
- **RedisInsight**: http://localhost:8001

## Management Commands

### Stop Services

```bash
docker-compose stop
```

### Restart Services

```bash
docker-compose restart
```

### Stop and Remove Containers

```bash
docker-compose down
```

### Stop and Remove Everything (including volumes)

```bash
# WARNING: This deletes all data!
docker-compose down -v
```

### View Logs

```bash
# All services
docker-compose logs -f

# Specific service
docker-compose logs -f agent-app
docker-compose logs -f qdrant
docker-compose logs -f redis
```

### Rebuild After Code Changes

```bash
docker-compose up --build -d
```

## Data Persistence

All data is stored in Docker volumes:
- `qdrant-storage`: Vector database data
- `redis-data`: Redis cache data
- `app-documents`: Uploaded documents

To backup data:
```bash
docker run --rm -v agent_qdrant-storage:/data -v $(pwd):/backup alpine tar czf /backup/qdrant-backup.tar.gz /data
```

## Troubleshooting

### Check if services are healthy

```bash
docker-compose ps
```

### Check application logs

```bash
docker-compose logs -f agent-app
```

### Restart a specific service

```bash
docker-compose restart agent-app
```

### Access container shell

```bash
docker exec -it agent-app bash
```

## Deployment to Another Machine

### 1. Export the project

```bash
# Create a deployment package
tar czf agent-deploy.tar.gz \
  Dockerfile \
  docker-compose.yml \
  .env.example \
  pom.xml \
  src/
```

### 2. On the target machine

```bash
# Extract
tar xzf agent-deploy.tar.gz

# Configure
cp .env.example .env
# Edit .env with your API key

# Start
docker-compose up -d
```

## Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| DASHSCOPE_API_KEY | (required) | DashScope API key |
| SPRING_DATA_REDIS_HOST | redis | Redis hostname |
| QDRANT_HOST | qdrant | Qdrant hostname |
| PYTHON_EXECUTABLE | /app/venv/bin/python | Python path |

## Performance Tuning

### Adjust JVM memory

Edit `docker-compose.yml`:
```yaml
environment:
  - JAVA_OPTS=-Xmx2048m -Xms1024m
```

### Scale services

```bash
# Not applicable for single-node deployment
# Use Kubernetes for multi-node scaling
```
