package com.fraudDetection.transaction_monitoring.Service;

import com.fraudDetection.transaction_monitoring.DTO.TransactionEvent;
import com.fraudDetection.transaction_monitoring.Entity.fraudTransaction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class TransactionEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventConsumer.class);

    private final MonitoredTransactionService monitoredTransactionService;



   public TransactionEventConsumer(
            MonitoredTransactionService monitoredTransactionService) {


        this.monitoredTransactionService = monitoredTransactionService;
    }

    @KafkaListener(topics = "${fraud.kafka.transaction-topic}", groupId = "${spring.kafka.consumer.group-id}")
    public void consume(TransactionEvent event) {

        monitoredTransactionService.saveConsumedTransaction(event);

//        log.info("Transaction {} consumed and assessed with decision={}, confidence={}",
//                event.getTransactionId(),
//                Boolean.TRUE.equals(result.getIsFraud()) ? "FRAUD_REVIEW" : "ALLOW",
//                result.getConfidence());
    }
}
