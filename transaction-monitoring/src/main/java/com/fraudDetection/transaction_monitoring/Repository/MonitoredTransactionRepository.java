package com.fraudDetection.transaction_monitoring.Repository;

import com.fraudDetection.transaction_monitoring.Entity.MonitoredTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MonitoredTransactionRepository extends JpaRepository<MonitoredTransaction, Long> {

    Optional<MonitoredTransaction> findBySourceTransactionId(Long sourceTransactionId);

    List<MonitoredTransaction> findAllByOrderByConsumedAtDesc();

    Optional<MonitoredTransaction> findTopByOrderByIdDesc();
}
