
package MbemX2.example.JobForMe.Mapper;

import MbemX2.example.JobForMe.Dto.Credit.CreditPackageResponseDto;

import MbemX2.example.JobForMe.Entity.CreditPackage;

public class CreditPackageMapper {

    private CreditPackageMapper() {
    }

    public static CreditPackageResponseDto toResponseDto(
            CreditPackage creditPackage) {

        if (creditPackage == null) {
            return null;
        }

        return new CreditPackageResponseDto(
                creditPackage.getId(),
                creditPackage.getName(),
                creditPackage.getDescription(),
                creditPackage.getCreditQuantity(),
                creditPackage.getPrice(),
                creditPackage.getActive(),
                creditPackage.getCreatedAt()
        );
    }
}
