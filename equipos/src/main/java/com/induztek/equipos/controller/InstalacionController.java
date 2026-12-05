package com.induztek.equipos.controller;

import com.induztek.equipos.model.Instalacion;
import com.induztek.equipos.model.HistorialCambio;
import com.induztek.equipos.service.InstalacionService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/instalaciones")
@RequiredArgsConstructor
@Tag(name = "Instalaciones", description = "Administración de instalaciones y acceso por empresa, cliente o técnico")
@SecurityRequirement(name = "bearerAuth")
public class InstalacionController {

    private final InstalacionService service;

    @GetMapping
    @Operation(summary = "Listar instalaciones")
    public List<Instalacion> listar() {
        return service.listarTodas();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar instalación")
    public Instalacion obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @GetMapping("/{id}/historial")
    @Operation(summary = "Consultar historial de instalación")
    public List<HistorialCambio> historial(@PathVariable Long id) {
        return service.historial(id);
    }

    @GetMapping("/empresa/{idEmpresa}")
    @Operation(summary = "Listar instalaciones por empresa")
    public List<Instalacion> listarPorEmpresa(@PathVariable Long idEmpresa) {
        return service.listarPorEmpresa(idEmpresa);
    }

    @GetMapping("/cliente/{idCliente}")
    @Operation(summary = "Listar instalaciones por cliente")
    public List<Instalacion> listarPorCliente(@PathVariable Long idCliente) {
        return service.listarPorCliente(idCliente);
    }

    @GetMapping("/tecnico/{idTecnico}")
    @Operation(summary = "Listar instalaciones por técnico")
    public List<Instalacion> listarPorTecnico(@PathVariable Long idTecnico) {
        return service.instalacionesDeTecnico(idTecnico);
    }

    @PostMapping
    @Operation(summary = "Crear instalación")
    public ResponseEntity<Instalacion> crear(@Valid @RequestBody Instalacion datos) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crear(datos));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar instalación")
    public Instalacion actualizar(@PathVariable Long id, @Valid @RequestBody Instalacion datos) {
        return service.actualizar(id, datos);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desactivar instalación", description = "Desactiva la instalación sin eliminar su historial.")
    public void desactivar(@PathVariable Long id) {
        service.desactivar(id);
    }
}
