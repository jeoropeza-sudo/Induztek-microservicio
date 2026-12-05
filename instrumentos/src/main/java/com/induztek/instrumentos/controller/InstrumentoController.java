package com.induztek.instrumentos.controller;

import com.induztek.instrumentos.dto.VigenciaResponse;
import com.induztek.instrumentos.model.Calibracion;
import com.induztek.instrumentos.model.Instrumento;
import com.induztek.instrumentos.service.InstrumentoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/instrumentos")
@RequiredArgsConstructor
@Tag(name = "Instrumentos", description = "Inventario de instrumentos y vigencia de calibraciones")
@SecurityRequirement(name = "bearerAuth")
public class InstrumentoController {

    private final InstrumentoService service;

    @GetMapping
    @Operation(summary = "Listar instrumentos", description = "Filtra instrumentos opcionalmente por tipo de prueba y estado.")
    public List<Instrumento> listar(
            @RequestParam(required = false) String tipoPrueba,
            @RequestParam(required = false) Boolean activo
    ) {
        return service.listar(tipoPrueba, activo);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar instrumento", description = "Obtiene un instrumento por su identificador.")
    public Instrumento obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear instrumento", description = "Registra un instrumento inicialmente bloqueado hasta contar con calibración vigente.")
    public Instrumento crear(@Valid @RequestBody Instrumento datos) {
        return service.crear(datos);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar instrumento", description = "Actualiza los datos de un instrumento existente.")
    public Instrumento actualizar(@PathVariable Long id, @Valid @RequestBody Instrumento datos) {
        return service.actualizar(id, datos);
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Cambiar estado de instrumento", description = "Activa o desactiva un instrumento; la activación requiere calibración vigente.")
    public Instrumento cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return service.cambiarEstado(id, activo);
    }

    @PostMapping("/{id}/calibraciones")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar calibración", description = "Registra las fechas y el certificado de calibración del instrumento.")
    public Calibracion registrarCalibracion(
            @PathVariable Long id,
            @Valid @RequestBody Calibracion datos
    ) {
        return service.registrarCalibracion(id, datos);
    }

    @GetMapping("/{id}/calibraciones")
    @Operation(summary = "Listar calibraciones", description = "Devuelve el historial de calibraciones del instrumento.")
    public List<Calibracion> listarCalibraciones(@PathVariable Long id) {
        return service.listarCalibraciones(id);
    }

    @GetMapping("/{id}/vigencia")
    @Operation(summary = "Consultar vigencia", description = "Evalúa la calibración vigente para la fecha indicada o para hoy.")
    public VigenciaResponse vigencia(
            @PathVariable Long id,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha
    ) {
        return service.vigencia(id, fecha);
    }
}
