package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Dto.Credit.CreditPackageResponseDto;
import MbemX2.example.JobForMe.Dto.CreditDto.CreditPackageRequestDto;

import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Mapper.CreditPackageMapper;
import MbemX2.example.JobForMe.Repository.CreditPackageRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class CreditPackageService {

    private final CreditPackageRepository creditPackageRepository;

    // Create a new credit package
    public CreditPackageResponseDto createPackage(CreditPackageRequestDto request) {

        CreditPackage creditPackage = CreditPackage.create(
                request.name(),
                request.description(),
                request.creditQuantity(),
                request.price()
        );

        if (Boolean.FALSE.equals(request.active())) {
            creditPackage.deactivate();
        }

        CreditPackage savedPackage = creditPackageRepository.save(creditPackage);

        return CreditPackageMapper.toResponseDto(savedPackage);
    }

    // Update an existing credit package
    public CreditPackageResponseDto updatePackage(
            Long packageId,
            CreditPackageRequestDto request
    ) {

        CreditPackage creditPackage = findPackage(packageId);

        creditPackage.update(
                request.name(),
                request.description(),
                request.creditQuantity(),
                request.price(),
                request.active()
        );

        CreditPackage updatedPackage = creditPackageRepository.save(creditPackage);

        return CreditPackageMapper.toResponseDto(updatedPackage);
    }

    // Get one credit package
    @Transactional(readOnly = true)
    public CreditPackageResponseDto getPackageById(Long packageId) {

        CreditPackage creditPackage = findPackage(packageId);

        return CreditPackageMapper.toResponseDto(creditPackage);
    }

    // Get all credit packages
    @Transactional(readOnly = true)
    public List<CreditPackageResponseDto> getAllPackages() {

        return creditPackageRepository.findAll()
                .stream()
                .map(CreditPackageMapper::toResponseDto)
                .toList();
    }

    // Get only active packages available for purchase
    @Transactional(readOnly = true)
    public List<CreditPackageResponseDto> getActivePackages() {

        return creditPackageRepository.findByActiveTrueOrderByPriceAsc()
                .stream()
                .map(CreditPackageMapper::toResponseDto)
                .toList();
    }

    // Activate a package
    public CreditPackageResponseDto activatePackage(Long packageId) {

        CreditPackage creditPackage = findPackage(packageId);

        creditPackage.activate();

        return CreditPackageMapper.toResponseDto(
                creditPackageRepository.save(creditPackage)
        );
    }

    // Deactivate a package
    public CreditPackageResponseDto deactivatePackage(Long packageId) {

        CreditPackage creditPackage = findPackage(packageId);

        creditPackage.deactivate();

        return CreditPackageMapper.toResponseDto(
                creditPackageRepository.save(creditPackage)
        );
    }

    // Find package or throw an exception
    private CreditPackage findPackage(Long packageId) {

        return creditPackageRepository.findById(packageId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Credit package not found.")
                );
    }
}

