package com.induztek.empresas.controller;

import com.induztek.empresas.dto.DatosEmpresa;
import com.induztek.empresas.model.Empresa;
import com.induztek.empresas.service.EmpresaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/empresas")
@RequiredArgsConstructor
@Tag(name = "Empresas", description = "Consulta y administración de empresas cliente")
@SecurityRequirement(name = "bearerAuth")
public class EmpresaController {

    private final EmpresaService empresaService;

    @GetMapping
    @Operation(summary = "Listar empresas", description = "Lista las empresas visibles para el usuario autenticado.")
    public List<Empresa> listar(
            @RequestAttribute(value = "actorId", required = false) Long actorId,
            @RequestAttribute("actorRoleId") Long actorRoleId
    ) {
        return empresaService.listar(actorId, actorRoleId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar empresa", description = "Obtiene una empresa por su identificador.")
    public Empresa obtener(
            @PathVariable Long id,
            @RequestAttribute(value = "actorId", required = false) Long actorId,
            @RequestAttribute("actorRoleId") Long actorRoleId
    ) {
        return empresaService.obtener(id, actorId, actorRoleId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear empresa", description = "Crea una empresa validando sus datos de contacto y RUT.")
    public Empresa crear(@RequestBody DatosEmpresa datos) {
        return empresaService.crear(datos);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar empresa", description = "Actualiza los datos de una empresa existente.")
    public Empresa actualizar(@PathVariable Long id, @RequestBody DatosEmpresa datos) {
        return empresaService.actualizar(id, datos);
    }
}