# Transaction-Monitoring Service

## Purpose

`transaction-monitoring` is the fraud analysis service in this system.

It exists to consume transaction events asynchronously and decide whether each transaction should be allowed or flagged for review.

This service is needed because fraud analysis has different operational requirements from transaction capture:

- it can evolve independently,
- it may become more computationally expensive,
- it may later use external models or third-party systems,
- it should not delay the transaction write API,
- it may need event replay or separate scaling.

## Why It Should Be Separate From Transaction Service

If fraud analysis lived inside `Transaction`, several problems would appear:

- creating a transaction would become slower,
- failures in fraud logic could fail transaction creation,
- changing fraud rules would force redeployments of the transaction service,
- scaling transaction writes and fraud analysis independently would be impossible.

By splitting the service:

- `Transaction` stays focused on recording transactions,
- `transaction-monitoring` stays focused on interpretation and risk assessment.

That separation is the main reason the Kafka-based design exists.

## Current Implementation

The service has two main classes:

| Class | Responsibility |
| --- | --- |
| `TransactionEventConsumer` | Receives Kafka events |
| `FraudDetectionService` | Scores the event |

### Consumer

In [transaction-monitoring/src/main/java/com/fraudDetection/transaction_monitoring/Service/TransactionEventConsumer.java](/home/shubhankar/fraud-detection/transaction-monitoring/src/main/java/com/fraudDetection/transaction_monitoring/Service/TransactionEventConsumer.java:1), the method:

```java
public void consume(TransactionEvent event)
```

is annotated with `@KafkaListener`.

That makes the service event-driven. No REST endpoint is required for the core fraud flow.

### Fraud scoring

In [transaction-monitoring/src/main/java/com/fraudDetection/transaction_monitoring/Service/FraudDetectionService.java](/home/shubhankar/fraud-detection/transaction-monitoring/src/main/java/com/fraudDetection/transaction_monitoring/Service/FraudDetectionService.java:1), the flow is:

1. Run deterministic rule-based scoring.
2. If AI is disabled, return that result.
3. If AI is enabled and a `ChatClient.Builder` exists, ask the model for a concise explanation.
4. If AI fails, fall back to the rule-based result.

This is a good design choice for a prototype because the service remains usable without external AI dependencies.

## Current Fraud Rules

The baseline rules are:

- amount `>= 100000`: add 60 risk points,
- amount `>= 50000`: add 35 risk points,
- same source and destination account: add 30 risk points,
- non-`SUCCESS` status: add 15 risk points.

Decision logic:

- score `>= 70` -> `FRAUD_REVIEW`
- otherwise -> `ALLOW`

Risk is capped at `100`.

## AI Layer

The AI layer is optional and controlled by:

```properties
fraud.ai.enabled=${FRAUD_AI_ENABLED:false}
spring.ai.openai.api-key=${OPENAI_API_KEY:}
spring.ai.openai.chat.enabled=${FRAUD_AI_ENABLED:false}
```

Behavior:

- default local mode: rules only,
- AI-enabled mode: rules plus model-generated explanation,
- model failure: automatic fallback to rules only.

Important detail:

The AI layer does not currently override the numeric score or decision. It mainly replaces the reason text with model output while keeping the baseline decision and score.

## What The Service Does Not Yet Do

Today `transaction-monitoring` does not:

- persist fraud alerts,
- expose a REST API for alert retrieval,
- publish follow-up Kafka events,
- maintain case management state,
- notify users or operators,
- use historical transaction context,
- call `Account` or `Customer` for enrichment,
- send suspicious events to a dead-letter topic.

So its current role is analytical, not operational.

## Why This Service Still Matters Even In Prototype Form

Even though it only logs results today, the service still validates the architectural pattern:

- transaction creation emits business events,
- fraud logic is downstream and independent,
- the system can later grow without changing the transaction API contract.

That is important because fraud systems usually become more event-driven over time, not less.

## Recommended Next Steps

The highest-value improvements for this service are:

1. Add a `FraudAlert` entity and store `transactionId`, `decision`, `riskScore`, `reason`, and processed timestamp.
2. Expose alert query endpoints for review workflows.
3. Add consumer error handling and a dead-letter topic.
4. Add richer rules using customer/account history.
5. Publish downstream alert events when `decision=FRAUD_REVIEW`.

## Summary

`transaction-monitoring` is needed to keep fraud analysis asynchronous, isolated, and extensible.

Its current implementation is intentionally simple:

- listen to Kafka,
- score the transaction,
- optionally enrich the explanation with AI,
- log the result.

That makes it the natural place for future fraud intelligence work.
