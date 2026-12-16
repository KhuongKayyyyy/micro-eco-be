# Architectural Improvements Roadmap

**Version**: 1.0  
**Priority**: High  
**Timeline**: 3-4 months  

## Executive Summary

The microservices architecture has fundamental issues in data persistence, logging, configuration, and inter-service communication. This document outlines a strategic roadmap to transform from a prototype (2.8/10) to a production-ready system (8.5/10).

---

## 1. Data Persistence Standardization
- **Problem**: 3 services use MongoDB, 8 use ConcurrentHashMap (in-memory)
- **Impact**: Data loss on restart, scalability bottleneck, inconsistent querying
- **Risk Level**: CRITICAL for production

### Phase 1: Standardize to MongoDB (Weeks 1-4)

#### 1.1 Identify All Domain Models
```
Services using ConcurrentHashMap:
├── UserService (UserRecord, AddressRecord)
├── OrderService (OrderRecord, OrderItem, Timeline)
├── PaymentService (Payment, Intent, Transaction)
├── ShippingService (Shipment, Event)
├── ReviewService (ReviewRecord)
├── SearchService (Document, KeywordIndex)
├── NotificationService (Template, Message)
└── AnalyticsService (Event, OrderSnapshot, ProductSnapshot)
```

#### 1.2 Convert to MongoDB Entities

**Example - UserService**:

```java
// Before
private Map<String, UserRecord> users = new ConcurrentHashMap<>();

// After
@Document(collection = "users")
@Data
public class User {
    @Id
    private String id;
    private String email;
    private String password;
    private String fullName;
    private String phone;
    private List<Address> addresses;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

public interface UserRepository extends MongoRepository<User, String> {
    Optional<User> findByEmail(String email);
}
```

#### 1.3 Update All Services

**Timeline**:
- Week 1: UserService + OrderService (highest priority)
- Week 2: PaymentService + ShippingService
- Week 3: ReviewService + SearchService
- Week 4: NotificationService + AnalyticsService

#### 1.4 Migration Strategy
```
Step 1: Keep old ConcurrentHashMap as fallback
Step 2: Write all new data to MongoDB
Step 3: Read from MongoDB first, fall back to ConcurrentHashMap
Step 4: Run migration script to copy all in-memory data to MongoDB
Step 5: Remove ConcurrentHashMap code

// Example implementation:
public Optional<User> findById(String userId) {
    try {
        return userRepository.findById(userId);  // Try MongoDB first
    } catch (Exception e) {
        logger.warn("MongoDB failed, falling back to cache", e);
        return Optional.ofNullable(inMemoryUsers.get(userId));  // Fallback
    }
}
```

### Phase 2: Polyglot Persistence (Months 3-4)

Once MongoDB is stable, consider specialized databases:

| Service | Primary DB | Cache | Rationale |
|---------|-----------|-------|-----------|
| ProductService | MongoDB | Redis (24h) | Read-heavy, catalog doesn't change often |
| OrderService | MongoDB | None | Transactional, needs durability |
| PaymentService | MongoDB | None | Critical, no caching for payments |
| SearchService | **Elasticsearch** | Redis | Full-text search requires ES |
| AnalyticsService | **PostgreSQL (TimescaleDB)** | None | Time-series data, better for analytics |
| NotificationService | MongoDB | None | Write-heavy, throughput matters |
| UserService | MongoDB | Redis (session) | Cache user sessions, not persistent data |
| CartService | MongoDB | Redis | Shopping cart, high volatility |

**Implementation**:
```yaml
# docker-compose.yml
services:
  mongodb:
    image: mongo:6.0
    ports:
      - "27017:27017"
    volumes:
      - mongo-data:/data/db

  elasticsearch:
    image: docker.elastic.co/elasticsearch/elasticsearch:8.0.0
    environment:
      - discovery.type=single-node
    ports:
      - "9200:9200"

  redis:
    image: redis:7.0
    ports:
      - "6379:6379"

  postgres:
    image: postgres:15
    environment:
      POSTGRES_DB: analytics
    ports:
      - "5432:5432"
```

