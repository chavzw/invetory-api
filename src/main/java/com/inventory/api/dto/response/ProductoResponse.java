package com.inventory.api.dto.response;

import lombok.*;

import java.math.BigDecimal;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ProductoResponse {
    private Long id;
    private String sku;
    private String nombre;
    private BigDecimal precio;
    private Integer stockActual;
    private Long categoriaId;
    private String categoriaNombre;
    private Long version;
}
