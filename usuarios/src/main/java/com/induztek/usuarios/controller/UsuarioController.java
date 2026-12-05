package com.induztek.usuarios.controller;

import com.induztek.usuarios.dto.DatosActualizacion;
import com.induztek.usuarios.dto.DatosPerfil;
import com.induztek.usuarios.dto.DatosRegistro;
import com.induztek.usuarios.dto.UsuarioRespuesta;
import com.induztek.usuarios.dto.DatosAltaCuenta;
import com.induztek.usuarios.dto.RespuestaAltaCuenta;
import com.induztek.usuarios.model.AuditoriaUsuario;
import com.induztek.usuarios.model.AvatarUsuario;
import com.induztek.usuarios.repository.AvatarUsuarioRepository;
import com.induztek.usuarios.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestAttribute;

import java.util.List;
import java.io.IOException;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@Tag(name = "Usuarios", description = "Administración de cuentas, perfiles, auditoría y avatares")
@SecurityRequirement(name = "bearerAuth")
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final AvatarUsuarioRepository avatarRepository;

    @GetMapping
    @Operation(summary = "Listar usuarios", description = "Lista usuarios según el rol del solicitante; admite búsqueda por nombre o RUT.")
    public List<UsuarioRespuesta> listar(
            @RequestParam(required = false) String buscar,
            @RequestAttribute(value = "actorId", required = false) Long actorId,
            @RequestAttribute("actorRoleId") Long actorRoleId
    ) {
        return usuarioService.listar(buscar, actorId, actorRoleId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar usuario", description = "Obtiene el detalle de un usuario respetando las restricciones de acceso.")
    public UsuarioRespuesta obtener(
            @PathVariable Long id,
            @RequestAttribute(value = "actorId", required = false) Long actorId,
            @RequestAttribute("actorRoleId") Long actorRoleId
    ) {
        return usuarioService.obtener(id, actorId, actorRoleId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar usuario", description = "Registra una cuenta con los datos básicos y la empresa asociada.")
    public RespuestaAltaCuenta registrar(
            @RequestBody DatosRegistro datos,
            @RequestAttribute("actorId") Long actorId
    ) {
        DatosAltaCuenta alta = new DatosAltaCuenta(
                actorId,
                datos.nombre(),
                datos.apellido(),
                datos.rut(),
                datos.correo(),
                datos.telefono(),
                datos.empresaId(),
                datos.rolId()
        );
        return usuarioService.alta(alta, actorId);
    }

    @PostMapping("/alta")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Dar de alta una cuenta", description = "Crea una cuenta y solicita la generación de credenciales temporales.")
    public RespuestaAltaCuenta alta(
            @RequestBody DatosAltaCuenta datos,
            @RequestAttribute("actorId") Long actorId
    ) {
        return usuarioService.alta(datos, actorId);
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Cambiar estado de usuario", description = "Activa o desactiva una cuenta.")
    public UsuarioRespuesta cambiarEstado(
            @PathVariable Long id,
            @RequestParam boolean activo,
            @RequestAttribute("actorId") Long actorId
    ) {
        return usuarioService.cambiarEstado(id, activo, actorId);
    }

    @GetMapping("/{id}/auditoria")
    @Operation(summary = "Consultar auditoría", description = "Lista los cambios registrados para el usuario.")
    public List<AuditoriaUsuario> auditoria(
            @PathVariable Long id,
            @RequestAttribute("actorRoleId") Long actorRoleId
    ) {
        usuarioService.validarAccesoAuditoria(actorRoleId);
        return usuarioService.listarAuditoria(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar usuario", description = "Reemplaza los datos administrativos de una cuenta.")
    public UsuarioRespuesta actualizar(
            @PathVariable Long id,
            @RequestBody DatosActualizacion datos,
            @RequestAttribute("actorId") Long actorId
    ) {
        return usuarioService.actualizar(id, datos, actorId);
    }

    @PatchMapping("/{id}/perfil")
    @Operation(summary = "Actualizar perfil", description = "Actualiza nombre, apellido y teléfono del perfil.")
    public UsuarioRespuesta actualizarPerfil(
            @PathVariable Long id,
            @RequestBody DatosPerfil datos,
            @RequestAttribute("actorId") Long actorId,
            @RequestAttribute("actorRoleId") Long actorRoleId
    ) {
        return usuarioService.actualizarPerfil(id, datos, actorId, actorRoleId);
    }

    @PostMapping(value = "/{id}/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Subir avatar", description = "Guarda una imagen de hasta 5 MB para el usuario.")
    public UsuarioRespuesta subirAvatar(
            @PathVariable Long id,
            @RequestPart("archivo") MultipartFile archivo,
            @RequestAttribute("actorId") Long actorId,
            @RequestAttribute("actorRoleId") Long actorRoleId
    ) throws IOException {
        usuarioService.validarAccesoAvatar(id, actorId, actorRoleId);
        if (archivo.isEmpty() || archivo.getSize() > 5 * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen debe tener contenido y pesar hasta 5 MB");
        }
        String tipo = archivo.getContentType();
        if (tipo == null || !tipo.toLowerCase().startsWith("image/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo debe ser una imagen");
        }
        avatarRepository.save(new AvatarUsuario(id, archivo.getBytes(), tipo));
        return usuarioService.obtener(id, actorId, actorRoleId);
    }

    @GetMapping("/{id}/avatar")
    @Operation(summary = "Descargar avatar", description = "Devuelve la imagen asociada al usuario.")
    public ResponseEntity<byte[]> obtenerAvatar(
            @PathVariable Long id,
            @RequestAttribute(value = "actorId", required = false) Long actorId,
            @RequestAttribute("actorRoleId") Long actorRoleId
    ) {
        usuarioService.validarAccesoAvatar(id, actorId, actorRoleId);
        AvatarUsuario avatar = avatarRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no tiene avatar"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(avatar.getTipoContenido()))
                .body(avatar.getContenido());
    }

    @PatchMapping("/{id}/primer-ingreso")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Completar primer ingreso", description = "Marca que el usuario ya configuró su contraseña inicial.")
    public void completarPrimerIngreso(@PathVariable Long id) {
        usuarioService.completarPrimerIngreso(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Dar de baja usuario", description = "Desactiva la cuenta y registra el cambio en auditoría.")
    public void eliminar(@PathVariable Long id, @RequestAttribute("actorId") Long actorId) {
        usuarioService.eliminar(id, actorId);
    }
}