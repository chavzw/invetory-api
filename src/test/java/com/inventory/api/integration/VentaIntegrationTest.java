package com.inventory.api.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.inventory.api.dto.request.VentaRequest;
import com.inventory.api.entity.*;
import com.inventory.api.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Ventas - Pruebas de Integración")
class VentaIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private VentaRepository ventaRepository;

    private Producto producto;

    @BeforeEach
    void setUp() {
        ventaRepository.deleteAll();
        productoRepository.deleteAll();

        producto = productoRepository.save(
                Producto.builder()
                        .sku("INT-001")
                        .nombre("Teclado Mecánico")
                        .precio(new BigDecimal("75.00"))
                        .stockActual(5)
                        .build()
        );
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("POST /api/ventas → 201 cuando hay stock suficiente")
    void ventaExitosa_retorna201() throws Exception {
        VentaRequest request = new VentaRequest(List.of(
                new VentaRequest.ItemVentaRequest(producto.getId(), 2)
        ));

        mockMvc.perform(post("/api/ventas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(150.00))
                .andExpect(jsonPath("$.detalles[0].cantidad").value(2))
                .andExpect(jsonPath("$.detalles[0].productoNombre").value("Teclado Mecánico"));

        // Verificar stock actualizado en BD
        Producto actualizado = productoRepository.findById(producto.getId()).orElseThrow();
        assertThat(actualizado.getStockActual()).isEqualTo(3); // 5 - 2
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("POST /api/ventas → 409 cuando stock insuficiente")
    void stockInsuficiente_retorna409() throws Exception {
        // El producto tiene 5 en stock, pedimos 10
        VentaRequest request = new VentaRequest(List.of(
                new VentaRequest.ItemVentaRequest(producto.getId(), 10)
        ));

        mockMvc.perform(post("/api/ventas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("Stock insuficiente")))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("INT-001")));

        // Verificar que el stock NO fue modificado (rollback efectivo)
        Producto sinCambios = productoRepository.findById(producto.getId()).orElseThrow();
        assertThat(sinCambios.getStockActual()).isEqualTo(5);

        // Verificar que NO se creó ninguna venta
        assertThat(ventaRepository.count()).isZero();
    }

    @Test
    @DisplayName("POST /api/ventas sin JWT → 403 Forbidden")
    void sinAutenticacion_retorna403() throws Exception {
        VentaRequest request = new VentaRequest(List.of(
                new VentaRequest.ItemVentaRequest(producto.getId(), 1)
        ));

        mockMvc.perform(post("/api/ventas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }
}
