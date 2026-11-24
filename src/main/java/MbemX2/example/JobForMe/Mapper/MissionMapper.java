
package MbemX2.example.JobForMe.Mapper;

import MbemX2.example.JobForMe.Dto.Mission.MissionResponseDto;
import MbemX2.example.JobForMe.Entity.Mission;

public class MissionMapper {

    private MissionMapper() {
    }

    public static MissionResponseDto toResponseDto(Mission mission) {

        if (mission == null) {
            return null;
        }

        return new MissionResponseDto(
                mission.getId(),

                mission.getApplication().getId(),

                mission.getMissionStatus(),

                mission.isCustomerConfirmedCompletion(),

                mission.isProviderConfirmedCompletion(),

                mission.getCancellationRequestedBy() != null
                        ? mission.getCancellationRequestedBy().getId()
                        : null,

                mission.getCancellationReason(),

                mission.getCancellationResponse(),

                mission.getCancellationReviewedBy() != null
                        ? mission.getCancellationReviewedBy().getId()
                        : null,

                mission.getCancellationReviewedAt(),

                mission.getStartedAt(),

                mission.getCompletedAt(),

                mission.getCreatedAt(),

                mission.getUpdatedAt()
        );
    }
}
