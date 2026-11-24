package MbemX2.example.JobForMe.Mapper;




import MbemX2.example.JobForMe.Dto.PhoneChange.PhoneChangeResponseDto;
import MbemX2.example.JobForMe.Entity.PhoneChangeRequest;

public class PhoneChangeRequestMapper {

    private PhoneChangeRequestMapper() {
    }

    public static PhoneChangeResponseDto toResponseDto(
            PhoneChangeRequest request) {

        if (request == null) {
            return null;
        }

        return new PhoneChangeResponseDto(
                request.getId(),
                request.getOldPhoneNumber(),
                request.getNewPhoneNumber(),
                request.getNewPhoneVerified(),
                request.getStatus(),
                request.getAdminResponse(),
                request.getCreatedAt(),
                request.getReviewedAt()
        );
    }
}

