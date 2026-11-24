
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.enums.TransactionType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CreditTransactionRepository
        extends JpaRepository<CreditTransaction, Long> {

    List<CreditTransaction> findByProviderProfileOrderByCreatedAtDesc(
            ProviderProfile providerProfile
    );

    boolean existsByProviderProfileAndTransactionType(
            ProviderProfile providerProfile,
            TransactionType transactionType
    );
}
