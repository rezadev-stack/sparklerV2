# Sparkler - Todo Management REST API

A simple Todo Management REST API secured by Keycloak, with IPPanel SMS OTP support for registration and forgot-password.

## Technology Stack

- **Spring Boot 3.4.x** (Note: Spring Boot 4.x doesn't exist yet; using latest 3.x)
- **Spring Security 6.x** (Compatible with Spring Boot 3.x)
- **Spring Data JPA**
- **PostgreSQL**
- **Maven**
- **Docker Compose**
- **Keycloak 26.0.6**
- **Spring OAuth2 Resource Server**
- **Bean Validation**
- **RestClient**
- **Lombok**

## Architecture Overview

### Keycloak as Identity Provider

Keycloak manages:
- Users and credentials
- Realm roles (USER, ADMIN)
- JWT access tokens and refresh tokens
- Sessions and logout
- Password policy
- Brute-force protection and temporary account lockout

### Spring Boot as OAuth2 Resource Server

The application:
- Validates Keycloak JWT access tokens via issuer/JWK configuration
- Uses `sub` claim as user identity
- Maps realm roles to Spring Security roles (ROLE_USER, ROLE_ADMIN)
- Enforces ownership at the repository level

### SMS OTP Flow

IPPanel SMS provider supports:
1. Registration verification
2. Forgot-password reset

OTP features:
- Iranian phone number validation (`^09\d{9}$`)
- Secure numeric OTP (hashed storage)
- Configurable length, expiration, max attempts, resend limits
- One-time use only
- New OTP invalidates previous active OTP
- Forgot-password does not reveal if phone exists

## Project Structure

```
sparkler/
├── src/main/java/com/blank/sparkler/
│   ├── SparklerApplication.java
│   ├── config/
│   │   ├── SecurityConfig.java      # OAuth2 Resource Server config
│   │   └── AppConfig.java           # Beans (PasswordEncoder, RestClient)
│   ├── controller/
│   │   ├── TodoController.java      # Todo CRUD endpoints
│   │   └── OtpController.java       # OTP send/verify endpoints
│   ├── entity/
│   │   ├── Todo.java                # Todo entity with JPA auditing
│   │   └── OtpVerification.java     # OTP verification entity
│   ├── repository/
│   │   ├── TodoRepository.java
│   │   └── OtpVerificationRepository.java
│   ├── service/
│   │   ├── TodoService.java         # Business logic with ownership enforcement
│   │   ├── OtpService.java          # OTP generation, verification, SMS sending
│   │   ├── SmsProvider.java         # Provider-neutral interface
│   │   └── IpPanelSmsProvider.java  # IPPanel implementation
│   └── properties/
│       └── SmsProperties.java       # Validated configuration properties
├── keycloak-extension/              # Keycloak SMS extension
│   └── src/main/java/com/blank/sparkler/keycloak/
│       └── provider/
│           ├── IpPanelSmsProvider.java
│           └── IpPanelSmsProviderFactory.java
├── docker/
│   └── sparkler-realm.json          # Keycloak realm import
├── docker-compose.yml
├── Dockerfile
└── pom.xml
```

## Quick Start (Without Docker Compose)

### Prerequisites

- Java 21+
- Maven 3.8+
- Docker (no Docker Compose needed)
- IPPanel account (for SMS functionality)

### Option A: Using the Setup Script (Recommended)

A helper script is provided to simplify container management:

```bash
cd /workspace

# Make the script executable (if not already done)
chmod +x scripts/setup-containers.sh

# Setup all containers (PostgreSQL x2, Keycloak)
./scripts/setup-containers.sh setup

# Check status
./scripts/setup-containers.sh status

# View logs
./scripts/setup-containers.sh logs keycloak

# Stop containers
./scripts/setup-containers.sh stop

# Remove containers (keeps volumes)
./scripts/setup-containers.sh remove

# Clean everything (containers, volumes, network)
./scripts/setup-containers.sh clean

# Restart Keycloak with SMS extension
./scripts/setup-containers.sh restart-keycloak
```

The script handles:
- Creating the Docker network
- Starting PostgreSQL for the application
- Starting PostgreSQL for Keycloak
- Importing the realm configuration
- Waiting for services to be healthy
- Managing the lifecycle of all containers

### Option B: Manual Container Setup

If you prefer to run commands manually, follow these steps:

### Step 1: Create Docker Network

First, create a dedicated network for all containers to communicate:

```bash
docker network create sparkler-network
```

### Step 2: Start PostgreSQL for Application

```bash
docker run -d \
  --name sparkler-postgres \
  --network sparkler-network \
  -e POSTGRES_DB=sparkler \
  -e POSTGRES_USER=sparkler \
  -e POSTGRES_PASSWORD=sparkler_password \
  -e POSTGRES_INITDB_ARGS="--encoding=UTF8 --lc-collate=C --lc-ctype=C" \
  -p 5432:5432 \
  -v sparkler_postgres_data:/var/lib/postgresql/data \
  postgres:16-alpine
```

Wait a few seconds for PostgreSQL to initialize.

### Step 3: Start PostgreSQL for Keycloak

```bash
docker run -d \
  --name sparkler-keycloak-db \
  --network sparkler-network \
  -e POSTGRES_DB=keycloak \
  -e POSTGRES_USER=keycloak \
  -e POSTGRES_PASSWORD=keycloak_password \
  -e POSTGRES_INITDB_ARGS="--encoding=UTF8 --lc-collate=C --lc-ctype=C" \
  -v keycloak_postgres_data:/var/lib/postgresql/data \
  postgres:16-alpine
```

### Step 4: Prepare Keycloak Realm Import

Create a directory for Keycloak data on your host:

```bash
mkdir -p /tmp/keycloak-realm
cp /workspace/docker/sparkler-realm.json /tmp/keycloak-realm/
```

### Step 5: Start Keycloak

```bash
docker run -d \
  --name sparkler-keycloak \
  --network sparkler-network \
  -e KEYCLOAK_ADMIN=admin \
  -e KEYCLOAK_ADMIN_PASSWORD=admin123 \
  -e KC_DB=postgres \
  -e KC_DB_URL=jdbc:postgresql://sparkler-keycloak-db:5432/keycloak \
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
```

**Important:** Wait about 60-90 seconds for Keycloak to fully start and import the realm.

You can monitor Keycloak startup:
```bash
docker logs -f sparkler-keycloak
```

Look for: `Running the server` message indicating successful startup.

### Step 6: Verify Keycloak Realm Import

1. Open http://localhost:8181/admin in your browser
2. Login with `admin` / `admin123`
3. Select "sparkler" realm from the dropdown
4. Verify:
   - Roles: USER, ADMIN exist under Realm Roles
   - Clients: sparkler-app, sparkler-admin-cli exist
   - Users: admin, testuser exist

### Step 7: Build the Application JAR

```bash
cd /workspace
mvn clean package -DskipTests
```

### Step 8: Run the Application

#### Option A: Run Locally (Recommended for Development)

```bash
export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/sparkler"
export SPRING_DATASOURCE_USERNAME="sparkler"
export SPRING_DATASOURCE_PASSWORD="sparkler_password"
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI="http://localhost:8181/realms/sparkler"
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI="http://localhost:8181/realms/sparkler/protocol/openid-connect/certs"
export IPPANEL_API_KEY="your-api-key"
export IPPANEL_SENDER_NUMBER="30005"
export IPPANEL_PATTERN_CODE="verification_code"

java -jar target/sparkler-1.0.0-SNAPSHOT.jar
```

#### Option B: Run in Docker Container

Build the application image:

```bash
cd /workspace
docker build -t sparkler-app .
```

Run the container:

```bash
docker run -d \
  --name sparkler-app \
  --network sparkler-network \
  -e SPRING_DATASOURCE_URL="jdbc:postgresql://sparkler-postgres:5432/sparkler" \
  -e SPRING_DATASOURCE_USERNAME="sparkler" \
  -e SPRING_DATASOURCE_PASSWORD="sparkler_password" \
  -e SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI="http://sparkler-keycloak:8080/realms/sparkler" \
  -e SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI="http://sparkler-keycloak:8080/realms/sparkler/protocol/openid-connect/certs" \
  -e IPPANEL_API_KEY="your-api-key" \
  -e IPPANEL_SENDER_NUMBER="30005" \
  -e IPPANEL_PATTERN_CODE="verification_code" \
  -p 8080:8080 \
  sparkler-app
```

Note: When running in Docker, use internal container names (`sparkler-postgres`, `sparkler-keycloak`) for service URLs.

## Manual Verification Guide

This section provides step-by-step instructions for manually verifying all aspects of the Sparkler application.

### 1. Starting PostgreSQL and Keycloak

Use the setup script or manual Docker commands:

```bash
# Using the setup script (recommended)
./scripts/setup-containers.sh setup

# Or manually:
docker network create sparkler-network
docker run -d --name sparkler-postgres --network sparkler-network -e POSTGRES_DB=sparkler -e POSTGRES_USER=sparkler -e POSTGRES_PASSWORD=sparkler_password -p 5432:5432 postgres:16-alpine
docker run -d --name sparkler-keycloak-db --network sparkler-network -e POSTGRES_DB=keycloak -e POSTGRES_USER=keycloak -e POSTGRES_PASSWORD=keycloak_password postgres:16-alpine
mkdir -p /tmp/keycloak-realm && cp docker/sparkler-realm.json /tmp/keycloak-realm/
docker run -d --name sparkler-keycloak --network sparkler-network -e KEYCLOAK_ADMIN=admin -e KEYCLOAK_ADMIN_PASSWORD=admin123 -e KC_DB=postgres -e KC_DB_URL=jdbc:postgresql://sparkler-keycloak-db:5432/keycloak -e KC_DB_USERNAME=keycloak -e KC_DB_PASSWORD=keycloak_password -e KC_HTTP_ENABLED=true -p 8181:8080 -v /tmp/keycloak-realm/sparkler-realm.json:/opt/keycloak/data/import/sparkler-realm.json:ro quay.io/keycloak/keycloak:26.0.6 start-dev --import-realm
```

Wait 60-90 seconds for Keycloak to fully start.

### 2. Importing/Configuring the Realm

1. Open http://localhost:8181/admin in your browser
2. Login with `admin` / `admin123`
3. Select "sparkler" realm from the dropdown
4. Verify the following exist:
   - **Realm Roles**: USER, ADMIN (under Realm Settings → Roles)
   - **Clients**: sparkler-app, sparkler-admin-cli (under Clients)
   - **Users**: admin, testuser (under Users)
   - **Brute-force protection**: Enabled (under Realm Settings → Security → Brute force detection)
     - Max failures: 5
     - Wait increment: 60 seconds
     - Quick login check: 1 second

### 3. Installing the Keycloak SMS Extension

```bash
# Build the extension
cd keycloak-extension
mvn clean package

# Copy to host volume
mkdir -p /tmp/keycloak-providers
cp target/keycloak-sms-extension-1.0.0-SNAPSHOT.jar /tmp/keycloak-providers/

# Restart Keycloak with extension
docker stop sparkler-keycloak && docker rm sparkler-keycloak
docker run -d --name sparkler-keycloak --network sparkler-network \
  -e KEYCLOAK_ADMIN=admin -e KEYCLOAK_ADMIN_PASSWORD=admin123 \
  -e KC_DB=postgres -e KC_DB_URL=jdbc:postgresql://sparkler-keycloak-db:5432/keycloak \
  -e KC_DB_USERNAME=keycloak -e KC_DB_PASSWORD=keycloak_password \
  -e KC_HTTP_ENABLED=true -p 8181:8080 \
  -v /tmp/keycloak-realm/sparkler-realm.json:/opt/keycloak/data/import/sparkler-realm.json:ro \
  -v /tmp/keycloak-providers/keycloak-sms-extension-1.0.0-SNAPSHOT.jar:/opt/keycloak/providers/keycloak-sms-extension.jar:ro \
  quay.io/keycloak/keycloak:26.0.6 start-dev --import-realm
```

Wait 60 seconds for restart.

**Configure in Keycloak Admin Console:**
1. Go to Realm Settings → Authentication → Flows
2. Click "Copy" on the "registration" flow, name it "SMS Registration"
3. Click "Add execution" → Select "SMS OTP" → Add to the flow
4. Configure the SMS provider with IPPanel credentials

### 4. Configuring IPPanel

Set environment variables before running the application:

```bash
export IPPANEL_API_KEY="your-api-key"
export IPPANEL_SENDER_NUMBER="30005"
export IPPANEL_PATTERN_CODE="verification_code"
```

Or pass them as Docker environment variables when running the app container.

### 5. Obtaining a Keycloak Token

**For testing (Direct Grant):**

```bash
# Get token for regular user (testuser)
TOKEN_USER=$(curl -s -X POST http://localhost:8181/realms/sparkler/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=sparkler-admin-cli" \
  -d "username=testuser" \
  -d "password=user123" | jq -r '.access_token')

echo "User token: $TOKEN_USER"

# Get token for admin
TOKEN_ADMIN=$(curl -s -X POST http://localhost:8181/realms/sparkler/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=sparkler-admin-cli" \
  -d "username=admin" \
  -d "password=admin123" | jq -r '.access_token')

echo "Admin token: $TOKEN_ADMIN"
```

**For production (Authorization Code Flow with PKCE):**

See the full PKCE flow documentation in the original README section "Obtaining a Keycloak Token".

### 6. Calling Todo Endpoints with Postman

**Setup in Postman:**
1. Create a new collection "Sparkler API"
2. Add an Authorization tab with Type: Bearer Token
3. Use the tokens obtained above

**Create a Todo:**
```http
POST http://localhost:8080/api/todos
Authorization: Bearer {{user_token}}
Content-Type: application/json

{
  "title": "Buy groceries",
  "description": "Milk, eggs, bread",
  "dueAt": "2025-01-20T10:00:00Z"
}
```

**Get All Todos:**
```http
GET http://localhost:8080/api/todos
Authorization: Bearer {{user_token}}
```

**Get Single Todo:**
```http
GET http://localhost:8080/api/todos/{{todo_id}}
Authorization: Bearer {{user_token}}
```

**Update Todo:**
```http
PUT http://localhost:8080/api/todos/{{todo_id}}
Authorization: Bearer {{user_token}}
Content-Type: application/json

{
  "title": "Updated title",
  "description": "Updated description"
}
```

**Toggle Completion:**
```http
PATCH http://localhost:8080/api/todos/{{todo_id}}/completion
Authorization: Bearer {{user_token}}
Content-Type: application/json

{
  "completed": true
}
```

**Delete Todo:**
```http
DELETE http://localhost:8080/api/todos/{{todo_id}}
Authorization: Bearer {{user_token}}
```

### 7. Demonstrating User Isolation (User A cannot access User B's todo)

```bash
# Create a todo as testuser
TODO_ID=$(curl -s -X POST http://localhost:8080/api/todos \
  -H "Authorization: Bearer $TOKEN_USER" \
  -H "Content-Type: application/json" \
  -d '{"title": "Test user todo"}' | jq -r '.id')

echo "Created todo: $TODO_ID"

# Try to access testuser's todo with admin token (should work because admin can see all)
curl -s -X GET "http://localhost:8080/api/todos/$TODO_ID" \
  -H "Authorization: Bearer $TOKEN_ADMIN"

# Create another user (you'd need to register via Keycloak first)
# For demo, assume we have TOKEN_USER2 for a different user

# Try to access with a different user's token (should return 404)
curl -s -X GET "http://localhost:8080/api/todos/$TODO_ID" \
  -H "Authorization: Bearer $TOKEN_USER2"
# Expected: 404 Not Found
```

### 8. Demonstrating Admin Access to All Todos

```bash
# Admin can list all todos (including other users')
curl -s -X GET http://localhost:8080/api/todos/admin/all \
  -H "Authorization: Bearer $TOKEN_ADMIN" | jq

# Admin can get specific todo by ID
curl -s -X GET "http://localhost:8080/api/todos/admin/$TODO_ID" \
  -H "Authorization: Bearer $TOKEN_ADMIN" | jq

# Admin can update any todo
curl -s -X PUT "http://localhost:8080/api/todos/admin/$TODO_ID" \
  -H "Authorization: Bearer $TOKEN_ADMIN" \
  -H "Content-Type: application/json" \
  -d '{"title": "Admin updated this"}' | jq

# Admin can delete any todo
curl -s -X DELETE "http://localhost:8080/api/todos/admin/$TODO_ID" \
  -H "Authorization: Bearer $TOKEN_ADMIN"
```

### 9. Testing SMS Registration OTP

```bash
# Send registration OTP
curl -s -X POST http://localhost:8080/api/otp/send/registration \
  -H "Content-Type: application/json" \
  -d '{"phoneNumber": "09123456789"}' | jq

# Response should indicate OTP sent (without revealing if phone exists)

# Verify OTP (replace 123456 with actual OTP received via SMS)
curl -s -X POST http://localhost:8080/api/otp/verify \
  -H "Content-Type: application/json" \
  -d '{"phoneNumber": "09123456789", "purpose": "REGISTRATION", "otp": "123456"}' | jq
```

### 10. Testing SMS Forgot-Password OTP

```bash
# Send password reset OTP (always returns success, even if phone doesn't exist)
curl -s -X POST http://localhost:8080/api/otp/send/password-reset \
  -H "Content-Type: application/json" \
  -d '{"phoneNumber": "09123456789"}' | jq

# Verify OTP
curl -s -X POST http://localhost:8080/api/otp/verify \
  -H "Content-Type: application/json" \
  -d '{"phoneNumber": "09123456789", "purpose": "PASSWORD_RESET", "otp": "123456"}' | jq
```

After successful verification, the user can proceed to Keycloak's password reset flow.

### 11. Testing Keycloak Account Lockout

Keycloak brute-force protection is configured with:
- Max failures: 5
- Wait increment: 60 seconds
- Quick login check: 1 second
- Max delta time: 12 hours

**Test lockout:**

```bash
# Attempt to login with wrong password 5 times
for i in {1..5}; do
  echo "Attempt $i:"
  curl -s -X POST http://localhost:8181/realms/sparkler/protocol/openid-connect/token \
    -H "Content-Type: application/x-www-form-urlencoded" \
    -d "grant_type=password" \
    -d "client_id=sparkler-admin-cli" \
    -d "username=testuser" \
    -d "password=wrongpassword" | jq -r '.error_description // .error'
  sleep 1
done

# The 6th attempt should fail with account locked error
echo "Attempt 6 (should be locked):"
curl -s -X POST http://localhost:8181/realms/sparkler/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=sparkler-admin-cli" \
  -d "username=testuser" \
  -d "password=wrongpassword" | jq
```

Expected response after lockout:
```json
{
  "error": "invalid_grant",
  "error_description": "Account is temporarily locked"
}
```

Wait 15 minutes (or the configured wait time) for automatic unlock.

### 12. Stopping and Cleaning Up

```bash
# Stop all containers
./scripts/setup-containers.sh stop

# Remove containers (keeps volumes)
./scripts/setup-containers.sh remove

# Clean everything (containers, volumes, network)
./scripts/setup-containers.sh clean
```

Or manually:
```bash
docker stop sparkler-app sparkler-keycloak sparkler-keycloak-db sparkler-postgres
docker rm sparkler-app sparkler-keycloak sparkler-keycloak-db sparkler-postgres
docker volume rm sparkler_postgres_data sparkler_keycloak_db_data
docker network rm sparkler-network
```

## Configuration Reference

### application.properties

| Property | Description | Default |
|----------|-------------|---------|
| `server.port` | Application port | 8080 |
| `spring.datasource.url` | PostgreSQL JDBC URL | jdbc:postgresql://localhost:5432/sparkler |
| `spring.security.oauth2.resourceserver.jwt.issuer-uri` | Keycloak issuer URI | http://localhost:8181/realms/sparkler |
| `app.sms.ippanel-api-key` | IPPanel API key | - |
| `app.sms.ippanel-sender-number` | IPPanel sender number | 30005 |
| `app.sms.ippanel-pattern-code` | IPPanel pattern code | verification_code |
| `app.sms.otp-length` | OTP digit length | 6 |
| `app.sms.otp-expiration-minutes` | OTP validity period | 5 |
| `app.sms.max-attempts` | Max verification attempts | 3 |
| `app.sms.resend-limit` | Max resend attempts | 5 |
| `app.sms.resend-window-seconds` | Minimum time between resends | 60 |

## Design Decisions

### 1. Ownership Enforcement at Repository Level

Instead of only checking ownership in controllers, we enforce it in repository queries:
- `findByIdAndOwnerKeycloakSubject()` ensures users can only access their own todos
- Returns 404 for unauthorized access (not 403), preventing information leakage

### 2. Separate Admin Endpoints

Admin operations use separate `/admin/*` endpoints with `@PreAuthorize("hasRole('ADMIN')")`:
- Clear separation of concerns
- Easier to audit and test
- Prevents accidental privilege escalation

### 3. Hashed OTP Storage

OTPs are never stored in plaintext:
- BCrypt hashing (same as passwords)
- Prevents database compromise from revealing valid OTPs

### 4. Provider-Neutral SMS Interface

`SmsProvider` interface allows easy switching between SMS providers:
- IPPanel implementation included
- Can add alternative providers without changing business logic

### 5. Optimistic Locking

Todo entity uses `@Version` for optimistic locking:
- Prevents lost updates in concurrent scenarios
- Returns 409 Conflict on version mismatch (handled by JPA)

### 6. JPA Auditing

`createdAt` and `updatedAt` automatically managed:
- Consistent timestamp handling
- No manual timestamp setting in business logic

## Troubleshooting

### Keycloak realm not imported

Check logs:
```bash
docker logs sparkler-keycloak
```

Ensure the realm JSON is valid and mounted correctly.

### Container networking issues

If the application cannot connect to PostgreSQL or Keycloak when running in Docker:

1. Verify all containers are on the same network:
```bash
docker network inspect sparkler-network
```

2. Check container names match the environment variables:
- PostgreSQL: `sparkler-postgres`
- Keycloak DB: `sparkler-keycloak-db`
- Keycloak: `sparkler-keycloak`

3. Test connectivity from within the app container:
```bash
docker exec sparkler-app ping sparkler-postgres
docker exec sparkler-app ping sparkler-keycloak
```

### Token validation fails

Verify:
- Keycloak issuer URI matches realm URL
- JWK set URI is accessible
- Clock skew between services (< 5 seconds)

### SMS not sending

Check:
- IPPanel API key is valid
- Pattern code exists in IPPanel dashboard
- Phone number format is correct (09xxxxxxxxx)

### 403 Forbidden on admin endpoints

Ensure the user has the ADMIN role in Keycloak:
1. Go to Users → Select user → Role mapping
2. Assign "ADMIN" realm role

### Stopping and Cleaning Up

To stop all containers:
```bash
docker stop sparkler-app sparkler-keycloak sparkler-keycloak-db sparkler-postgres
docker rm sparkler-app sparkler-keycloak sparkler-keycloak-db sparkler-postgres
```

To remove volumes (warning: deletes all data):
```bash
docker volume rm sparkler_postgres_data keycloak_postgres_data
```

To remove the network:
```bash
docker network rm sparkler-network
```

## License

MIT License
