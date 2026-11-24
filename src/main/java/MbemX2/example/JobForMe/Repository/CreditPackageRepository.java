
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.CreditPackage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CreditPackageRepository extends JpaRepository<CreditPackage, Long> {

    List<CreditPackage> findByActiveTrueOrderByPriceAsc();
}
