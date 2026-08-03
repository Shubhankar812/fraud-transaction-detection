# Fraud Detection Brainstorming Ideas

## Product Ideas

- Real-time fraud command center: show live transaction stream, risk score, model explanation, rule hits, and analyst decision status.
- Fraud case timeline: group suspicious transactions by account/customer and show how risk evolved over time.
- Explainable alerts: store rule contributions and Spring AI explanation separately so analysts can audit why a transaction was flagged.
- Analyst feedback loop: allow `CONFIRMED_FRAUD`, `FALSE_POSITIVE`, and `NEEDS_REVIEW` labels, then use the labels for model/rule tuning.
- Customer trust score: combine account age, transaction frequency, historical chargebacks, and velocity patterns.
- Simulation mode: replay historical transaction events into Kafka to demo detection behavior.

## Technical Ideas

- Kafka topics:
  - `transaction-events` for new transactions.
  - `fraud-alerts` for flagged events.
  - `fraud-decisions` for analyst decisions.
  - `transaction-events-dlt` for bad payloads.
- Stream processing: add Kafka Streams or Flink later for velocity checks like "5 transfers in 2 minutes".
- Feature service: maintain rolling features per account, such as average amount, last transaction time, daily total, and unique recipients.
- Hybrid scoring: combine deterministic rules, anomaly detection, and Spring AI explanations instead of letting the LLM make final decisions.
- Prompt hardening: ask Spring AI for structured JSON with `decision`, `riskScore`, `signals`, and `explanation`.
- Alert persistence: add `FraudAlert` with transaction id, score, decision, reason, model response, and status.
- Observability: add correlation ids, Kafka lag metrics, fraud score distribution metrics, and per-service health dashboards.
- Security: move DB passwords and API keys to environment variables or a secrets manager.
- Resilience: use retries, dead-letter topics, idempotent consumers, and duplicate transaction-event detection.

## Demo Ideas

- "High-value transfer" demo: transaction above threshold triggers immediate `FRAUD_REVIEW`.
- "Self-transfer anomaly" demo: same `fromAccountId` and `toAccountId` triggers suspicious behavior.
- "LLM explanation" demo: enable `FRAUD_AI_ENABLED=true` and show a concise analyst-friendly reason.
- "Replay attack" demo: publish repeated transaction events for one account and show velocity scoring.
- "False-positive workflow" demo: analyst marks an alert as false positive and the system records feedback.

## Near-Term Build Plan

1. Persist fraud alerts in `transaction-monitoring`.
2. Publish flagged alerts to a new `fraud-alerts` topic.
3. Add a small dashboard/API for recent alerts.
4. Create Docker Compose for MySQL, Kafka, and services.
5. Add Testcontainers tests for Kafka producer/consumer behavior.
