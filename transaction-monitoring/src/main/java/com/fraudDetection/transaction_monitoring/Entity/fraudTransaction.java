package com.fraudDetection.transaction_monitoring.Entity;

public class fraudTransaction {

    private Boolean isFraud;
    private Integer confidence;
    private String reason;

    public fraudTransaction() {
    }

    public fraudTransaction(Boolean isFraud, Integer confidence, String reason) {
        this.isFraud = isFraud;
        this.confidence = confidence;
        this.reason = reason;
    }

    public Boolean getIsFraud() {
        return isFraud;
    }

    public void setIsFraud(Boolean isFraud) {
        this.isFraud = isFraud;
    }

    public Integer getConfidence() {
        return confidence;
    }

    public void setConfidence(Integer confidence) {
        this.confidence = confidence;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
