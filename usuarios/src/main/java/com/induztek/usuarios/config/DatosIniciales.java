package com.induztek.usuarios.config;

import com.induztek.usuarios.model.Usuario;
import com.induztek.usuarios.repository.UsuarioRepository;
import com.induztek.usuarios.model.Rol;
import com.induztek.usuarios.repository.RolRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DatosIniciales implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;

    @Override
    public void run(String... args) {
        if (rolRepository.count() == 0) {
            rolRepository.saveAll(List.of(
                    Rol.builder().nombre("Técnico").codigo("TECNICO").build(),
                    Rol.builder().nombre("Cliente").codigo("CLIENTE").build(),
                    Rol.builder().nombre("Ingeniería").codigo("INGENIERIA").build(),
                    Rol.builder().nombre("Jefatura Técnica").codigo("JEFE_TECNICO").build()
            ));
        }
        if (usuarioRepository.count() == 0) {
            usuarioRepository.saveAll(List.of(
                    usuario("Matías", "Rojas", "16482913-8", "tecnico@gmail.com", "+56911112222", 1L, 1L),
                    usuario("Pedro", "Salas", "14756201-2", "cliente@gmail.com", "+56933334444", 2L, 2L),
                    usuario("Daniela", "Vera", "17093845-3", "cliente2@gmail.com", "+56955556666", 3L, 2L),
                    usuario("Ingeniería", "Induztek", "13570246-3", "ingenieria@gmail.com", "+56977778888", 1L, 3L),
                    usuario("Jefatura", "Técnica", "18234567-2", "jefatura@gmail.com", "+56988889999", 1L, 4L)
            ));
        }
        List.of(
                usuario("Matías", "Godoy Herrera", "17.284.519-3", "mgodoy@induztek.ejemplo", "+56900000000", 1L, 1L),
                usuario("Javiera", "Tapia Muñoz", "19.412.087-7", "jtapia@induztek.ejemplo", "+56900000000", 1L, 1L),
                usuario("Carlos", "Rondón Pérez", "26.104.583-4", "crondon@induztek.ejemplo", "+56900000000", 1L, 1L),
                usuario("Diego", "Valenzuela Ríos", "20.137.648-3", "dvalenzuela@induztek.ejemplo", "+56900000000", 1L, 1L),
                usuario("Andrea", "Contreras Silva", "15.906.334-8", "acontreras@induztek.ejemplo", "+56900000000", 1L, 3L),
                usuario("Sebastián", "Morales Gutiérrez", "16.553.270-8", "smorales@induztek.ejemplo", "+56900000000", 1L, 3L),
                usuario("Ricardo", "Espinoza Lagos", "13.871.905-7", "respinoza@induztek.ejemplo", "+56900000000", 1L, 4L),
                usuario("Marcela", "Fuentes Rojas", "14.226.791-8", "mfuentes@envpacifico.ejemplo", "+56900000000", 4L, 2L, "Jefa de Mantenimiento"),
                usuario("Tomás", "Leiva Araya", "18.390.452-3", "tleiva@losaromos.ejemplo", "+56900000000", 7L, 2L, "Supervisor Eléctrico"),
                usuario("Patricio", "Navarro Soto", "12.645.308-6", "pnavarro@cerroalto.ejemplo", "+56900000000", 6L, 2L, "Jefe de Mantenimiento Eléctrico")
        ).forEach(this::guardarSiNoExiste);
    }

    private void guardarSiNoExiste(Usuario usuario) {
        var existente = usuarioRepository.findByCorreoIgnoreCase(usuario.getCorreo());
        if (existente.isPresent()) {
            Usuario guardado = existente.get();
            if (usuario.getCargo() != null && !usuario.getCargo().equals(guardado.getCargo())) {
                guardado.setCargo(usuario.getCargo());
                usuarioRepository.save(guardado);
            }
            return;
        }
        if (usuarioRepository.existsByRut(usuario.getRut())) {
            throw new IllegalStateException("El RUT de prueba ya está vinculado a otro usuario: " + usuario.getRut());
        }
        usuarioRepository.save(usuario);
    }

    private Usuario usuario(String nombre, String apellido, String rut, String correo,
                            String telefono, Long empresaId, Long rolId) {
        return usuario(nombre, apellido, rut, correo, telefono, empresaId, rolId, null);
    }

    private Usuario usuario(String nombre, String apellido, String rut, String correo,
                            String telefono, Long empresaId, Long rolId, String cargo) {
        return Usuario.builder()
                .nombre(nombre)
                .apellido(apellido)
                .rut(rut)
                .correo(correo)
                .telefono(telefono)
                .cargo(cargo)
                .empresaId(empresaId)
                .rolId(rolId)
                .build();
    }
}