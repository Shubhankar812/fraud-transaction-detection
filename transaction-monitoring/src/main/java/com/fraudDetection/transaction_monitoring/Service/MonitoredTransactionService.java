package com.fraudDetection.transaction_monitoring.Service;

import com.fraudDetection.transaction_monitoring.DTO.TransactionEvent;
import com.fraudDetection.transaction_monitoring.Entity.MonitoredTransaction;
import com.fraudDetection.transaction_monitoring.Entity.fraudTransaction;
import com.fraudDetection.transaction_monitoring.Repository.MonitoredTransactionRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class MonitoredTransactionService {

    private final MonitoredTransactionRepository monitoredTransactionRepository;

    public MonitoredTransactionService(MonitoredTransactionRepository monitoredTransactionRepository) {
        this.monitoredTransactionRepository = monitoredTransactionRepository;
    }

    public MonitoredTransaction saveConsumedTransaction(TransactionEvent event) {
        MonitoredTransaction monitoredTransaction = monitoredTransactionRepository
                .findBySourceTransactionId(event.getTransactionId())
                .orElseGet(MonitoredTransaction::new);



        return monitoredTransactionRepository.save(monitoredTransaction);
    }

    public List<MonitoredTransaction> getAllTransactions() {
        return monitoredTransactionRepository.findAllByOrderByConsumedAtDesc();
    }

    public MonitoredTransaction getTransactionBySourceId(Long sourceTransactionId) {
        return monitoredTransactionRepository.findBySourceTransactionId(sourceTransactionId).orElse(null);
    }
    public MonitoredTransaction getLatestTransaction() {
        return monitoredTransactionRepository
                .findTopByOrderByIdDesc()
                .orElse(null);
    }
}
