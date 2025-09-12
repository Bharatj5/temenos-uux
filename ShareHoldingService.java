import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import jakarta.persistence.EntityNotFoundException;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShareHoldingService {

    private final ShareHoldingRepository shareHoldingRepository;
    private final PortfolioRepository portfolioRepository; // Assuming this exists
    private final ShareHoldingMapper shareHoldingMapper;

    /**
     * Reconciles the full state of a portfolio's holdings sent from the UI with the database.
     * The @Transactional annotation is crucial. It ensures that the entire process—reading the
     * current state, making changes, and saving—happens as a single, atomic operation.
     * This prevents stale data issues, as no other transaction can interfere between the read and the write.
     */
    @Transactional
    public void saveHoldingsFromFrontend(Long portfolioId, List<ShareHoldingDto> dtoListFromUi) {
        // 1. FETCH THE CURRENT DATABASE STATE
        List<ShareHolding> parentsInDb = shareHoldingRepository.findAllParentsWithChildrenByPortfolioId(portfolioId);
        Portfolio portfolio = portfolioRepository.findById(portfolioId)
                .orElseThrow(() -> new EntityNotFoundException("Portfolio not found with id: " + portfolioId));

        // 2. PREPARE FOR RECONCILIATION
        Map<String, ShareHoldingDto> dtoMap = dtoListFromUi.stream()
                .collect(Collectors.toMap(ShareHoldingDto::getId, Function.identity()));

        // 3. RECONCILE THE STATES (Update, Delete, Create)
        for (ShareHolding parent : parentsInDb) {
            ShareHoldingDto parentDto = dtoMap.get(parent.getTickerSymbol());

            Map<Long, ShareHolding> existingChildrenMap = parent.getChildren().stream()
                    .collect(Collectors.toMap(ShareHolding::getId, Function.identity()));

            List<ShareHoldingDto> childDtosForParent = dtoListFromUi.stream()
                    .filter(dto -> dto.isSplitChild() && dto.getId().startsWith(parent.getTickerSymbol() + "_"))
                    .toList();

            for (ShareHoldingDto childDto : childDtosForParent) {
                Long childId = extractId(childDto.getId());
                ShareHolding existingChild = (childId != null) ? existingChildrenMap.get(childId) : null;

                if (existingChild != null) {
                    // A. UPDATE: Use the mapper to update properties.
                    shareHoldingMapper.updateEntityFromDto(childDto, existingChild);
                    existingChildrenMap.remove(childId);
                } else {
                    // B. CREATE: Delegate creation and mapping to the mapper.
                    // The service provides the necessary context (portfolio, parent).
                    ShareHolding newChild = shareHoldingMapper.createChildFromDto(childDto, portfolio, parent);
                    parent.addChild(newChild); // Add to parent's collection for cascading save.
                }
            }

            // C. DELETE: Children not present in the UI payload are removed.
            existingChildrenMap.values().forEach(parent::removeChild);

            // Finally, update the parent's own editable fields
            if (parent.getChildren().isEmpty() && parentDto != null) {
                parent.setQuantity(parentDto.getQuantity());
                parent.setCalculatedPrice(parentDto.getCalculatedPrice());
                parent.setHistoricalPrice(parentDto.getHistoricalPrice());
            } else if (parentDto != null) {
                 parent.setQuantity(parentDto.getQuantity());
                 parent.setCalculatedPrice(null);
                 parent.setHistoricalPrice(null);
            }
        }

        // 4. COMMIT THE TRANSACTION
        portfolioRepository.save(portfolio);
    }

    private Long extractId(String dtoId) {
        try {
            return Long.parseLong(dtoId.substring(dtoId.lastIndexOf('_') + 1));
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
            return null;
        }
    }
}

