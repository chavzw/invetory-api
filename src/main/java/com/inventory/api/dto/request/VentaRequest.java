package com.inventory.api.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;

import java.util.List;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
public class VentaRequest {

    @NotEmpty(message = "La venta debe tener al menos un producto")
    @Valid
    private List<ItemVentaRequest> items;

    @Getter @Setter
    @NoArgsConstructor @AllArgsConstructor
    public static class ItemVentaRequest {

        @NotNull(message = "El ID del producto es obligatorio")
        private Long productoId;

        @NotNull
        @Min(value = 1, message = "La cantidad mínima es 1")
        private Integer cantidad;
    }
}
