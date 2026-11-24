package MbemX2.example.JobForMe.Mapper;




import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Entity.RefundRequest;

public class RefundRequestMapper {

    private RefundRequestMapper() {
    }

    public static RefundResponseDto toResponseDto(
            RefundRequest refundRequest) {

        if (refundRequest == null) {
            return null;
        }

        return new RefundResponseDto(
                refundRequest.getId(),
                refundRequest.getPayment().getId(),
                refundRequest.getPayment().getAmount(),
                refundRequest.getReason(),
                refundRequest.getRefundStatus(),
                refundRequest.getAdminResponse(),
                refundRequest.getCreatedAt(),
                refundRequest.getReviewedAt()
        );
    }
}