### Phase 3: Transactions & Consistency (Month 5)

```java
// Implement saga pattern for distributed transactions
@Service
public class OrderCheckoutSaga {
    
    @Transactional
    public OrderResponse checkout(CheckoutRequest request) {
        try {
            // Step 1: Create order
            Order order = orderService.createOrder(request);
            
            // Step 2: Reserve inventory
            inventoryService.reserve(order.getItems());
            
            // Step 3: Create payment intent
            Payment payment = paymentService.createIntent(order);
            
            // Step 4: Capture payment
            paymentService.capture(payment);
            
            // On success: Confirm all steps
            return CheckoutResponse.success(order);
            
        } catch (Exception e) {
            // On failure: Rollback all steps
            rollbackAllSteps();
            throw new CheckoutFailedException(e);
        }
    }
    
    private void rollbackAllSteps() {
        // Release inventory
        // Cancel payment
        // Mark order as failed
    }
}
```

---

## 2. Logging & Observability

### Current State: Zero Logging (🔴 CRITICAL)
- **Problem**: No log statements in any service
- **Impact**: Cannot debug production issues, no audit trail
- **Risk Level**: CRITICAL for operations

### Implementation Plan (Weeks 1-3)

#### 2.1 Add SLF4J Dependency

```xml
<!-- Add to all pom.xml files -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-logging</artifactId>
</dependency>
```

#### 2.2 Create Correlation ID Filter

```java
@Component
public class CorrelationIdFilter extends OncePerRequestFilter {
    private static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
    private static final String CORRELATION_ID_MDC_KEY = "correlationId";
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) 
            throws ServletException, IOException {
        String correlationId = request.getHeader(CORRELATION_ID_HEADER);
        if (correlationId == null || correlationId.isEmpty()) {
            correlationId = UUID.randomUUID().toString();
        }
        
        MDC.put(CORRELATION_ID_MDC_KEY, correlationId);
        response.addHeader(CORRELATION_ID_HEADER, correlationId);
        
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.clear();
        }
    }
}
```

#### 2.3 Add Logging to All Services

**Pattern for each method**:

```java
private static final Logger logger = LoggerFactory.getLogger(OrderService.class);

public CheckoutResponse checkout(String userId, String idempotencyKey, CheckoutRequest request) {
    logger.info("Checkout initiated: userId={}, idempotencyKey={}", userId, idempotencyKey);
    
    if (idempotencyIndex.containsKey(idempotencyKey)) {
        logger.debug("Idempotent checkout found, returning cached result");
        return CheckoutResponse.from(orders.get(idempotencyIndex.get(idempotencyKey)));
    }
    
    try {
        OrderRecord order = new OrderRecord(userId, request.getAddressId(), request.getItems());
        orders.put(order.getId(), order);
        idempotencyIndex.put(idempotencyKey, order.getId());
        
        logger.info("Order created successfully: orderId={}, userId={}", order.getId(), userId);
        return CheckoutResponse.from(order);
        
    } catch (Exception e) {
        logger.error("Checkout failed: userId={}, error={}", userId, e.getMessage(), e);
        throw e;
    }
}
```

#### 2.4 Logback Configuration

```xml
<!-- Create logback.xml in src/main/resources/ -->
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
    <include resource="org/springframework/boot/logging/logback/defaults.xml"/>
    
    <!-- Correlation ID pattern -->
    <property name="LOG_PATTERN" 
        value="%d{yyyy-MM-dd HH:mm:ss} [%thread] %X{correlationId} %-5level %logger{36} - %msg%n"/>
    
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>${LOG_PATTERN}</pattern>
        </encoder>
    </appender>
    
    <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>logs/app.log</file>
        <encoder>
            <pattern>${LOG_PATTERN}</pattern>
        </encoder>
        <rollingPolicy class="ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy">
            <fileNamePattern>logs/app-%d{yyyy-MM-dd}.%i.log</fileNamePattern>
            <maxFileSize>100MB</maxFileSize>
            <maxHistory>30</maxHistory>
        </rollingPolicy>
    </appender>
    
    <root level="INFO">
        <appender-ref ref="CONSOLE"/>
        <appender-ref ref="FILE"/>
    </root>
    
    <!-- Debug specific packages -->
    <logger name="com.example" level="DEBUG"/>
</configuration>
```

