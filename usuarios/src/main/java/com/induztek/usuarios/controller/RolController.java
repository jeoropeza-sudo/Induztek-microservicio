package com.induztek.usuarios.controller;

import com.induztek.usuarios.model.Rol;
import com.induztek.usuarios.repository.RolRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/roles")
@RequiredArgsConstructor
@Tag(name = "Roles", description = "Consulta de roles disponibles en el sistema")
@SecurityRequirement(name = "bearerAuth")
public class RolController {

    private final RolRepository repository;

    @GetMapping
    @Operation(summary = "Listar roles", description = "Devuelve todos los roles disponibles.")
    public List<Rol> listar() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar rol por identificador")
    public Rol obtener(@PathVariable Long id) {
        return repository.findById(id).orElseThrow();
    }

    @GetMapping("/codigo/{codigo}")
    @Operation(summary = "Consultar rol por código", description = "Busca el rol usando su código, sin distinguir mayúsculas.")
    public Rol porCodigo(@PathVariable String codigo) {
        return repository.findByCodigo(codigo.trim().toUpperCase()).orElseThrow();
    }
}
