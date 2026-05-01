package com.inventory.api.controller;

import com.inventory.api.dto.request.VentaRequest;
import com.inventory.api.dto.response.VentaResponse;
import com.inventory.api.service.impl.VentaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
@Tag(name = "Ventas", description = "Proceso de venta con control de stock y concurrencia")
public class VentaController {

    private final VentaService ventaService;

    @PostMapping
    @Operation(
        summary = "Registrar venta",
        description = "Procesa la venta de forma atómica. Si algún producto no tiene stock suficiente, toda la venta falla (Rollback). Implementa Optimistic Locking para evitar race conditions.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<VentaResponse> registrarVenta(@Valid @RequestBody VentaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ventaService.procesarVenta(request));
    }
}
