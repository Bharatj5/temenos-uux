import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import jakarta.persistence.EntityNotFoundException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShareHoldingService {

    private final ShareHoldingRepository shareHoldingRepository;
    private final PortfolioRepository portfolioRepository; // Assuming a PortfolioRepository exists

    /**
     * Fetches holdings for a portfolio and flattens the parent-child structure
     * into a single list of DTOs suitable for the frontend.
     */
    @Transactional(readOnly = true)
    public List<ShareHoldingDto> getHoldingsForFrontend(Long portfolioId) {
        List<ShareHolding> parents = shareHoldingRepository.findAllParentsWithChildrenByPortfolioId(portfolioId);
        List<ShareHoldingDto> dtos = new ArrayList<>();

        for (ShareHolding parent : parents) {
            // Add the parent DTO
            dtos.add(mapEntityToDto(parent, true));
            // Add DTOs for all its children
            for (ShareHolding child : parent.getChildren()) {
                dtos.add(mapEntityToDto(child, false));
            }
        }
        return dtos;
    }

    /**
     * Receives a flat list of DTOs from the frontend and reconciles the changes
     * with the hierarchical database entities in a single transaction.
     */
    @Transactional
    public void saveHoldingsFromFrontend(Long portfolioId, List<ShareHoldingDto> dtoList) {
        Portfolio portfolio = portfolioRepository.findById(portfolioId)
                .orElseThrow(() -> new EntityNotFoundException("Portfolio not found with id: " + portfolioId));

        Map<String, ShareHoldingDto> dtoMap = dtoList.stream()
                .collect(Collectors.toMap(ShareHoldingDto::getId, Function.identity()));

        List<ShareHolding> parentsInDb = shareHoldingRepository.findAllParentsWithChildrenByPortfolioId(portfolioId);

        for (ShareHolding parent : parentsInDb) {
            // Update parent's remaining quantity from its DTO
            ShareHoldingDto parentDto = dtoMap.get(parent.getTickerSymbol());
            if (parentDto != null) {
                parent.setQuantity(parentDto.getQuantity());
            }

            Map<Long, ShareHolding> existingChildrenMap = parent.getChildren().stream()
                    .collect(Collectors.toMap(ShareHolding::getId, Function.identity()));

            // Get all DTOs that are children of the current parent
            List<ShareHoldingDto> childDtosForParent = dtoList.stream()
                    .filter(dto -> dto.isSplitChild() && dto.getId().startsWith(parent.getTickerSymbol() + "_"))
                    .toList();

            for (ShareHoldingDto childDto : childDtosForParent) {
                Long childId = extractId(childDto.getId());
                ShareHolding existingChild = existingChildrenMap.get(childId);

                if (existingChild != null) { // This is an existing child, update it
                    updateEntityFromDto(existingChild, childDto);
                    existingChildrenMap.remove(childId); // Mark as processed
                } else { // This is a new child, create it
                    ShareHolding newChild = new ShareHolding();
                    updateEntityFromDto(newChild, childDto);
                    newChild.setTickerSymbol(parent.getTickerSymbol());
                    newChild.setShareName(parent.getShareName());
                    newChild.setPortfolio(portfolio); // Link to the portfolio
                    parent.addChild(newChild); // Link to the parent
                }
            }

            // Any children left in existingChildrenMap were deleted in the UI
            existingChildrenMap.values().forEach(parent::removeChild);

            // Update parent's own prices ONLY if it no longer has children
            if (parent.getChildren().isEmpty() && parentDto != null) {
                parent.setCalculatedPrice(parentDto.getCalculatedPrice());
                parent.setHistoricalPrice(parentDto.getHistoricalPrice());
            } else if (!parent.getChildren().isEmpty()) {
                // With children, prices are aggregations, so clear direct values
                parent.setCalculatedPrice(null);
                parent.setHistoricalPrice(null);
            }
        }
        // Saving the portfolio will cascade all changes to its holdings
        // due to the relationships and cascade settings in the entities.
        portfolioRepository.save(portfolio);
    }

    private ShareHoldingDto mapEntityToDto(ShareHolding entity, boolean isParent) {
        ShareHoldingDto dto = new ShareHoldingDto();
        dto.setShare(entity.getShareName());
        dto.setQuantity(entity.getQuantity());
        dto.setSplitChild(!isParent);

        if (isParent) {
            dto.setId(entity.getTickerSymbol());
            dto.setOriginalTotal(entity.getOriginalQuantity());
            // Use the calculated formula fields for cumulative prices if children exist
            if (entity.hasChildren()) {
                dto.setCalculatedPrice(entity.getCumulativeCalculatedPrice());
                dto.setHistoricalPrice(entity.getCumulativeHistoricalPrice());
            } else {
                dto.setCalculatedPrice(entity.getCalculatedPrice());
                dto.setHistoricalPrice(entity.getHistoricalPrice());
            }
        } else {
            dto.setId(entity.getParent().getTickerSymbol() + "_" + entity.getId());
            dto.setOriginalTotal(entity.getParent().getOriginalQuantity());
            dto.setCalculatedPrice(entity.getCalculatedPrice());
            dto.setHistoricalPrice(entity.getHistoricalPrice());
        }
        return dto;
    }

    private void updateEntityFromDto(ShareHolding entity, ShareHoldingDto dto) {
        entity.setQuantity(dto.getQuantity());
        entity.setCalculatedPrice(dto.getCalculatedPrice());
        entity.setHistoricalPrice(dto.getHistoricalPrice());
    }

    private Long extractId(String dtoId) {
        try {
            return Long.parseLong(dtoId.substring(dtoId.lastIndexOf('_') + 1));
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
            return null; // Should not happen for valid child IDs
        }
    }
}

