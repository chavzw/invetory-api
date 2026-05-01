package com.inventory.api.service.impl;

import com.inventory.api.dto.request.VentaRequest;
import com.inventory.api.dto.response.VentaResponse;
import com.inventory.api.entity.*;
import com.inventory.api.exception.*;
import com.inventory.api.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class VentaService {

    private final VentaRepository ventaRepository;
    private final ProductoRepository productoRepository;

    /**
     * Proceso de venta con:
     * - Validación de stock suficiente (falla atómica / rollback)
     * - Optimistic Locking mediante @Version en Producto
     *   Si dos hilos leen el mismo registro simultáneamente y ambos intentan
     *   decrementar el stock, el segundo recibirá OptimisticLockException
     *   porque el campo 'version' ya fue incrementado por el primero.
     *   Esto garantiza que el stock nunca quede en negativo.
     */
    @Transactional
    public VentaResponse procesarVenta(VentaRequest request) {
        List<DetalleVenta> detalles = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        // 1. Cargar y validar todos los productos ANTES de modificar ninguno
        //    Esto garantiza atomicidad: si alguno falla, no se modifica nada.
        Map<Long, Producto> productosMap = new LinkedHashMap<>();
        for (VentaRequest.ItemVentaRequest item : request.getItems()) {
            Producto producto = productoRepository.findById(item.getProductoId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Producto no encontrado con id: " + item.getProductoId()));

            if (producto.getStockActual() < item.getCantidad()) {
                throw new StockInsuficienteException(
                        producto.getSku(),
                        producto.getStockActual(),
                        item.getCantidad());
            }
            productosMap.put(item.getProductoId(), producto);
        }

        // 2. Crear cabecera de venta
        Venta venta = Venta.builder()
                .fechaVenta(LocalDateTime.now())
                .total(BigDecimal.ZERO)
                .build();

        // 3. Procesar cada ítem: descontar stock y crear detalle
        for (VentaRequest.ItemVentaRequest item : request.getItems()) {
            Producto producto = productosMap.get(item.getProductoId());

            // Optimistic Locking actúa aquí: JPA generará
            // UPDATE productos SET stock_actual=?, version=version+1
            // WHERE id=? AND version=?
            // Si version no coincide → OptimisticLockException → Rollback automático
            producto.setStockActual(producto.getStockActual() - item.getCantidad());

            BigDecimal subtotal = producto.getPrecio()
                    .multiply(BigDecimal.valueOf(item.getCantidad()));
            total = total.add(subtotal);

            DetalleVenta detalle = DetalleVenta.builder()
                    .venta(venta)
                    .producto(producto)
                    .cantidad(item.getCantidad())
                    .precioUnitario(producto.getPrecio())
                    .build();

            detalles.add(detalle);
        }

        venta.setTotal(total);
        venta.getDetalles().addAll(detalles);

        Venta ventaGuardada = ventaRepository.save(venta);
        return toResponse(ventaGuardada);
    }

    private VentaResponse toResponse(Venta venta) {
        List<VentaResponse.DetalleVentaResponse> detallesDto = venta.getDetalles().stream()
                .map(d -> VentaResponse.DetalleVentaResponse.builder()
                        .productoId(d.getProducto().getId())
                        .productoNombre(d.getProducto().getNombre())
                        .cantidad(d.getCantidad())
                        .precioUnitario(d.getPrecioUnitario())
                        .subtotal(d.getPrecioUnitario().multiply(BigDecimal.valueOf(d.getCantidad())))
                        .build())
                .toList();

        return VentaResponse.builder()
                .id(venta.getId())
                .fechaVenta(venta.getFechaVenta())
                .total(venta.getTotal())
                .detalles(detallesDto)
                .build();
    }
}
