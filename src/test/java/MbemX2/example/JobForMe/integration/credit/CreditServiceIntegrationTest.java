package MbemX2.example.JobForMe.integration.credit;




import MbemX2.example.JobForMe.Dto.Credit.CreditTransactionResponseDto;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.CreditService;
import MbemX2.example.JobForMe.enums.TransactionType;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CreditServiceIntegrationTest {

    @Autowired
    private CreditService creditService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProviderProfileRepository providerProfileRepository;

    @Autowired
    private CreditTransactionRepository creditTransactionRepository;

    private User user;
    private ProviderProfile providerProfile;

    @BeforeEach
    void setUp() {
        user = userRepository.save(
                User.createCustomer(
                        "Credit Test Provider",
                        "+237690123456",
                        "credit-test@example.com"
                )
        );

        providerProfile = providerProfileRepository.save(
                ProviderProfile.create(
                        user,
                        "Bonamoussadi",
                        Set.of("PLUMBING", "ELECTRICITY")
                )
        );
    }

    @Test
    void getCreditBalance_shouldReturnCurrentBalance() {
        Integer balance = creditService.getCreditBalance(user.getId());

        assertNotNull(balance);
        assertEquals(0, balance);
    }

    @Test
    void getCreditBalance_shouldReturnUpdatedBalanceAfterBonus() {
        creditService.awardInitialBonus(user.getId());

        Integer balance = creditService.getCreditBalance(user.getId());

        assertEquals(5, balance);
    }

    @Test
    void getCreditBalance_shouldThrowWhenUserDoesNotExist() {
        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.getCreditBalance(999999L)
        );
    }

    @Test
    void getCreditBalance_shouldThrowWhenProviderProfileDoesNotExist() {
        User customerWithoutProviderProfile = userRepository.save(
                User.createCustomer(
                        "Customer Without Profile",
                        "+237690123457",
                        "customer-without-profile@example.com"
                )
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.getCreditBalance(
                        customerWithoutProviderProfile.getId()
                )
        );
    }

    @Test
    void awardInitialBonus_shouldAwardFiveCredits() {
        Integer balance = creditService.awardInitialBonus(user.getId());

        assertEquals(5, balance);

        ProviderProfile updatedProfile = providerProfileRepository
                .findById(providerProfile.getId())
                .orElseThrow();

        assertEquals(5, updatedProfile.getCreditsBalance());
    }

    @Test
    void awardInitialBonus_shouldCreateInitialBonusTransaction() {
        creditService.awardInitialBonus(user.getId());

        List<CreditTransaction> transactions =
                creditTransactionRepository
                        .findByProviderProfileOrderByCreatedAtDesc(
                                providerProfile
                        );

        assertEquals(1, transactions.size());

        CreditTransaction transaction = transactions.get(0);

        assertEquals(
                TransactionType.INITIAL_BONUS,
                transaction.getTransactionType()
        );

        assertEquals(5, transaction.getCreditAmount());
        assertEquals(5, transaction.getBalanceAfter());

        assertEquals(
                "Five free credits awarded to a new service provider.",
                transaction.getDescription()
        );

        assertNotNull(transaction.getCreatedAt());
    }

    @Test
    void awardInitialBonus_shouldNotAwardBonusTwice() {
        Integer firstBalance =
                creditService.awardInitialBonus(user.getId());

        Integer secondBalance =
                creditService.awardInitialBonus(user.getId());

        assertEquals(5, firstBalance);
        assertEquals(5, secondBalance);

        ProviderProfile updatedProfile = providerProfileRepository
                .findById(providerProfile.getId())
                .orElseThrow();

        assertEquals(5, updatedProfile.getCreditsBalance());

        assertEquals(
                1,
                creditTransactionRepository
                        .findByProviderProfileOrderByCreatedAtDesc(
                                providerProfile
                        ).size()
        );
    }

    @Test
    void awardInitialBonus_shouldThrowWhenUserDoesNotExist() {
        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.awardInitialBonus(999999L)
        );
    }

    @Test
    void awardInitialBonus_shouldThrowWhenProviderProfileDoesNotExist() {
        User customerWithoutProviderProfile = userRepository.save(
                User.createCustomer(
                        "Customer Without Provider",
                        "+237690123458",
                        "customer-without-provider@example.com"
                )
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.awardInitialBonus(
                        customerWithoutProviderProfile.getId()
                )
        );
    }

    @Test
    void getTransactionHistory_shouldReturnEmptyListWhenNoTransactionsExist() {
        List<CreditTransactionResponseDto> history =
                creditService.getTransactionHistory(user.getId());

        assertNotNull(history);
        assertTrue(history.isEmpty());
    }

    @Test
    void getTransactionHistory_shouldReturnProviderTransactions() {
        creditService.awardInitialBonus(user.getId());

        List<CreditTransactionResponseDto> history =
                creditService.getTransactionHistory(user.getId());

        assertEquals(1, history.size());

        CreditTransactionResponseDto transaction = history.get(0);

        assertNotNull(transaction.id());

        assertEquals(
                TransactionType.INITIAL_BONUS,
                transaction.transactionType()
        );

        assertEquals(5, transaction.creditAmount());
        assertEquals(5, transaction.balanceAfter());

        assertEquals(
                "Five free credits awarded to a new service provider.",
                transaction.description()
        );

        assertNotNull(transaction.createdAt());
    }

    @Test
    void getTransactionHistory_shouldThrowWhenUserDoesNotExist() {
        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.getTransactionHistory(999999L)
        );
    }

    @Test
    void getTransactionHistory_shouldThrowWhenProviderProfileDoesNotExist() {
        User customerWithoutProviderProfile = userRepository.save(
                User.createCustomer(
                        "History Test Customer",
                        "+237690123459",
                        "history-customer@example.com"
                )
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> creditService.getTransactionHistory(
                        customerWithoutProviderProfile.getId()
                )
        );
    }

    @Test
    void getTransactionHistory_shouldReturnOnlyTransactionsBelongingToProvider() {
        creditService.awardInitialBonus(user.getId());

        User anotherUser = userRepository.save(
                User.createCustomer(
                        "Another Provider",
                        "+237690123460",
                        "another-provider@example.com"
                )
        );

        ProviderProfile anotherProfile = providerProfileRepository.save(
                ProviderProfile.create(
                        anotherUser,
                        "Akwa",
                        Set.of("CLEANING")
                )
        );

        anotherProfile.addCredits(10);

        creditTransactionRepository.save(
                CreditTransaction.create(
                        anotherProfile,
                        TransactionType.PROMOTIONAL_CREDIT,
                        10,
                        10,
                        "Promotional credits."
                )
        );

        List<CreditTransactionResponseDto> history =
                creditService.getTransactionHistory(user.getId());

        assertEquals(1, history.size());

        assertEquals(
                TransactionType.INITIAL_BONUS,
                history.get(0).transactionType()
        );

        assertEquals(5, history.get(0).creditAmount());
    }
}

