
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Credit.CreditTransactionResponseDto;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.CreditTransactionMapper;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;

import MbemX2.example.JobForMe.enums.TransactionType;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class CreditService {

    private final ProviderProfileRepository providerProfileRepository;
    private final CreditTransactionRepository creditTransactionRepository;
    private final UserRepository userRepository;

    // Get the authenticated provider's current credit balance
    @Transactional(readOnly = true)
    public Integer getCreditBalance(Long userId) {

        ProviderProfile providerProfile = findProviderProfileByUserId(userId);

        return providerProfile.getCreditsBalance();
    }

    // Get the authenticated provider's complete transaction history
    @Transactional(readOnly = true)
    public List<CreditTransactionResponseDto> getTransactionHistory(Long userId) {

        ProviderProfile providerProfile = findProviderProfileByUserId(userId);

        return creditTransactionRepository
                .findByProviderProfileOrderByCreatedAtDesc(providerProfile)
                .stream()
                .map(CreditTransactionMapper::toResponseDto)
                .toList();
    }

    // Find the provider profile belonging to the authenticated user
    private ProviderProfile findProviderProfileByUserId(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found.")
                );

        return providerProfileRepository.findByUser(user)
                .orElseThrow(() ->
                        new EntityNotFoundException("Provider profile not found.")
                );
    }


    public Integer awardInitialBonus(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found.")
                );

        // Provider row lock shared with every other balance change.
        ProviderProfile providerProfile =
                providerProfileRepository.findByUserForUpdate(user)
                        .orElseThrow(() ->
                                new EntityNotFoundException("Provider profile not found.")
                        );

        boolean alreadyReceivedBonus =
                creditTransactionRepository
                        .existsByProviderProfileAndTransactionType(
                                providerProfile,
                                TransactionType.INITIAL_BONUS
                        );

        if (alreadyReceivedBonus) {
            return providerProfile.getCreditsBalance();
        }

        int bonusAmount = 5;

        providerProfile.addCredits(bonusAmount);

        CreditTransaction transaction = CreditTransaction.create(
                providerProfile,
                TransactionType.INITIAL_BONUS,
                bonusAmount,
                providerProfile.getCreditsBalance(),
                "Five free credits awarded to a new service provider."
        );

        creditTransactionRepository.save(transaction);

        providerProfileRepository.save(providerProfile);

        return providerProfile.getCreditsBalance();
    }

}
