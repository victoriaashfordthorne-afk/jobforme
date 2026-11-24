package MbemX2.example.JobForMe.Mapper;

import MbemX2.example.JobForMe.Dto.User.UserSuspensionResponseDto;
import MbemX2.example.JobForMe.Dto.User.UserSummaryDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Entity.UserSuspension;

public class UserSuspensionMapper {

    private UserSuspensionMapper() {
    }

    public static UserSuspensionResponseDto toResponseDto(
            UserSuspension suspension) {

        if (suspension == null) {
            return null;
        }

        User user = suspension.getUser();
        User admin = suspension.getAdmin();

        UserSummaryDto userSummary =
                UserMapper.toSummaryDto(user);

        UserSummaryDto adminSummary =
                UserMapper.toSummaryDto(admin);

        return new UserSuspensionResponseDto(
                suspension.getId(),
                userSummary,
                adminSummary,
                suspension.getReason(),
                suspension.getSuspendedAt(),
                suspension.getSuspensionEndsAt(),
                suspension.getReactivatedAt(),
                suspension.getActive()
        );
    }
}