### 2.5 Distributed Tracing with Spring Cloud Sleuth

```xml
<!-- Add to pom.xml -->
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-sleuth</artifactId>
</dependency>

<!-- Optional: Send to Zipkin -->
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-sleuth-zipkin</artifactId>
</dependency>
```

```yaml
# application.yml
spring:
  sleuth:
    sampler:
      probability: 1.0  # Sample all requests (adjust for production)
  zipkin:
    base-url: http://localhost:9411  # Zipkin server
```

---

## 3. Configuration Management Externalization

### Current State: 15+ Hardcoded Values (🔴 CRITICAL)

### Implementation (Weeks 1-2)

#### 3.1 Create application.properties Template

```properties
# ============================================================
# SHIPPING CONFIGURATION
# ============================================================
app.shipping.default-fee=30000
app.shipping.base-fee=25000
app.shipping.weight-multiplier=1500
app.shipping.province-local-fee=5000
app.shipping.province-remote-fee=12000
app.shipping.estimated-days=2

# ============================================================
# PAYMENT CONFIGURATION
# ============================================================
app.payment.provider=stripe
app.payment.stripe.api-key=${STRIPE_API_KEY:}
app.payment.stripe.webhook-secret=${STRIPE_WEBHOOK_SECRET:}
app.payment.timeout-seconds=10
app.payment.retry-max-attempts=3

# ============================================================
# INVENTORY CONFIGURATION
# ============================================================
app.inventory.reservation-expiry-minutes=15
app.inventory.low-stock-threshold=10
app.inventory.restock-alert-quantity=20

# ============================================================
# TAX CONFIGURATION
# ============================================================
app.tax.vat-percentage=10
app.tax.country=VN

# ============================================================
# VOUCHER CONFIGURATION
# ============================================================
app.voucher.save-discount-rate=0.10
app.voucher.max-discount=100000
app.voucher.max-per-user-per-month=5

# ============================================================
# SEARCH CONFIGURATION
# ============================================================
app.search.default-page-size=20
app.search.max-page-size=100
app.search.index-batch-size=1000

# ============================================================
# INTER-SERVICE CONFIGURATION
# ============================================================
app.services.product.url=http://localhost:8001
app.services.product.timeout-seconds=5
app.services.inventory.url=http://localhost:8002
app.services.inventory.timeout-seconds=5
app.services.order.url=http://localhost:8003
app.services.order.timeout-seconds=10
app.services.cart.url=http://localhost:8004
app.services.cart.timeout-seconds=5
app.services.payment.url=http://localhost:8005
app.services.payment.timeout-seconds=10
app.services.shipping.url=http://localhost:8006
app.services.shipping.timeout-seconds=5
app.services.notification.url=http://localhost:8007
app.services.notification.timeout-seconds=5
app.services.analytics.url=http://localhost:8008
app.services.analytics.timeout-seconds=5

# ============================================================
# LOGGING CONFIGURATION
# ============================================================
logging.level.com.example=DEBUG
logging.level.org.springframework.web=INFO
logging.pattern.console=%d{yyyy-MM-dd HH:mm:ss} [%thread] %X{correlationId} %-5level %logger{36} - %msg%n
```

#### 3.2 Create ConfigurationProperties Classes

