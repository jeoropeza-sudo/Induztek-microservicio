package com.induztek.equipos.controller;

import com.induztek.equipos.dto.AgregarEquipoVisitaRequest;
import com.induztek.equipos.dto.DatosRecepcion;
import com.induztek.equipos.model.Visita;
import com.induztek.equipos.model.VisitaEquipo;
import com.induztek.equipos.service.ComprobanteService;
import com.induztek.equipos.service.VisitaService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/visitas")
@RequiredArgsConstructor
@Tag(name = "Visitas", description = "Planificación y cierre de visitas técnicas, recepción y comprobantes")
@SecurityRequirement(name = "bearerAuth")
public class VisitaController {

    private final VisitaService service;
    private final ComprobanteService comprobanteService;

    @GetMapping
    @Operation(summary = "Listar visitas", description = "Filtra visitas opcionalmente por instalación, técnico o estado.")
    public List<Visita> listar(
            @RequestParam(required = false) Long instalacion,
            @RequestParam(required = false) Long tecnico,
            @RequestParam(required = false) String estado
    ) {
        return service.listar(instalacion, tecnico, estado);
    }

    @GetMapping("/fecha")
    @Operation(summary = "Listar visitas por fecha", description = "Filtra visitas por un rango de fechas ISO (AAAA-MM-DD).")
    public List<Visita> listarPorFecha(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta
    ) {
        return service.listarPorFecha(desde, hasta);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar visita")
    public Visita obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear visita")
    public Visita crear(@Valid @RequestBody Visita datos) {
        return service.crear(datos);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar visita")
    public Visita actualizar(@PathVariable Long id, @Valid @RequestBody Visita datos) {
        return service.actualizar(id, datos);
    }

    @PostMapping("/{id}/equipos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar equipo a visita")
    public VisitaEquipo agregarEquipo(
            @PathVariable Long id,
            @Valid @RequestBody AgregarEquipoVisitaRequest datos
    ) {
        return service.agregarEquipo(id, datos);
    }

    @GetMapping("/{id}/equipos")
    @Operation(summary = "Listar equipos de visita")
    public List<VisitaEquipo> equipos(@PathVariable Long id) {
        return service.equipos(id);
    }

    @DeleteMapping("/{id}/equipos/{idEquipo}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirar equipo de visita")
    public void retirarEquipo(
            @PathVariable Long id,
            @PathVariable Long idEquipo
    ) {
        service.retirarEquipo(id, idEquipo);
    }

    @PatchMapping("/{id}/equipos/{idEquipo}/estado")
    @Operation(summary = "Cambiar estado del equipo en visita")
    public VisitaEquipo cambiarEstadoEquipo(
            @PathVariable Long id,
            @PathVariable Long idEquipo,
            @RequestParam String estado
    ) {
        return service.cambiarEstadoEquipo(id, idEquipo, estado);
    }

    @PatchMapping("/{id}/cerrar")
    @Operation(summary = "Cerrar visita", description = "Cierra una visita cuando se han completado sus actividades requeridas.")
    public Visita cerrar(@PathVariable Long id) {
        return service.cerrar(id);
    }

    @PostMapping("/{id}/recepcion")
    @Operation(summary = "Registrar recepción de visita")
    public Visita registrarRecepcion(@PathVariable Long id, @Valid @RequestBody DatosRecepcion datos) {
        return service.registrarRecepcion(id, datos);
    }

    @GetMapping("/{id}/comprobante.pdf")
    @Operation(summary = "Descargar comprobante PDF", description = "Genera el comprobante PDF de la visita.")
    public ResponseEntity<byte[]> comprobante(@PathVariable Long id) {
        byte[] pdf = comprobanteService.generar(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=visita-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PatchMapping("/{id}/registrar")
    @Operation(summary = "Registrar visita", description = "Marca la visita como registrada en terreno.")
    public Visita registrar(@PathVariable Long id) {
        return service.registrar(id);
    }
}
