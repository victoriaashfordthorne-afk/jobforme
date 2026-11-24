package MbemX2.example.JobForMe.Mapper;




import MbemX2.example.JobForMe.Dto.Rating.RatingResponseDto;
import MbemX2.example.JobForMe.Entity.Rating;

public class RatingMapper {

    private RatingMapper() {
    }

    public static RatingResponseDto toResponseDto(Rating rating) {

        if (rating == null) {
            return null;
        }

        return new RatingResponseDto(
                rating.getId(),
                UserMapper.toSummaryDto(rating.getReviewer()),
                rating.getScore(),
                rating.getComment(),
                rating.getCreatedAt()
        );
    }
}

