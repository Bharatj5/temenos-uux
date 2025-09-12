import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ShareHoldingRepository extends JpaRepository<ShareHolding, Long> {

    @Query("SELECT DISTINCT sh FROM ShareHolding sh LEFT JOIN FETCH sh.children WHERE sh.parent IS NULL AND sh.portfolio.id = :portfolioId")
    List<ShareHolding> findAllParentsWithChildrenByPortfolioId(@Param("portfolioId") Long portfolioId);
}