```java
@Configuration
@ConfigurationProperties(prefix = "app.shipping")
@Data
public class ShippingConfiguration {
    private BigDecimal defaultFee;
    private BigDecimal baseFee;
    private BigDecimal weightMultiplier;
    private BigDecimal provinceLocalFee;
    private BigDecimal provinceRemoteFee;
    private Integer estimatedDays;
}

// Usage in ShippingService:
@Service
@RequiredArgsConstructor
public class ShippingService {
    private final ShippingConfiguration config;
    
    public ShippingFeeResponse calculateFee(ShippingRequest request) {
        BigDecimal baseFee = config.getBaseFee();
        BigDecimal weightFee = request.getWeight().multiply(config.getWeightMultiplier());
        BigDecimal locationFee = request.isRemote() 
            ? config.getProvinceRemoteFee() 
            : config.getProvinceLocalFee();
        
        return ShippingFeeResponse.builder()
            .fee(baseFee.add(weightFee).add(locationFee))
            .estimatedDays(config.getEstimatedDays())
            .build();
    }
}
```

#### 3.3 Environment-Specific Profiles

```properties
# application-dev.properties
spring.data.mongodb.uri=mongodb://localhost:27017/micro-eco-dev
app.payment.provider=mock
logging.level.com.example=DEBUG

# application-staging.properties
spring.data.mongodb.uri=mongodb://mongo-staging:27017/micro-eco-staging
app.payment.provider=stripe-test
logging.level.com.example=INFO

# application-prod.properties
spring.data.mongodb.uri=${MONGODB_URI}
app.payment.provider=stripe
app.payment.stripe.api-key=${STRIPE_API_KEY}
logging.level.com.example=WARN
```

---

## 4. Inter-Service Communication

### Current State: Zero Communication (🟡 MEDIUM)
- **Problem**: No service-to-service calls
- **Impact**: Services operate in isolation
- **Timeline**: After data persistence stabilizes

### Implementation (Months 2-3)

#### 4.1 Add OpenFeign Dependency

```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-openfeign</artifactId>
</dependency>
```

#### 4.2 Create Feign Clients

```java
// InventoryServiceClient in OrderService
@FeignClient(
    name = "inventory-service",
    url = "${app.services.inventory.url}",
    configuration = FeignClientConfig.class
)
public interface InventoryServiceClient {
    
    @PostMapping("/api/v1/inventory/internal/reserve")
    ReservationResponse reserve(@RequestBody ReservationRequest request);
    
    @PostMapping("/api/v1/inventory/internal/confirm")
    void confirmReservation(@RequestBody ConfirmationRequest request);
    
    @PostMapping("/api/v1/inventory/internal/release")
    void releaseReservation(@RequestBody ReleaseRequest request);
}

// PaymentServiceClient in OrderService
@FeignClient(name = "payment-service", url = "${app.services.payment.url}")
public interface PaymentServiceClient {
    
    @PostMapping("/api/v1/payment-intent")
    PaymentResponse createIntent(@RequestBody PaymentRequest request);
    
    @PostMapping("/api/v1/payment/capture")
    PaymentResponse capture(@RequestBody CaptureRequest request);
}
```

#### 4.3 Add Resilience4j Circuit Breaker

```xml
<dependency>
    <groupId>io.github.resilience4j</groupId>
    <artifactId>resilience4j-spring-boot2</artifactId>
    <version>2.0.0</version>
</dependency>
```

```yaml
# application.yml
resilience4j:
  circuitbreaker:
    instances:
      inventory-service:
        registerHealthIndicator: true
        slidingWindowSize: 10
        minimumNumberOfCalls: 5
        permittedNumberOfCallsInHalfOpenState: 3
        automaticTransitionFromOpenToHalfOpenEnabled: true
        waitDurationInOpenState: 5s
        failureRateThreshold: 50
        eventConsumerBufferSize: 10
  
  retry:
    instances:
      inventory-service:
        maxAttempts: 3
        waitDuration: 1000
  
  timelimiter:
    instances:
      inventory-service:
        cancelRunningFuture: true
        timeoutDuration: 5s
```

#### 4.4 Implement Saga Pattern for OrderCheckout

