package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.data.domain.Page;

@Schema(description = "Contenedor genérico de resultados paginados.")
public record PageResponse<T>(
		@Schema(description = "Elementos pertenecientes a la página solicitada.")
		List<T> items,
		@Schema(description = "Número de página actual (comienza en 0).", example = "0")
		int page,
		@Schema(description = "Cantidad máxima de elementos solicitados por página.", example = "20")
		int size,
		@Schema(description = "Total global de registros que coinciden con la búsqueda.", example = "42")
		long totalItems,
		@Schema(description = "Cantidad total de páginas disponibles.", example = "3")
		int totalPages
) {
	public static <T> PageResponse<T> from(Page<T> pageData) {
		return new PageResponse<>(
				pageData.getContent(),
				pageData.getNumber(),
				pageData.getSize(),
				pageData.getTotalElements(),
				pageData.getTotalPages()
		);
	}
}
