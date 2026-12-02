package MbemX2.example.JobForMe.Mapper;



import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.RefundRequest;

public class RefundRequestMapper {

    private RefundRequestMapper() {
    }

    public static RefundResponseDto toResponseDto(
            RefundRequest refundRequest) {

        if (refundRequest == null) {
            return null;
        }

        Payment payment = refundRequest.getPayment();

        return new RefundResponseDto(
                refundRequest.getId(),
                payment.getId(),
                payment.getAmount(),
                refundRequest.getReason(),
                refundRequest.getRefundStatus(),
                refundRequest.getAdminResponse(),
                refundRequest.getCreatedAt(),
                refundRequest.getReviewedAt(),
                payment.getTransactionReference(),
                payment.getCreditsToReceive(),
                refundRequest.getCompletedAt(),
                refundRequest.getRefundOperatorTransactionId(),
                refundRequest.getRefundedAmount(),
                refundRequest.getRefundedCurrency(),
                refundRequest.getCompletionNote(),
                refundRequest.getCancelledAt(),
                refundRequest.getCancellationReason()
        );
    }
}
