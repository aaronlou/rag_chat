# Multi-stage build for Spring Boot application
# Stage 1: Build with Maven
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

# Copy pom.xml and download dependencies (cached layer)
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source code and build
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Runtime with Java 21
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

# Install Python for tool execution
RUN apt-get update && \
    apt-get install -y python3 python3-pip python3-venv && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/*

# Create Python virtual environment and install dependencies
RUN python3 -m venv /app/venv && \
    /app/venv/bin/pip install --no-cache-dir \
    pypdf2 \
    pdfplumber \
    pillow \
    pytesseract \
    openpyxl \
    pandas \
    xlrd

# Copy built JAR from builder stage
COPY --from=builder /app/target/*.jar app.jar

# Copy Python scripts
COPY src/main/resources/tools/python /app/tools/python

# Create data directories
RUN mkdir -p /app/data/documents

# Environment variables (override in docker-compose or runtime)
ENV SPRING_PROFILES_ACTIVE=prod
ENV DASHSCOPE_API_KEY=""
ENV PYTHON_EXECUTABLE=/app/venv/bin/python

# Expose port
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
  CMD curl -f http://localhost:8080/actuator/health || exit 1

# Run application
ENTRYPOINT ["java", "-jar", "app.jar"]
