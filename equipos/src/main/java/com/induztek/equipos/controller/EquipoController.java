package com.induztek.equipos.controller;

import com.induztek.equipos.dto.UbicacionRequest;
import com.induztek.equipos.model.Equipo;
import com.induztek.equipos.model.HistorialCambio;
import com.induztek.equipos.service.EquipoService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/equipos")
@RequiredArgsConstructor
@Tag(name = "Equipos", description = "Inventario, ubicación e historial de equipos")
@SecurityRequirement(name = "bearerAuth")
public class EquipoController {

    private final EquipoService service;

    @GetMapping
    @Operation(summary = "Listar equipos", description = "Lista los equipos visibles para el usuario autenticado.")
    public ResponseEntity<List<Equipo>> listarTodos() {
        return ResponseEntity.ok(service.listarTodos());
    }

    @GetMapping("/cliente/{idCliente}")
    @Operation(summary = "Listar equipos por cliente")
    public ResponseEntity<List<Equipo>> listarPorCliente(@PathVariable Long idCliente) {
        return ResponseEntity.ok(service.listarPorCliente(idCliente));
    }

    @GetMapping("/instalacion/{idInstalacion}")
    @Operation(summary = "Listar equipos por instalación")
    public ResponseEntity<List<Equipo>> listarPorInstalacion(@PathVariable Long idInstalacion) {
        return ResponseEntity.ok(service.listarPorInstalacion(idInstalacion));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar equipo", description = "Obtiene un equipo por identificador o responde 404 si no existe.")
    public ResponseEntity<Equipo> obtenerPorId(@PathVariable Long id) {
        return service.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/historial")
    @Operation(summary = "Consultar historial del equipo")
    public ResponseEntity<List<HistorialCambio>> historial(@PathVariable Long id) {
        return ResponseEntity.ok(service.historial(id));
    }

    @GetMapping("/tecnico/{idTecnico}")
    @Operation(summary = "Listar equipos por técnico")
    public ResponseEntity<List<Equipo>> listarPorTecnico(@PathVariable Long idTecnico) {
        return ResponseEntity.ok(service.listarPorTecnico(idTecnico));
    }

    @PostMapping
    @Operation(summary = "Crear equipo", description = "Registra un equipo y devuelve conflicto si su código o TAG ya existe.")
    public ResponseEntity<?> crear(@Valid @RequestBody Equipo equipo) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(service.guardar(equipo));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar equipo", description = "Actualiza un equipo existente.")
    public ResponseEntity<Equipo> actualizar(@PathVariable Long id, @Valid @RequestBody Equipo datos) {
        return service.actualizar(id, datos)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/ubicacion")
    @Operation(summary = "Actualizar ubicación", description = "Modifica la dirección y coordenadas del equipo.")
    public ResponseEntity<Equipo> actualizarUbicacion(@PathVariable Long id, @RequestBody UbicacionRequest req) {
        return service.actualizarUbicacion(id, req)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar equipo", description = "Elimina el equipo y registra el cambio en su historial.")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        if (!service.eliminar(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }
}