
package MbemX2.example.JobForMe.Mapper;

import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileResponseDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderSummaryDto;
import MbemX2.example.JobForMe.Entity.ProviderProfile;

import java.util.HashSet;
import java.util.Set;

public class ProviderProfileMapper {

    private ProviderProfileMapper() {
    }

    public static ProviderProfileResponseDto toResponseDto(
            ProviderProfile providerProfile) {

        if (providerProfile == null) {
            return null;
        }

        return new ProviderProfileResponseDto(
                providerProfile.getId(),
                providerProfile.getUser().getId(),
                providerProfile.getNeighborhood(),
                copySkills(providerProfile),
                providerProfile.getProviderStatus(),
                providerProfile.getCreditsBalance(),
                providerProfile.getCreatedAt()
        );
    }

    public static ProviderSummaryDto toSummaryDto(
            ProviderProfile providerProfile) {

        if (providerProfile == null) {
            return null;
        }

        return new ProviderSummaryDto(
                providerProfile.getId(),
                providerProfile.getUser().getFullName(),
                providerProfile.getUser().getProfilePhoto(),
                providerProfile.getNeighborhood(),
                copySkills(providerProfile)
        );
    }

    private static Set<String> copySkills(ProviderProfile providerProfile) {

        if (providerProfile.getSkills() == null) {
            return new HashSet<>();
        }

        return new HashSet<>(providerProfile.getSkills());
    }
}
