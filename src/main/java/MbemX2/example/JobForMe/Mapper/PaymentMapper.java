package MbemX2.example.JobForMe.Mapper;



import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Entity.Payment;

public class PaymentMapper {

    private PaymentMapper() {
    }

    public static PaymentResponseDto toResponseDto(Payment payment) {

        if (payment == null) {
            return null;
        }

        return new PaymentResponseDto(
                payment.getId(),
                payment.getPaymentMethod(),
                payment.getPaymentStatus(),
                payment.getAmount(),
                payment.getCreditsToReceive(),
                payment.getTransactionReference(),
                payment.getPaidAt(),
                payment.getCreatedAt(),
                payment.getPaymentPhoneNumber(),
                payment.getOperatorTransactionId(),
                payment.getProofSubmittedAt(),
                payment.getReviewedAt(),
                payment.getReviewNote(),
                payment.getRefundedAt()
        );
    }
}
