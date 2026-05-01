package com.inventory.api.service.impl;

import com.inventory.api.dto.request.ProductoRequest;
import com.inventory.api.dto.response.ProductoResponse;
import com.inventory.api.entity.*;
import com.inventory.api.exception.*;
import com.inventory.api.repository.*;
import com.inventory.api.service.ProductoService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class ProductoServiceImpl implements ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<ProductoResponse> listar(String nombre, BigDecimal precioMin, BigDecimal precioMax,
                                          Long categoriaId, Pageable pageable) {
        return productoRepository
                .findAll(ProductoSpecification.filtrar(nombre, precioMin, precioMax, categoriaId), pageable)
                .map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductoResponse buscarPorId(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Override
    @Transactional
    public ProductoResponse crear(ProductoRequest request) {
        if (productoRepository.existsBySku(request.getSku())) {
            throw new IllegalArgumentException("Ya existe un producto con SKU: " + request.getSku());
        }
        Producto producto = toEntity(request);
        return toResponse(productoRepository.save(producto));
    }

    @Override
    @Transactional
    public ProductoResponse actualizar(Long id, ProductoRequest request) {
        Producto producto = findOrThrow(id);

        // Verificar SKU único si cambió
        if (!producto.getSku().equals(request.getSku()) &&
                productoRepository.existsBySku(request.getSku())) {
            throw new IllegalArgumentException("Ya existe un producto con SKU: " + request.getSku());
        }

        producto.setSku(request.getSku());
        producto.setNombre(request.getNombre());
        producto.setPrecio(request.getPrecio());
        producto.setStockActual(request.getStockActual());

        if (request.getCategoriaId() != null) {
            Categoria categoria = categoriaRepository.findById(request.getCategoriaId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Categoría no encontrada con id: " + request.getCategoriaId()));
            producto.setCategoria(categoria);
        }

        return toResponse(productoRepository.save(producto));
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        Producto producto = findOrThrow(id);
        productoRepository.delete(producto);
    }

    private Producto findOrThrow(Long id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con id: " + id));
    }

    private Producto toEntity(ProductoRequest request) {
        Categoria categoria = null;
        if (request.getCategoriaId() != null) {
            categoria = categoriaRepository.findById(request.getCategoriaId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Categoría no encontrada con id: " + request.getCategoriaId()));
        }
        return Producto.builder()
                .sku(request.getSku())
                .nombre(request.getNombre())
                .precio(request.getPrecio())
                .stockActual(request.getStockActual())
                .categoria(categoria)
                .build();
    }

    private ProductoResponse toResponse(Producto p) {
        return ProductoResponse.builder()
                .id(p.getId())
                .sku(p.getSku())
                .nombre(p.getNombre())
                .precio(p.getPrecio())
                .stockActual(p.getStockActual())
                .categoriaId(p.getCategoria() != null ? p.getCategoria().getId() : null)
                .categoriaNombre(p.getCategoria() != null ? p.getCategoria().getNombre() : null)
                .version(p.getVersion())
                .build();
    }
}
