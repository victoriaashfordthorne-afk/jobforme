package MbemX2.example.JobForMe.Mapper;





import MbemX2.example.JobForMe.Dto.JobPhoto.JobPhotoResponseDto;
import MbemX2.example.JobForMe.Entity.JobPhoto;

public class JobPhotoMapper {

    private JobPhotoMapper() {
    }

    public static JobPhotoResponseDto toResponseDto(JobPhoto photo) {

        if (photo == null) {
            return null;
        }

        return new JobPhotoResponseDto(
                photo.getId(),
                photo.getImageUrl(),
                photo.getCreatedAt()
        );
    }
}
