import lombok.Data;
import java.math.BigDecimal;

/**
 * A single DTO to represent a row in the frontend table.
 * It can be a parent or a child, distinguished by the isSplitChild flag.
 * This flat structure is ideal for the uwc-flex-table component.
 */
@Data
public class ShareHoldingDto {

    /** e.g., "AAPL" for a parent, "AAPL_1" for a child. */
    private String id;

    /** e.g., "Apple Inc." */
    private String share;

    /** For a parent, this is the remaining quantity. For a child, its own quantity. */
    private BigDecimal quantity;

    /** The original quantity of the parent before any splits. */
    private BigDecimal originalTotal;

    /**
     * For a parent with no children, this is its own price.
     * For a parent with children, this is the SUM of its children's prices.
     * For a child, this is its own editable price.
     */
    private BigDecimal calculatedPrice;

    /**
     * For a parent with no children, this is its own price.
     * For a parent with children, this is the SUM of its children's prices.
     * For a child, this is its own editable price.
     */
    private BigDecimal historicalPrice;

    /** True if this record represents a split-off portion (a child). */
    private boolean isSplitChild;
}

