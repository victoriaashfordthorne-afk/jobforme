
package MbemX2.example.JobForMe.Mapper;

import MbemX2.example.JobForMe.Dto.Job.JobResponseDto;
import MbemX2.example.JobForMe.Dto.Job.JobSummaryDto;

import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobPhoto;

import java.util.List;

public class JobMapper {

    private JobMapper() {
    }

    public static JobResponseDto toResponseDto(Job job) {

        if (job == null) {
            return null;
        }

        return new JobResponseDto(
                job.getId(),
                UserMapper.toSummaryDto(job.getCustomer()),
                job.getTitle(),
                job.getDescription(),
                job.getCategory(),
                job.getNeighborhood(),
                job.getDesiredDate(),
                job.getBudget(),
                job.getStatus(),
                toPhotoUrls(job.getPhotos()),
                job.getExpiresAt(),
                job.getCreatedAt()
        );
    }

    public static JobSummaryDto toSummaryDto(Job job) {

        if (job == null) {
            return null;
        }

        return new JobSummaryDto(
                job.getId(),
                UserMapper.toSummaryDto(job.getCustomer()),
                job.getTitle(),
                job.getCategory(),
                job.getNeighborhood(),
                job.getBudget(),
                job.getStatus(),
                toPhotoUrls(job.getPhotos()),
                job.getCreatedAt()
        );
    }

    private static List<String> toPhotoUrls(List<JobPhoto> photos) {

        if (photos == null) {
            return List.of();
        }

        return photos.stream()
                .map(JobPhoto::getImageUrl)
                .toList();
    }
}
