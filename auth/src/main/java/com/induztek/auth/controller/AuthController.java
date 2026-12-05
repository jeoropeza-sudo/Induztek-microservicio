package com.induztek.auth.controller;

import com.induztek.auth.dto.DatosCambioContrasena;
import com.induztek.auth.dto.DatosCredencial;
import com.induztek.auth.dto.DatosLogin;
import com.induztek.auth.dto.DatosOlvide;
import com.induztek.auth.dto.DatosRestablecer;
import com.induztek.auth.dto.RespuestaLogin;
import com.induztek.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestAttribute;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación", description = "Inicio de sesión, credenciales y recuperación de acceso")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión", description = "Valida las credenciales y devuelve un token JWT junto con los datos básicos del usuario.")
    public RespuestaLogin iniciarSesion(@RequestBody DatosLogin datos) {
        return authService.iniciarSesion(datos);
    }

    @PostMapping("/credenciales")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear credenciales", description = "Registra credenciales para un usuario existente.")
    @SecurityRequirement(name = "bearerAuth")
    public void crearCredencial(@RequestBody DatosCredencial datos) {
        authService.crearCredencial(datos);
    }

    @PostMapping("/credenciales/alta")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear credenciales temporales", description = "Genera una contraseña temporal y la envía al correo asociado al usuario.")
    @SecurityRequirement(name = "bearerAuth")
    public void crearCredencialTemporal(@RequestBody DatosCredencial datos) {
        authService.crearCredencialTemporal(datos);
    }

    @DeleteMapping("/credenciales/usuario/{usuarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar credenciales", description = "Elimina las credenciales asociadas al identificador de usuario.")
    @SecurityRequirement(name = "bearerAuth")
    public void eliminarCredencial(@PathVariable Long usuarioId) {
        authService.eliminarCredencial(usuarioId);
    }

    @PostMapping("/configurar")
    @Operation(summary = "Configurar contraseña", description = "Cambia la contraseña autenticando la contraseña actual y completa el primer ingreso.")
    @SecurityRequirement(name = "bearerAuth")
    public RespuestaLogin configurar(
            @RequestBody DatosCambioContrasena datos,
            @RequestAttribute("actorId") Long actorId,
            @RequestAttribute("actorRoleId") Long actorRoleId
    ) {
        return authService.configurar(datos, actorId, actorRoleId);
    }

    @PostMapping("/olvide")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Solicitar recuperación", description = "Envía un código de recuperación si existe una cuenta para el correo indicado.")
    public void olvide(@RequestBody DatosOlvide datos) {
        authService.olvide(datos);
    }

    @PostMapping("/restablecer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Restablecer contraseña", description = "Valida el código de recuperación y actualiza la contraseña.")
    public void restablecer(@RequestBody DatosRestablecer datos) {
        authService.restablecer(datos);
    }
}