```java
@Service
@RequiredArgsConstructor
public class OrderCheckoutOrchestrator {
    private final OrderService orderService;
    private final InventoryServiceClient inventoryClient;
    private final PaymentServiceClient paymentClient;
    private final ShippingServiceClient shippingClient;
    private final NotificationServiceClient notificationClient;
    
    @CircuitBreaker(name = "inventory-service")
    @Retry(name = "inventory-service")
    @TimeLimiter(name = "inventory-service")
    public CheckoutResponse checkout(String userId, CheckoutRequest request) {
        logger.info("Starting checkout orchestration: userId={}", userId);
        
        try {
            // Step 1: Create order
            OrderRecord order = orderService.createOrder(userId, request);
            logger.info("Order created: orderId={}", order.getId());
            
            // Step 2: Reserve inventory
            ReservationResponse reservation = inventoryClient.reserve(
                ReservationRequest.builder()
                    .orderId(order.getId())
                    .items(order.getItems())
                    .build()
            );
            logger.info("Inventory reserved: reservationId={}", reservation.getId());
            
            // Step 3: Create payment
            PaymentResponse payment = paymentClient.createIntent(
                PaymentRequest.builder()
                    .orderId(order.getId())
                    .amount(order.getTotal())
                    .build()
            );
            logger.info("Payment intent created: paymentId={}", payment.getId());
            
            // Step 4: Capture payment
            paymentClient.capture(
                CaptureRequest.builder()
                    .paymentId(payment.getId())
                    .amount(order.getTotal())
                    .build()
            );
            logger.info("Payment captured: paymentId={}", payment.getId());
            
            // Step 5: Create shipment
            ShippingResponse shipping = shippingClient.createShipment(
                ShippingRequest.builder()
                    .orderId(order.getId())
                    .userId(userId)
                    .address(request.getAddress())
                    .items(order.getItems())
                    .build()
            );
            logger.info("Shipment created: trackingCode={}", shipping.getTrackingCode());
            
            // Step 6: Send confirmation notification
            notificationClient.sendNotification(
                NotificationRequest.builder()
                    .userId(userId)
                    .type(NotificationType.ORDER_CONFIRMED)
                    .orderId(order.getId())
                    .build()
            );
            
            logger.info("Checkout completed successfully: orderId={}", order.getId());
            return CheckoutResponse.from(order);
            
        } catch (Exception e) {
            logger.error("Checkout failed, rolling back", e);
            rollback();
            throw new CheckoutFailedException(e);
        }
    }
    
    private void rollback() {
        // Release inventory, cancel payment, etc.
        logger.info("Checkout rollback initiated");
    }
}
```

---

## 5. Error Handling & Exception Hierarchy

### Current State: 40+ ResponseStatusException (🟡 MEDIUM)

### Implementation (Week 3)

#### 5.1 Create Exception Hierarchy

```java
// Base exception
public abstract class ApplicationException extends RuntimeException {
    private final String errorCode;
    private final HttpStatus httpStatus;
    
    public ApplicationException(String message, String errorCode, HttpStatus httpStatus) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }
}

// Business exceptions
public class NotFoundException extends ApplicationException {
    public NotFoundException(String message) {
        super(message, "NOT_FOUND", HttpStatus.NOT_FOUND);
    }
}

public class ValidationException extends ApplicationException {
    public ValidationException(String message) {
        super(message, "VALIDATION_ERROR", HttpStatus.BAD_REQUEST);
    }
}

public class ConflictException extends ApplicationException {
    public ConflictException(String message) {
        super(message, "CONFLICT", HttpStatus.CONFLICT);
    }
}

public class InsufficientResourceException extends ApplicationException {
    public InsufficientResourceException(String message) {
        super(message, "INSUFFICIENT_RESOURCE", HttpStatus.BAD_REQUEST);
    }
}

public class ExternalServiceException extends ApplicationException {
    public ExternalServiceException(String message, String serviceName) {
        super("External service error: " + serviceName + " - " + message, 
              "EXTERNAL_SERVICE_ERROR", HttpStatus.SERVICE_UNAVAILABLE);
    }
}
```

