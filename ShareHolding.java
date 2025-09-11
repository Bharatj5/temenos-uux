import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import org.hibernate.annotations.Formula;

@Entity
@Table(name = "share_holdings")
@Getter
@Setter
public class ShareHolding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // --- Relationship to Portfolio ---
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "portfolio_id", nullable = false)
    private Portfolio portfolio;

    @Column(name = "ticker_symbol", nullable = false, length = 10)
    private String tickerSymbol;

    @Column(name = "share_name", nullable = false)
    private String shareName;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal quantity;

    @Column(name = "original_quantity", precision = 19, scale = 4)
    private BigDecimal originalQuantity;

    @Column(name = "calculated_price", precision = 19, scale = 4)
    private BigDecimal calculatedPrice;

    @Column(name = "historical_price", precision = 19, scale = 4)
    private BigDecimal historicalPrice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private ShareHolding parent;

    @OneToMany(
        mappedBy = "parent",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    private Set<ShareHolding> children = new HashSet<>();

    @Formula("(SELECT SUM(c.calculated_price) FROM share_holdings c WHERE c.parent_id = id)")
    private BigDecimal cumulativeCalculatedPrice;

    @Formula("(SELECT SUM(c.historical_price) FROM share_holdings c WHERE c.parent_id = id)")
    private BigDecimal cumulativeHistoricalPrice;

    public void addChild(ShareHolding child) {
        children.add(child);
        child.setParent(this);
    }

    public void removeChild(ShareHolding child) {
        children.remove(child);
        child.setParent(null);
    }

    @Transient
    public boolean hasChildren() {
        return children != null && !children.isEmpty();
    }
}

