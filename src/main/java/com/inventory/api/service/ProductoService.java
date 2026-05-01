package com.inventory.api.service;

import com.inventory.api.dto.request.ProductoRequest;
import com.inventory.api.dto.response.ProductoResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

public interface ProductoService {

    Page<ProductoResponse> listar(String nombre, BigDecimal precioMin, BigDecimal precioMax,
                                   Long categoriaId, Pageable pageable);

    ProductoResponse buscarPorId(Long id);

    ProductoResponse crear(ProductoRequest request);

    ProductoResponse actualizar(Long id, ProductoRequest request);

    void eliminar(Long id);
}
