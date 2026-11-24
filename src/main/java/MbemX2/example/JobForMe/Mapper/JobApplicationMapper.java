package MbemX2.example.JobForMe.Mapper;




import MbemX2.example.JobForMe.Dto.Job.JobApplicationResponseDto;
import MbemX2.example.JobForMe.Entity.JobApplication;

public class JobApplicationMapper {

    private JobApplicationMapper() {
    }

    public static JobApplicationResponseDto toResponseDto(
            JobApplication application) {

        if (application == null) {
            return null;
        }

        return new JobApplicationResponseDto(
                application.getId(),
                JobMapper.toSummaryDto(application.getJob()),
                ProviderProfileMapper.toSummaryDto(
                        application.getProviderProfile()
                ),
                application.getMessage(),
                application.getStatus(),
                application.getAppliedAt(),
                application.getUpdatedAt()
        );
    }
}

