package MbemX2.example.JobForMe.Mapper;



import MbemX2.example.JobForMe.Dto.User.UserResponseDto;
import MbemX2.example.JobForMe.Dto.User.UserSummaryDto;
import MbemX2.example.JobForMe.Entity.User;

public class UserMapper {

    private UserMapper() {
    }

    public static UserResponseDto toResponseDto(User user) {

        if (user == null) {
            return null;
        }

        return new UserResponseDto(
                user.getId(),
                user.getFullName(),
                user.getPhoneNumber(),
                user.getEmail(),
                user.getProfilePhoto(),
                user.getAccountStatus(),
                user.getRoles(),
                user.getCreatedAt()
        );
    }

    public static UserSummaryDto toSummaryDto(User user) {

        if (user == null) {
            return null;
        }

        return new UserSummaryDto(
                user.getId(),
                user.getFullName(),
                user.getProfilePhoto()
        );
    }
}
