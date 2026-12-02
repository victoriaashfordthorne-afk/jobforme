package MbemX2.example.JobForMe.enums;

/**
 * Who recorded an operator transaction ID for a payment.
 */
public enum OperatorTransactionIdSource {
    PROVIDER_SUBMISSION,
    ADMIN_CORRECTION,
    /** The operator transaction ID of a refund sent back to the provider. */
    REFUND_PAYOUT
}
