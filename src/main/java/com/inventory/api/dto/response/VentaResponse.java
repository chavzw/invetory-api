package com.inventory.api.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class VentaResponse {
    private Long id;
    private LocalDateTime fechaVenta;
    private BigDecimal total;
    private List<DetalleVentaResponse> detalles;

    @Getter @Setter
    @NoArgsConstructor @AllArgsConstructor
    @Builder
    public static class DetalleVentaResponse {
        private Long productoId;
        private String productoNombre;
        private Integer cantidad;
        private BigDecimal precioUnitario;
        private BigDecimal subtotal;
    }
}
