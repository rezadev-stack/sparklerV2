#!/bin/bash

# Sparkler - Docker Container Setup Script (Without Docker Compose)
# This script sets up all required containers for the Sparkler application

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_NAME="sparkler"
NETWORK_NAME="${PROJECT_NAME}-network"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

log_info() {
    echo -e "${GREEN}[INFO]${NC} $1"
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Function to check if a container exists
container_exists() {
    docker ps -a --format '{{.Names}}' | grep -q "^$1$"
}

# Function to check if a volume exists
volume_exists() {
    docker volume ls --format '{{.Name}}' | grep -q "^$1$"
}

# Function to check if a network exists
network_exists() {
    docker network ls --format '{{.Name}}' | grep -q "^$1$"
}

# Parse command line arguments
COMMAND=${1:-setup}

case $COMMAND in
    setup)
        log_info "Setting up Sparkler containers..."
        
        # Step 1: Create network
        if network_exists "$NETWORK_NAME"; then
            log_warn "Network $NETWORK_NAME already exists"
        else
            log_info "Creating Docker network: $NETWORK_NAME"
            docker network create "$NETWORK_NAME"
        fi
        
        # Step 2: Start PostgreSQL for Application
        if container_exists "${PROJECT_NAME}-postgres"; then
            log_warn "PostgreSQL container already exists"
        else
            log_info "Starting PostgreSQL for application..."
            docker run -d \
                --name "${PROJECT_NAME}-postgres" \
                --network "$NETWORK_NAME" \
                -e POSTGRES_DB=sparkler \
                -e POSTGRES_USER=sparkler \
                -e POSTGRES_PASSWORD=sparkler_password \
                -e POSTGRES_INITDB_ARGS="--encoding=UTF8 --lc-collate=C --lc-ctype=C" \
                -p 5432:5432 \
                -v "${PROJECT_NAME}_postgres_data:/var/lib/postgresql/data" \
                postgres:16-alpine
            
            log_info "Waiting for PostgreSQL to initialize..."
            sleep 5
        fi
        
        # Step 3: Start PostgreSQL for Keycloak
        if container_exists "${PROJECT_NAME}-keycloak-db"; then
            log_warn "Keycloak DB container already exists"
        else
            log_info "Starting PostgreSQL for Keycloak..."
            docker run -d \
                --name "${PROJECT_NAME}-keycloak-db" \
                --network "$NETWORK_NAME" \
                -e POSTGRES_DB=keycloak \
                -e POSTGRES_USER=keycloak \
                -e POSTGRES_PASSWORD=keycloak_password \
                -e POSTGRES_INITDB_ARGS="--encoding=UTF8 --lc-collate=C --lc-ctype=C" \
                -v "${PROJECT_NAME}_keycloak_db_data:/var/lib/postgresql/data" \
                postgres:16-alpine
            
            log_info "Waiting for Keycloak DB to initialize..."
            sleep 5
        fi
        
        # Step 4: Prepare Keycloak realm import
        log_info "Preparing Keycloak realm import..."
        mkdir -p /tmp/keycloak-realm
        cp "$SCRIPT_DIR/docker/sparkler-realm.json" /tmp/keycloak-realm/
        
        # Step 5: Start Keycloak
        if container_exists "${PROJECT_NAME}-keycloak"; then
            log_warn "Keycloak container already exists"
        else
            log_info "Starting Keycloak..."
            docker run -d \
                --name "${PROJECT_NAME}-keycloak" \
                --network "$NETWORK_NAME" \
                -e KEYCLOAK_ADMIN=admin \
                -e KEYCLOAK_ADMIN_PASSWORD=admin123 \
                -e KC_DB=postgres \
                -e KC_DB_URL=jdbc:postgresql://${PROJECT_NAME}-keycloak-db:5432/keycloak \
                -e KC_DB_USERNAME=keycloak \
                -e KC_DB_PASSWORD=keycloak_password \
                -e KC_HTTP_ENABLED=true \
                -e KC_HEALTH_ENABLED=true \
                -e KC_METRICS_ENABLED=true \
                -e KC_HOSTNAME_STRICT=false \
                -e KC_HTTP_PORT=8080 \
                -p 8181:8080 \
                -v /tmp/keycloak-realm/sparkler-realm.json:/opt/keycloak/data/import/sparkler-realm.json:ro \
                --health-cmd="curl -f http://localhost:8080/health/ready || exit 1" \
                --health-interval=30s \
                --health-timeout=10s \
                --health-retries=5 \
                --health-start-period=90s \
                quay.io/keycloak/keycloak:26.0.6 \
                start-dev --import-realm
            
            log_info "Waiting for Keycloak to start (this may take 60-90 seconds)..."
            
            # Wait for Keycloak to be healthy
            MAX_ATTEMPTS=30
            ATTEMPT=1
            while [ $ATTEMPT -le $MAX_ATTEMPTS ]; do
                if docker inspect --format='{{.State.Health.Status}}' "${PROJECT_NAME}-keycloak" 2>/dev/null | grep -q "healthy"; then
                    log_info "Keycloak is healthy and ready!"
                    break
                fi
                log_info "Waiting for Keycloak... (attempt $ATTEMPT/$MAX_ATTEMPTS)"
                sleep 3
                ATTEMPT=$((ATTEMPT + 1))
            done
            
            if [ $ATTEMPT -gt $MAX_ATTEMPTS ]; then
                log_warn "Keycloak health check timed out, but container may still be starting"
            fi
        fi
        
        log_info "============================================"
        log_info "Setup complete!"
        log_info "============================================"
        log_info "PostgreSQL (app):      localhost:5432"
        log_info "Keycloak Admin:        http://localhost:8181/admin"
        log_info "Keycloak credentials:  admin / admin123"
        log_info ""
        log_info "Next steps:"
        log_info "1. Build the application: mvn clean package -DskipTests"
        log_info "2. Run locally or in Docker (see README.md)"
        log_info "============================================"
        ;;
        
    stop)
        log_info "Stopping all Sparkler containers..."
        docker stop "${PROJECT_NAME}-app" 2>/dev/null || true
        docker stop "${PROJECT_NAME}-keycloak" 2>/dev/null || true
        docker stop "${PROJECT_NAME}-keycloak-db" 2>/dev/null || true
        docker stop "${PROJECT_NAME}-postgres" 2>/dev/null || true
        log_info "All containers stopped"
        ;;
        
    remove)
        log_info "Removing all Sparkler containers..."
        docker rm -f "${PROJECT_NAME}-app" 2>/dev/null || true
        docker rm -f "${PROJECT_NAME}-keycloak" 2>/dev/null || true
        docker rm -f "${PROJECT_NAME}-keycloak-db" 2>/dev/null || true
        docker rm -f "${PROJECT_NAME}-postgres" 2>/dev/null || true
        log_info "All containers removed"
        ;;
        
    clean)
        log_info "Cleaning up all Sparkler resources (containers, volumes, network)..."
        $0 remove
        
        if volume_exists "${PROJECT_NAME}_postgres_data"; then
            docker volume rm "${PROJECT_NAME}_postgres_data"
        fi
        
        if volume_exists "${PROJECT_NAME}_keycloak_db_data"; then
            docker volume rm "${PROJECT_NAME}_keycloak_db_data"
        fi
        
        if network_exists "$NETWORK_NAME"; then
            docker network rm "$NETWORK_NAME"
        fi
        
        log_info "Cleanup complete"
        ;;
        
    status)
        log_info "Sparkler container status:"
        echo ""
        docker ps -a --filter "name=${PROJECT_NAME}" --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
        echo ""
        log_info "Volumes:"
        docker volume ls --filter "name=${PROJECT_NAME}" --format "table {{.Name}}\t{{.Driver}}"
        echo ""
        log_info "Network:"
        docker network ls --filter "name=${PROJECT_NAME}" --format "table {{.Name}}\t{{.Driver}}"
        ;;
        
    logs)
        CONTAINER=${2:-keycloak}
        log_info "Showing logs for ${PROJECT_NAME}-${CONTAINER}..."
        docker logs -f "${PROJECT_NAME}-${CONTAINER}"
        ;;
        
    restart-keycloak)
        log_info "Restarting Keycloak with SMS extension..."
        
        # Build extension
        log_info "Building Keycloak SMS extension..."
        cd "$SCRIPT_DIR/keycloak-extension"
        mvn clean package -DskipTests
        
        # Copy extension
        mkdir -p /tmp/keycloak-providers
        cp target/keycloak-sms-extension-1.0.0-SNAPSHOT.jar /tmp/keycloak-providers/
        
        # Stop and remove existing Keycloak
        docker stop "${PROJECT_NAME}-keycloak" 2>/dev/null || true
        docker rm "${PROJECT_NAME}-keycloak" 2>/dev/null || true
        
        # Restart with extension
        log_info "Starting Keycloak with SMS extension..."
        docker run -d \
            --name "${PROJECT_NAME}-keycloak" \
            --network "$NETWORK_NAME" \
            -e KEYCLOAK_ADMIN=admin \
            -e KEYCLOAK_ADMIN_PASSWORD=admin123 \
            -e KC_DB=postgres \
            -e KC_DB_URL=jdbc:postgresql://${PROJECT_NAME}-keycloak-db:5432/keycloak \
            -e KC_DB_USERNAME=keycloak \
            -e KC_DB_PASSWORD=keycloak_password \
            -e KC_HTTP_ENABLED=true \
            -e KC_HEALTH_ENABLED=true \
            -e KC_METRICS_ENABLED=true \
            -e KC_HOSTNAME_STRICT=false \
            -e KC_HTTP_PORT=8080 \
            -p 8181:8080 \
            -v /tmp/keycloak-realm/sparkler-realm.json:/opt/keycloak/data/import/sparkler-realm.json:ro \
            -v /tmp/keycloak-providers/keycloak-sms-extension-1.0.0-SNAPSHOT.jar:/opt/keycloak/providers/keycloak-sms-extension.jar:ro \
            quay.io/keycloak/keycloak:26.0.6 \
            start-dev --import-realm
        
        log_info "Waiting for Keycloak to restart..."
        sleep 60
        log_info "Keycloak restarted with SMS extension"
        ;;
        
    *)
        echo "Usage: $0 {setup|stop|remove|clean|status|logs|restart-keycloak}"
        echo ""
        echo "Commands:"
        echo "  setup           - Create network and start all containers (PostgreSQL, Keycloak)"
        echo "  stop            - Stop all Sparkler containers"
        echo "  remove          - Remove all Sparkler containers (keeps volumes and network)"
        echo "  clean           - Remove all containers, volumes, and network"
        echo "  status          - Show status of all Sparkler containers"
        echo "  logs [service]  - Show logs for a service (default: keycloak)"
        echo "  restart-keycloak - Rebuild and restart Keycloak with SMS extension"
        echo ""
        exit 1
        ;;
esac
