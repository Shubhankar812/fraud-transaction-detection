package com.fraudDetection.transaction_monitoring.Controller;

import com.fraudDetection.transaction_monitoring.DTO.TransactionEvent;
import com.fraudDetection.transaction_monitoring.Entity.MonitoredTransaction;
import com.fraudDetection.transaction_monitoring.Entity.fraudTransaction;
import com.fraudDetection.transaction_monitoring.Service.MonitoredTransactionService;
import com.fraudDetection.transaction_monitoring.Service.fraudDetectionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/transaction-monitoring")
public class MonitoredTransactionController {

    private final MonitoredTransactionService monitoredTransactionService;

//    @Autowired
    public fraudDetectionService fds;

    public MonitoredTransactionController(MonitoredTransactionService monitoredTransactionService,fraudDetectionService fds) {
        this.monitoredTransactionService = monitoredTransactionService;
        this.fds=fds;
    }




    @GetMapping("/transactions")
    public List<MonitoredTransaction> getAllTransactions() {
        return monitoredTransactionService.getAllTransactions();
    }

    @GetMapping("/transactions/{transactionId}")
    public MonitoredTransaction getTransactionById(@PathVariable Long transactionId) {
        return monitoredTransactionService.getTransactionBySourceId(transactionId);
    }

    @GetMapping("/fraud/latest")
    public fraudTransaction detectLatestFraud() {
        return fds.detectLatestFraud();
    }
}
