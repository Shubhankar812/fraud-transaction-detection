package com.fraudDetection.transaction_monitoring.Service;

import com.fraudDetection.transaction_monitoring.Entity.MonitoredTransaction;
import com.fraudDetection.transaction_monitoring.Entity.fraudTransaction;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;


@Service
public class fraudDetectionService {




//    public fraudDetectionService(ChatClient.Builder chatClientBuilder) {
//        this.chatClient = chatClientBuilder.build();
//    }
//
//    @Autowired
//    public void setMonitoredTransactionService(MonitoredTransactionService monitoredTransactionService) {
//        this.monitoredTransactionService = monitoredTransactionService;
//    }

    private final ChatClient chatClient;
    private final MonitoredTransactionService monitoredTransactionService;

    public fraudDetectionService(ChatClient.Builder builder,
                                 MonitoredTransactionService monitoredTransactionService) {
        this.chatClient = builder.build();
        this.monitoredTransactionService = monitoredTransactionService;
    }
    public fraudTransaction detectLatestFraud() {

        MonitoredTransaction transaction =
                monitoredTransactionService.getLatestTransaction();

        if (transaction == null) {
            throw new RuntimeException("No transactions found");
        }

        String prompt = """
                You are an expert banking fraud analyst.

                Analyse the following transaction.

                Transaction Id : %s
                From Account : %s
                To Account : %s
                Amount : %s
                Transaction Type : %s
                Status : %s
                Transaction Time : %s

                Return ONLY valid JSON.

                {
                  "isFraud": true,
                  "confidence": 90,
                  "reason": "..."
                }
                """
                .formatted(
                        transaction.getSourceTransactionId(),
                        transaction.getFromAccountId(),
                        transaction.getToAccountId(),
                        transaction.getAmount(),
                        transaction.getTransactionType(),
                        transaction.getStatus(),
                        transaction.getTransactionTime()
                );

        return chatClient
                .prompt()
                .user(prompt)
                .call()
                .entity(fraudTransaction.class);
    }
}