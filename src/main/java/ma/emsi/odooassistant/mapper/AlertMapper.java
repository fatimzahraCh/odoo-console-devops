package ma.emsi.odooassistant.mapper;

import java.util.List;

import org.mapstruct.Mapper;

import ma.emsi.odooassistant.dto.alert.AlertDto;
import ma.emsi.odooassistant.entity.AlertEntity;

@Mapper(componentModel = "spring")
public interface AlertMapper {

    AlertDto toDto(AlertEntity entity);

    List<AlertDto> toDtoList(List<AlertEntity> entities);
}
