package com.example.sse.notification;

import org.springframework.stereotype.Component;

/**
 * Central place to shape {@code event_key} strings so every producer uses the same conventions.
 * Keys must include the recipient dimension to keep uniqueness per user inbox row.
 */
@Component
public class EventKeyFactory {

    public String forReference(String referenceType, long referenceId, long recipientId) {
        return referenceType + "_" + referenceId + "_" + recipientId;
    }

    /** Example: REQUEST_APPROVED_{requestId}_{recipientId} */
    public String requestApproved(long requestId, long recipientId) {
        return "REQUEST_APPROVED_" + requestId + "_" + recipientId;
    }

    /** Example: CASE_REJECTED_{caseId}_{recipientId} */
    public String caseRejected(long caseId, long recipientId) {
        return "CASE_REJECTED_" + caseId + "_" + recipientId;
    }
}
