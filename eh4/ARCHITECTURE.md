# OAuth Headless Authentication - Architecture

## Overview

Deze applicatie demonstreert een headless OAuth flow met QR-code authenticatie, gebouwd volgens Quarkus best practices en enterprise Java standaarden.

## Architectuur

De applicatie volgt een **clean architecture** pattern met duidelijke scheiding van verantwoordelijkheden:

```
org.arcus/
├── model/          # Domain models en DTOs
├── service/        # Business logic
├── resource/       # REST endpoints (JAX-RS)
├── websocket/      # WebSocket endpoints
└── util/           # Utility classes
```

## Componenten

### 1. Model Layer (`model/`)

**OAuthSession**
- Immutable domain object dat een OAuth sessie representeert
- Bevat QR code, deeplink, en cryptografische sleutels
- Value object pattern

**OAuthStatusUpdate**
- Enum-based status updates voor real-time feedback
- Factory methods voor verschillende statussen
- Encapsuleert WebSocket message formatting

### 2. Service Layer (`service/`)

**OAuthService** (`@ApplicationScoped`)
- Core business logic voor OAuth flow
- Verantwoordelijk voor:
  - Sessie initialisatie
  - HTTP communicatie met OAuth endpoints
  - Authorization code polling
  - Token exchange
  - User info retrieval
- Stateless service met dependency injection
- Custom exception handling (`OAuthException`)
- Comprehensive logging

### 3. Resource Layer (`resource/`)

**LoginResource** (`@Path("/login")`)
- REST endpoint voor login pagina
- Gebruikt Qute templating voor server-side rendering
- Delegeert business logic naar services
- Proper exception handling en logging

### 4. WebSocket Layer (`websocket/`)

**OAuthWebSocketHandler** (`@ServerEndpoint`)
- Real-time communicatie met browser
- Asynchrone OAuth flow executie via `ExecutorService`
- Session management met `ConcurrentHashMap`
- Event-driven architecture met callbacks

### 5. Utility Layer (`util/`)

**QrCodeGenerator** (`@ApplicationScoped`)
- QR code generatie met ZXing library
- Base64 encoding voor embedding in HTML

**CryptoUtil** (`@ApplicationScoped`)
- RSA key pair generation
- PEM formatting
- Hex/byte conversie
- Reusable cryptografische operaties

## Design Patterns

### Dependency Injection (CDI)
```java
@ApplicationScoped  // Singleton scope
@Inject            // Constructor/field injection
```

### Service Layer Pattern
- Business logic geïsoleerd van presentatie
- Testbaar zonder HTTP/WebSocket context
- Herbruikbaar door meerdere consumers

### Repository Pattern (Implied)
- `OAuthService` beheert sessies in-memory
- Kan eenvoudig worden uitgebreid met persistence

### Observer Pattern
- WebSocket callbacks voor status updates
- `Consumer<OAuthStatusUpdate>` voor loose coupling

### Factory Pattern
- `OAuthStatusUpdate` factory methods
- Type-safe status creatie

## Data Flow

```
1. Browser → GET /login
2. LoginResource → OAuthService.initializeSession()
3. OAuthService → OAuth API (authorize)
4. QR code gegenereerd en getoond
5. Browser → WebSocket connect
6. WebSocket → START_POLLING message
7. OAuthWebSocketHandler → OAuthService.completeOAuthFlow()
8. Background thread poll OAuth API
9. Status updates via WebSocket callback
10. Token exchange en user info retrieval
11. SUCCESS/ERROR status naar browser
```

## Quarkus Features

### CDI (ArC)
- `@ApplicationScoped` voor singletons
- `@Inject` voor dependency injection
- Constructor injection preferred

### JAX-RS (REST)
- `@Path`, `@GET`, `@Produces`
- Type-safe parameter binding met `@QueryParam`

### Qute Templating
- Type-safe server-side rendering
- `.data()` method chaining voor parameters

### WebSockets
- Jakarta WebSocket API
- `@ServerEndpoint` declaratieve endpoints
- Lifecycle annotations: `@OnOpen`, `@OnMessage`, `@OnClose`, `@OnError`

### Logging
- JBoss Logging framework
- Structured logging met placeholders

## Security Considerations

1. **RSA Key Management**
   - Keys per sessie gegenereerd
   - Private keys in-memory only
   - Sessies worden opgeruimd na gebruik

2. **HTTPS/WSS**
   - Protocol detection in JavaScript
   - Automatic upgrade voor secure connections

3. **Session Management**
   - UUID-based session IDs
   - Thread-safe concurrent collections
   - Automatic cleanup on WebSocket close

## Testing Strategy

Testbare architectuur door:
- Dependency injection
- Interface-based design (waar nodig)
- Gescheiden concerns
- Mock-friendly services

## Future Enhancements

1. **Persistence**
   - Hibernate/Panache voor sessie opslag
   - Database-backed session management

2. **Monitoring**
   - Micrometer metrics
   - Health checks
   - Distributed tracing

3. **Security**
   - Rate limiting
   - CSRF protection
   - OAuth scope validation

4. **Scalability**
   - Redis voor distributed sessions
   - Kafka voor event streaming
   - Horizontal scaling support

## Code Quality

- **Logging**: Comprehensive met structured logging
- **Exception Handling**: Custom exceptions met context
- **Immutability**: Value objects waar mogelijk
- **Thread Safety**: Concurrent collections
- **Documentation**: JavaDoc voor publieke APIs
- **Separation of Concerns**: Clear layer boundaries
