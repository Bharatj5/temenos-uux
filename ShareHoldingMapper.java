import org.mapstruct.AfterMapping;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.util.Objects;

@Mapper(componentModel = "spring")
public interface ShareHoldingMapper {

    ShareHoldingMapper INSTANCE = Mappers.getMapper(ShareHoldingMapper.class);

    /**
     * Maps a ShareHolding entity to the flat DTO for the read path.
     */
    @Mapping(source = "shareName", target = "share")
    ShareHoldingDto toDto(ShareHolding entity);

    /**
     * Creates a new child ShareHolding entity from a DTO.
     * It uses the @Context parameters, provided by the service, to correctly
     * set the parent and portfolio relationships, and to derive fields like tickerSymbol.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "children", ignore = true)
    @Mapping(target = "originalQuantity", ignore = true)
    @Mapping(target = "portfolio", source = "portfolio")
    @Mapping(target = "parent", source = "parent")
    @Mapping(target = "tickerSymbol", source = "parent.tickerSymbol")
    @Mapping(target = "shareName", source = "parent.shareName")
    ShareHolding createChildFromDto(ShareHoldingDto dto, @Context Portfolio portfolio, @Context ShareHolding parent);

    /**
     * Updates an existing ShareHolding entity from a DTO during the save process.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "portfolio", ignore = true)
    @Mapping(target = "tickerSymbol", ignore = true)
    @Mapping(target = "shareName", ignore = true)
    @Mapping(target = "originalQuantity", ignore = true)
    @Mapping(target = "parent", ignore = true)
    @Mapping(target = "children", ignore = true)
    void updateEntityFromDto(ShareHoldingDto dto, @MappingTarget ShareHolding entity);

    /**
     * This hook handles the complex logic after the initial entity-to-DTO mapping is done.
     */
    @AfterMapping
    default void afterMapping(@MappingTarget ShareHoldingDto dto, ShareHolding entity) {
        boolean isParent = entity.getParent() == null;
        dto.setSplitChild(!isParent);

        if (isParent) {
            dto.setId(entity.getTickerSymbol());
            dto.setOriginalTotal(entity.getOriginalQuantity());

            if (entity.hasChildren()) {
                BigDecimal calcSum = entity.getChildren().stream()
                    .map(ShareHolding::getCalculatedPrice)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                
                BigDecimal histSum = entity.getChildren().stream()
                    .map(ShareHolding::getHistoricalPrice)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

                dto.setCalculatedPrice(calcSum);
                dto.setHistoricalPrice(histSum);
            } else {
                dto.setCalculatedPrice(entity.getCalculatedPrice());
                dto.setHistoricalPrice(entity.getHistoricalPrice());
            }
        } else { // It's a child
            dto.setId(entity.getParent().getTickerSymbol() + "_" + entity.getId());
            dto.setOriginalTotal(entity.getParent().getOriginalQuantity());
        }
    }
}