#### 5.2 Create Global Exception Handler

```java
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {
    
    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<ApiError> handleApplicationException(ApplicationException ex, HttpServletRequest request) {
        logger.error("Application exception: {}", ex.getErrorCode(), ex);
        
        ApiError error = ApiError.builder()
            .code(ex.getErrorCode())
            .message(ex.getMessage())
            .path(request.getRequestURI())
            .requestId(MDC.get("correlationId"))
            .timestamp(LocalDateTime.now())
            .build();
        
        return ResponseEntity
            .status(ex.getHttpStatus())
            .body(error);
    }
    
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        logger.warn("Validation error: {}", ex.getMessage());
        
        List<String> details = ex.getBindingResult()
            .getFieldErrors()
            .stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .collect(Collectors.toList());
        
        ApiError error = ApiError.builder()
            .code("VALIDATION_ERROR")
            .message("Request validation failed")
            .details(details)
            .path(request.getRequestURI())
            .requestId(MDC.get("correlationId"))
            .timestamp(LocalDateTime.now())
            .build();
        
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(error);
    }
    
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGenericException(Exception ex, HttpServletRequest request) {
        logger.error("Unexpected error", ex);
        
        ApiError error = ApiError.builder()
            .code("INTERNAL_SERVER_ERROR")
            .message("An unexpected error occurred")
            .path(request.getRequestURI())
            .requestId(MDC.get("correlationId"))
            .timestamp(LocalDateTime.now())
            .build();
        
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(error);
    }
}
```

#### 5.3 Standard Error Response

```java
@Data
@Builder
public class ApiError {
    private String requestId;
    private String code;
    private String message;
    private List<String> details;
    private String path;
    private LocalDateTime timestamp;
}
```

---

## 6. API Response Standardization

### Implementation (Week 2)

```java
@Data
@Builder
public class ApiResponse<T> {
    private String requestId;
    private String status;  // "success" or "error"
    private int code;
    private T data;
    private ApiError error;
    private LocalDateTime timestamp;
    
    public static <T> ApiResponse<T> success(T data, HttpServletRequest request) {
        return ApiResponse.<T>builder()
            .requestId(MDC.get("correlationId"))
            .status("success")
            .code(HttpStatus.OK.value())
            .data(data)
            .timestamp(LocalDateTime.now())
            .build();
    }
}
```

---

## 7. Testing Strategy

### Implementation (Weeks 1-4 of each service migration)

See comprehensive testing guide in separate document.

---

## 8. Timeline Summary

| Month | Week | Task | Priority | Effort |
|-------|------|------|----------|--------|
| 1 | 1-2 | Add logging + configuration | HIGH | 10 days |
| 1 | 3 | Data persistence (UserService, OrderService) | CRITICAL | 8 days |
| 1 | 4 | Error handling + API responses | MEDIUM | 5 days |
| 2 | 1-2 | Data persistence (remaining services) | CRITICAL | 10 days |
| 2 | 3-4 | Tests for migrated services | HIGH | 10 days |
| 3 | 1-2 | Inter-service communication | MEDIUM | 8 days |
| 3 | 3-4 | Resilience & distributed tracing | MEDIUM | 8 days |
| 4 | 1-2 | Load testing & optimization | MEDIUM | 10 days |
| 4 | 3 | Production deployment prep | HIGH | 5 days |
| 4 | 4 | Go-live & monitoring | HIGH | 5 days |

**Total: 12 weeks (~3 months)**

---

## Success Metrics

✅ All services use MongoDB for persistence  
✅ All business logic includes logging  
✅ All services have 80%+ test coverage  
✅ All hardcoded values externalized to config  
✅ All inter-service calls use circuit breaker  
✅ All responses follow standardized format  
✅ Error handling follows exception hierarchy  
✅ Distributed tracing working across all services  
✅ Zero data loss on service restart  
✅ Production deployment successful  

**Target Architecture Score: 8.5/10**

