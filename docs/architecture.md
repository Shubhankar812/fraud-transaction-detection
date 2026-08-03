# Fraud Detection Architecture

## System Purpose

This repository is a small microservices-based fraud detection system. It separates core banking data management from fraud analysis:

- `Customer` manages customer records.
- `Account` manages account records.
- `Transaction` manages transactions and emits transaction events.
- `transaction-monitoring` consumes transaction events and evaluates fraud risk.
- `discovery-service` provides Eureka-based service discovery.

The design uses both synchronous and asynchronous communication:

- Synchronous HTTP is used when one service needs an immediate response.
- Kafka is used when a service should react to a business event without blocking the original request.

## Services

| Service | Port | Main role | Storage | Integration style |
| --- | ---: | --- | --- | --- |
| `discovery-service` | `8761` | Eureka registry | None | Registry only |
| `Customer` | `8001` | CRUD for customer records | MySQL `CustomerDB` | HTTP provider |
| `Account` | `8000` | CRUD for account records | MySQL `AccountDB` | HTTP provider and HTTP client |
| `Transaction` | `8002` | CRUD for transactions | MySQL `TransactionDB` | HTTP provider and Kafka producer |
| `transaction-monitoring` | `8003` | Fraud scoring for transaction events | Configured for MySQL `tmDB`, no entity currently used | Kafka consumer |

## High-Level Flow

### 1. Service registration

Every business service registers itself with Eureka using:

- `eureka.client.service-url.defaultZone=http://localhost:8761/eureka`
- `eureka.client.register-with-eureka=true`
- `eureka.client.fetch-registry=true`

That lets services call each other by logical name instead of fixed hostnames.

### 2. Synchronous flow: Account to Customer

`Account` uses a load-balanced `WebClient.Builder` bean in [Account/src/main/java/com/fraudDetection/Account/configurations/WebClientConfig.java](/home/shubhankar/fraud-detection/Account/src/main/java/com/fraudDetection/Account/configurations/WebClientConfig.java:1).

`CustomerClientImpl` then calls:

- `http://CUSTOMER-SERVICE/customer/{id}`

Because `CUSTOMER-SERVICE` matches the customer service's Eureka name, Spring Cloud resolves the target instance dynamically.

This path is synchronous because `Account` needs the customer response immediately before returning data.

### 3. Asynchronous flow: Transaction to Monitoring

When a transaction is created:

1. `POST /transaction/` reaches [TransactionController.java](/home/shubhankar/fraud-detection/Transaction/src/main/java/com/fraudDetection/Transaction/Controller/TransactionController.java:1).
2. The controller calls `TransactionService.addTransaction(...)`.
3. `TransactionService` persists the transaction in MySQL.
4. After persistence, `TransactionEventProducer` converts that saved entity into a `TransactionEvent`.
5. The producer publishes the event to Kafka topic `transaction-events`.
6. `transaction-monitoring` subscribes to the same topic.
7. `TransactionEventConsumer` receives the event and forwards it to `FraudDetectionService`.
8. `FraudDetectionService` calculates a fraud decision and logs the result.

That is the core event-driven architecture in this project.

## Why Kafka Is Used Here

Kafka is not being used for simple CRUD. It is used for event propagation after a transaction is created.

That choice solves three design problems:

### 1. It removes fraud checking from the write path

The `Transaction` service can save the transaction and return quickly. It does not need to wait for fraud analysis to finish.

Without Kafka, the `Transaction` service would have to call `transaction-monitoring` synchronously, which would:

- increase request latency,
- couple transaction creation to fraud service availability,
- make the transaction API fail more often when downstream analysis is unavailable.

### 2. It decouples responsibilities

`Transaction` owns transaction persistence.

`transaction-monitoring` owns fraud evaluation.

The producer only needs to know:

- the Kafka topic name,
- the event schema.

It does not need to know how fraud rules work, whether AI is enabled, or what monitoring does with the event.

### 3. It makes fan-out possible later

Today there is one consumer. Later, the same transaction event could be consumed by:

- alerting,
- analytics,
- audit logging,
- ledger reconciliation,
- notification services.

Kafka makes that extension natural without changing the transaction write API.

## Transaction-Monitoring Service: Why It Exists

`transaction-monitoring` exists to isolate fraud evaluation from transaction capture.

Its job is not to create or update transactions. Its job is to react to transaction events and decide whether the event looks risky.

Separating this concern is useful because fraud logic tends to evolve independently:

- thresholds change,
- rules get more complex,
- AI enrichment may be added or removed,
- alerts may later need persistence,
- analysts may want replayable event streams.

If that logic lived directly inside `Transaction`, every fraud change would be a transaction-service deployment and every analysis failure could directly affect transaction creation.

## Current Architecture Limitations

The current code is a working prototype, but there are important limits:

- `transaction-monitoring` only logs fraud decisions; it does not persist them yet.
- The event is emitted after database save, but there is no outbox pattern or transactional Kafka guarantee.
- There is no dead-letter topic for bad payloads or processing failures.
- The fraud score is deterministic and local unless `FRAUD_AI_ENABLED=true`.
- The `Account` to `Customer` relationship model is weak; `AccountController` keeps `accId` as controller state, which is not a proper relational design.

## Suggested Runtime Order

1. Start MySQL databases.
2. Start Kafka on `localhost:9092`, or set `KAFKA_BOOTSTRAP_SERVERS`.
3. Start `discovery-service`.
4. Start `Customer`, `Account`, `Transaction`, `transaction-monitoring`.
5. Create customers, accounts, and transactions through the REST APIs.

## Summary

The architecture uses:

- Eureka for discovery,
- REST for direct request/response interactions,
- Kafka for asynchronous transaction event streaming,
- a dedicated monitoring service for fraud analysis.

That split is the main architectural idea in this repository.
