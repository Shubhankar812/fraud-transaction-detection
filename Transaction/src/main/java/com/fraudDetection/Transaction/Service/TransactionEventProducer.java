package com.fraudDetection.Transaction.Service;

import com.fraudDetection.Transaction.DTO.TransactionEvent;
import com.fraudDetection.Transaction.Entity.TransactionDB;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class TransactionEventProducer {

    private final KafkaTemplate<String, TransactionEvent> kafkaTemplate;
    private final String transactionTopic;

    public TransactionEventProducer(KafkaTemplate<String, TransactionEvent> kafkaTemplate,
                                    @Value("${fraud.kafka.transaction-topic}") String transactionTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.transactionTopic = transactionTopic;
    }

    public void publishTransactionCreated(TransactionDB transaction) {
        TransactionEvent event = new TransactionEvent(
                transaction.getTransactionId(),
                transaction.getFromAccountId(),
                transaction.getToAccountId(),
                transaction.getAmount(),
                transaction.getTransactionType(),
                transaction.getStatus(),
                transaction.getTransactionTime()
        );

        kafkaTemplate.send(transactionTopic, String.valueOf(transaction.getTransactionId()), event);
    }
}
