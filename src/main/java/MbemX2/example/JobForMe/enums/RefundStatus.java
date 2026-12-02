package MbemX2.example.JobForMe.enums;

public enum RefundStatus {
    PENDING,
    APPROVED,
    REJECTED,
    COMPLETED,
    /** An approved refund withdrawn by an administrator before the money was sent. */
    CANCELLED
}
