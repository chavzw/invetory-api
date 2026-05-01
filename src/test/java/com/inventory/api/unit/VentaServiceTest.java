package com.inventory.api.unit;

import com.inventory.api.dto.request.VentaRequest;
import com.inventory.api.dto.response.VentaResponse;
import com.inventory.api.entity.*;
import com.inventory.api.exception.*;
import com.inventory.api.repository.*;
import com.inventory.api.service.impl.VentaService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("VentaService - Pruebas Unitarias")
class VentaServiceTest {

    @Mock
    private VentaRepository ventaRepository;

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private VentaService ventaService;

    private Producto productoDisponible;

    @BeforeEach
    void setUp() {
        productoDisponible = Producto.builder()
                .id(1L)
                .sku("PROD-001")
                .nombre("Laptop Dell")
                .precio(new BigDecimal("999.99"))
                .stockActual(10)
                .version(0L)
                .build();
    }

    @Test
    @DisplayName("Venta exitosa: descuenta stock y retorna VentaResponse con total correcto")
    void ventaExitosa() {
        // Arrange
        VentaRequest request = new VentaRequest(List.of(
                new VentaRequest.ItemVentaRequest(1L, 3)
        ));

        when(productoRepository.findById(1L)).thenReturn(Optional.of(productoDisponible));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> {
            Venta v = inv.getArgument(0);
            v.setId(100L);
            return v;
        });

        // Act
        VentaResponse response = ventaService.procesarVenta(request);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getTotal()).isEqualByComparingTo("2999.97"); // 999.99 * 3
        assertThat(response.getDetalles()).hasSize(1);
        assertThat(response.getDetalles().get(0).getCantidad()).isEqualTo(3);

        // Verificar que el stock se descontó
        assertThat(productoDisponible.getStockActual()).isEqualTo(7); // 10 - 3

        verify(ventaRepository, times(1)).save(any(Venta.class));
    }

    @Test
    @DisplayName("Stock insuficiente: lanza StockInsuficienteException y no guarda venta")
    void stockInsuficiente_lanzaExcepcion() {
        // Arrange: solo hay 2 en stock, se piden 5
        productoDisponible.setStockActual(2);
        VentaRequest request = new VentaRequest(List.of(
                new VentaRequest.ItemVentaRequest(1L, 5)
        ));

        when(productoRepository.findById(1L)).thenReturn(Optional.of(productoDisponible));

        // Act & Assert
        assertThatThrownBy(() -> ventaService.procesarVenta(request))
                .isInstanceOf(StockInsuficienteException.class)
                .hasMessageContaining("PROD-001")
                .hasMessageContaining("disponible=2")
                .hasMessageContaining("solicitado=5");

        // Verificar que NO se guardó la venta (rollback)
        verify(ventaRepository, never()).save(any());

        // Verificar que el stock NO fue modificado
        assertThat(productoDisponible.getStockActual()).isEqualTo(2);
    }

    @Test
    @DisplayName("Producto no encontrado: lanza ResourceNotFoundException")
    void productoNoExiste_lanzaExcepcion() {
        VentaRequest request = new VentaRequest(List.of(
                new VentaRequest.ItemVentaRequest(999L, 1)
        ));

        when(productoRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ventaService.procesarVenta(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    @DisplayName("Venta con múltiples productos: falla atómica si uno sin stock")
    void ventaMultipleProductos_fallaAtomica() {
        Producto prod2 = Producto.builder()
                .id(2L).sku("PROD-002").nombre("Mouse")
                .precio(new BigDecimal("25.00")).stockActual(1).version(0L).build();

        // Item 1: OK (10 disponibles, pide 2)
        // Item 2: FALLA (1 disponible, pide 3) — debe hacer rollback de todo
        VentaRequest request = new VentaRequest(List.of(
                new VentaRequest.ItemVentaRequest(1L, 2),
                new VentaRequest.ItemVentaRequest(2L, 3)
        ));

        when(productoRepository.findById(1L)).thenReturn(Optional.of(productoDisponible));
        when(productoRepository.findById(2L)).thenReturn(Optional.of(prod2));

        assertThatThrownBy(() -> ventaService.procesarVenta(request))
                .isInstanceOf(StockInsuficienteException.class)
                .hasMessageContaining("PROD-002");

        verify(ventaRepository, never()).save(any());
    }
}
