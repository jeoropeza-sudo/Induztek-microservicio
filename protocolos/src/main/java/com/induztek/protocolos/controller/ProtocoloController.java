package com.induztek.protocolos.controller;

import com.induztek.protocolos.dto.ProtocoloDetalleResponse;
import com.induztek.protocolos.dto.CrearProtocoloRequest;
import com.induztek.protocolos.dto.ActualizarEstadoRequest;
import com.induztek.protocolos.model.Medicion;
import com.induztek.protocolos.model.Protocolo;
import com.induztek.protocolos.service.ProtocoloService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/protocolos")
@RequiredArgsConstructor
@Tag(name = "Protocolos", description = "Registro, consulta, revisión y formalización de protocolos de prueba")
@SecurityRequirement(name = "bearerAuth")
public class ProtocoloController {

    private final ProtocoloService service;

    @GetMapping
    @Operation(summary = "Listar protocolos", description = "Lista los protocolos visibles para el usuario autenticado.")
    public ResponseEntity<List<ProtocoloDetalleResponse>> listarTodos() {
        return ResponseEntity.ok(service.listarTodos());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar protocolo", description = "Obtiene un protocolo por identificador o responde 404 si no existe.")
    public ResponseEntity<ProtocoloDetalleResponse> obtenerPorId(@PathVariable Long id) {
        return service.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/equipo/{idEquipo}")
    @Operation(summary = "Listar protocolos por equipo")
    public ResponseEntity<List<ProtocoloDetalleResponse>> listarPorEquipo(@PathVariable Long idEquipo) {
        return ResponseEntity.ok(service.listarPorEquipo(idEquipo));
    }

    @GetMapping("/cliente/{idCliente}")
    @Operation(summary = "Listar protocolos por cliente", description = "Lista protocolos asociados a los equipos del cliente.")
    public ResponseEntity<List<ProtocoloDetalleResponse>> listarPorCliente(@PathVariable Long idCliente) {
        return ResponseEntity.ok(service.listarPorCliente(idCliente));
    }

    @GetMapping("/visita/{idVisita}")
    @Operation(summary = "Listar protocolos por visita")
    public ResponseEntity<List<ProtocoloDetalleResponse>> listarPorVisita(@PathVariable Long idVisita) {
        return ResponseEntity.ok(service.listarPorVisita(idVisita));
    }

    @GetMapping("/{id}/mediciones")
    @Operation(summary = "Listar mediciones", description = "Devuelve las mediciones de un protocolo.")
    public ResponseEntity<List<Medicion>> listarMediciones(@PathVariable Long id) {
        return ResponseEntity.ok(service.listarMediciones(id));
    }

    @PostMapping
    @Operation(summary = "Crear protocolo", description = "Registra un protocolo de prueba.")
    public ResponseEntity<Protocolo> crear(@Valid @RequestBody Protocolo protocolo) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.guardar(protocolo));
    }

    @PostMapping("/con-mediciones")
    @Operation(summary = "Crear protocolo con mediciones", description = "Registra un protocolo y sus mediciones en una operación.")
    public ResponseEntity<Protocolo> crearConMediciones(
            @Valid @RequestBody CrearProtocoloRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.guardarConMediciones(request));
    }

    @PatchMapping("/{id}/formalizar")
    @Operation(summary = "Formalizar protocolo", description = "Valida las mediciones y formaliza el protocolo.")
    public ResponseEntity<Protocolo> formalizar(@PathVariable Long id) {
        return service.formalizar(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Cambiar estado del protocolo", description = "Aplica una transición de revisión e incluye motivo cuando corresponde.")
    public ResponseEntity<Protocolo> cambiarEstado(
            @PathVariable Long id,
            @RequestBody ActualizarEstadoRequest request
    ) {
        return ResponseEntity.ok(service.cambiarEstado(id, request.estado(), request.motivo()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar protocolo", description = "Elimina el protocolo y sus mediciones asociadas.")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        if (!service.eliminar(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }
}