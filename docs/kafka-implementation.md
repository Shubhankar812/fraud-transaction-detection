# Kafka Implementation

## What Kafka Does in This Project

Kafka carries transaction creation events from the `Transaction` service to the `transaction-monitoring` service.

There is one producer, one topic, and one consumer flow:

| Component | Role |
| --- | --- |
| `TransactionEventProducer` | Publishes transaction events |
| `transaction-events` | Kafka topic |
| `TransactionEventConsumer` | Consumes transaction events |

This is not a generic message bus across the whole system. Kafka is currently used only for post-transaction fraud monitoring.

## Producer Side

### Entry point

The producer path starts in [Transaction/src/main/java/com/fraudDetection/Transaction/Service/TransactionService.java](/home/shubhankar/fraud-detection/Transaction/src/main/java/com/fraudDetection/Transaction/Service/TransactionService.java:1).

In `addTransaction(...)`:

1. The incoming `TransactionDB` entity is saved through `transactionRepository.save(transactionDB)`.
2. The saved entity is passed to `transactionEventProducer.publishTransactionCreated(savedTransaction)`.
3. The saved entity is then returned to the API caller.

This means the event is published only after the entity has been persisted and assigned its generated `transactionId`.

### Producer implementation

The producer is implemented in [Transaction/src/main/java/com/fraudDetection/Transaction/Service/TransactionEventProducer.java](/home/shubhankar/fraud-detection/Transaction/src/main/java/com/fraudDetection/Transaction/Service/TransactionEventProducer.java:1).

It injects:

- `KafkaTemplate<String, TransactionEvent>`
- `@Value("${fraud.kafka.transaction-topic}") String transactionTopic`

The method `publishTransactionCreated(TransactionDB transaction)` does two things:

1. It maps the JPA entity into a DTO named `TransactionEvent`.
2. It sends that DTO with:

```java
kafkaTemplate.send(transactionTopic, String.valueOf(transaction.getTransactionId()), event);
```

### Message key

The Kafka message key is:

- `String.valueOf(transaction.getTransactionId())`

That means each message is keyed by transaction id. If the topic later has multiple partitions, records with the same transaction id will consistently hash to the same partition.

### Payload schema

The producer payload DTO is [Transaction/src/main/java/com/fraudDetection/Transaction/DTO/TransactionEvent.java](/home/shubhankar/fraud-detection/Transaction/src/main/java/com/fraudDetection/Transaction/DTO/TransactionEvent.java:1).

Fields:

- `transactionId`
- `fromAccountId`
- `toAccountId`
- `amount`
- `transactionType`
- `status`
- `transactionTime`

This DTO is a transport model, not a JPA entity.

## Producer Configuration

Kafka producer configuration is in [Transaction/src/main/resources/application.properties](/home/shubhankar/fraud-detection/Transaction/src/main/resources/application.properties:1).

Relevant properties:

```properties
spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer
spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JsonSerializer
spring.kafka.producer.properties.spring.json.add.type.headers=false
fraud.kafka.transaction-topic=transaction-events
```

### What these mean

- `bootstrap-servers`: Kafka broker address.
- `key-serializer`: serializes the Kafka key as a string.
- `value-serializer`: serializes the `TransactionEvent` object into JSON.
- `spring.json.add.type.headers=false`: avoids emitting Spring-specific type headers with the message.
- `fraud.kafka.transaction-topic`: externalizes the topic name.

The important detail is that the producer sends plain JSON payloads, not Java-serialized objects.

## Consumer Side

### Entry point

The consumer is implemented in [transaction-monitoring/src/main/java/com/fraudDetection/transaction_monitoring/Service/TransactionEventConsumer.java](/home/shubhankar/fraud-detection/transaction-monitoring/src/main/java/com/fraudDetection/transaction_monitoring/Service/TransactionEventConsumer.java:1).

The listener method is:

```java
@KafkaListener(topics = "${fraud.kafka.transaction-topic}", groupId = "${spring.kafka.consumer.group-id}")
public void consume(TransactionEvent event)
```

That annotation instructs Spring Kafka to:

- subscribe to the topic named by `fraud.kafka.transaction-topic`,
- join the consumer group named by `spring.kafka.consumer.group-id`,
- deserialize each record value into `transaction_monitoring.DTO.TransactionEvent`.

### Consumer processing

When a record arrives:

1. Spring deserializes the JSON payload into `TransactionEvent`.
2. `consume(...)` calls `fraudDetectionService.assess(event)`.
3. The returned `FraudAssessment` is logged.

There is no persistence, retry policy, or downstream producer yet.

## Consumer Configuration

Kafka consumer configuration is in [transaction-monitoring/src/main/resources/application.properties](/home/shubhankar/fraud-detection/transaction-monitoring/src/main/resources/application.properties:1).

Relevant properties:

```properties
spring.kafka.bootstrap-servers=${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
spring.kafka.consumer.group-id=transaction-monitoring-service
spring.kafka.consumer.auto-offset-reset=earliest
spring.kafka.consumer.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer
spring.kafka.consumer.value-deserializer=org.springframework.kafka.support.serializer.JsonDeserializer
spring.kafka.consumer.properties.spring.json.trusted.packages=com.fraudDetection.transaction_monitoring.DTO,com.fraudDetection.Transaction.DTO
spring.kafka.consumer.properties.spring.json.value.default.type=com.fraudDetection.transaction_monitoring.DTO.TransactionEvent
fraud.kafka.transaction-topic=transaction-events
```

### What these mean

- `group-id=transaction-monitoring-service`: this service consumes as one logical group.
- `auto-offset-reset=earliest`: if this group has no committed offset yet, Kafka starts from the earliest retained event.
- `key-deserializer`: reads the key as a string.
- `value-deserializer`: uses Spring's JSON deserializer for the event payload.
- `trusted.packages`: allows deserialization from the listed packages.
- `value.default.type`: forces deserialization into the local `TransactionEvent` DTO.

That last property is important because producer and consumer keep separate DTO classes in different packages. They are structurally similar, so JSON mapping works.

## Exact End-to-End Sequence

The precise runtime sequence for one transaction is:

1. A client sends `POST /transaction/` with JSON transaction data.
2. `TransactionController.addTransaction(...)` receives the request.
3. `TransactionService.addTransaction(...)` saves the entity to MySQL.
4. JPA returns the saved row with generated `transactionId`.
5. `TransactionEventProducer.publishTransactionCreated(...)` builds a `TransactionEvent`.
6. `KafkaTemplate.send(...)` publishes the JSON event to `transaction-events` using the transaction id as key.
7. Kafka stores the record.
8. `transaction-monitoring`'s `@KafkaListener` polls the topic.
9. Spring Kafka deserializes the record into the consumer-side `TransactionEvent` DTO.
10. `FraudDetectionService.assess(...)` evaluates the transaction.
11. The service logs a `FraudAssessment`.

## Why This Implementation Works

The implementation works because the producer and consumer agree on four things:

- the same Kafka broker,
- the same topic name,
- JSON payload serialization,
- the same payload field structure.

If any of those drift, the event flow breaks.

## Important Design Gaps

This Kafka integration is functional but not production-grade yet.

### 1. No delivery confirmation handling

`kafkaTemplate.send(...)` returns a future, but the code does not inspect success or failure.

Result:

- publish failures are not logged or retried explicitly,
- the API may return success even if event delivery later fails.

### 2. No transaction-outbox guarantee

The database save and Kafka publish are separate operations.

Result:

- the DB write can succeed and the Kafka publish can fail,
- the system can lose fraud-analysis events unless an outbox pattern is added.

### 3. No dead-letter handling

Malformed messages or consumer exceptions are not routed to a dead-letter topic.

### 4. No versioned event contract

`TransactionEvent` has no version field or schema registry support.

### 5. No persisted fraud result

The consumer only logs the assessment today.

## Why Kafka Was Chosen Instead of HTTP

For this use case, Kafka is a better fit than a direct HTTP call from `Transaction` to `transaction-monitoring` because:

- transaction creation should not wait for fraud analysis,
- fraud monitoring can temporarily be down without blocking transaction storage,
- the same event can later feed more consumers,
- Kafka preserves ordered records per key/partition better than ad hoc async HTTP patterns.

## Minimal Local Setup

The two services need:

```bash
export KAFKA_BOOTSTRAP_SERVERS=localhost:9092
```

Topic creation depends on the Kafka broker configuration. There is no code in this repository that explicitly creates the topic, so either:

- Kafka auto-topic creation must be enabled, or
- `transaction-events` must be created manually.

## Summary

Kafka is implemented here as a single event pipeline:

- save transaction,
- publish JSON event,
- consume event,
- score for fraud.

That pipeline is the core asynchronous mechanism in the project.
