package com.induztek.auth.config;

import com.induztek.auth.model.Credencial;
import com.induztek.auth.repository.CredencialRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DatosIniciales implements CommandLineRunner {

    private final CredencialRepository credencialRepository;
    private final PasswordEncoder cifradorContrasenas;

    @Override
    public void run(String... args) {
        if (credencialRepository.count() == 0) {
            credencialRepository.saveAll(List.of(
                    credencial(1L, "tecnico@gmail.com"),
                    credencial(2L, "cliente@gmail.com"),
                    credencial(3L, "cliente2@gmail.com"),
                    credencial(4L, "ingenieria@gmail.com"),
                    credencial(5L, "jefatura@gmail.com")
            ));
        }
        List.of(
                credencial(6L, "mgodoy@induztek.ejemplo"),
                credencial(7L, "jtapia@induztek.ejemplo"),
                credencial(8L, "crondon@induztek.ejemplo"),
                credencial(9L, "dvalenzuela@induztek.ejemplo"),
                credencial(10L, "acontreras@induztek.ejemplo"),
                credencial(11L, "smorales@induztek.ejemplo"),
                credencial(12L, "respinoza@induztek.ejemplo"),
                credencial(13L, "mfuentes@envpacifico.ejemplo"),
                credencial(14L, "tleiva@losaromos.ejemplo"),
                credencial(15L, "pnavarro@cerroalto.ejemplo")
        ).forEach(this::guardarSiNoExiste);
    }

    private void guardarSiNoExiste(Credencial credencial) {
        var porCorreo = credencialRepository.findByCorreo(credencial.getCorreo());
        if (porCorreo.isPresent()) {
            if (!porCorreo.get().getUsuarioId().equals(credencial.getUsuarioId())) {
                throw new IllegalStateException("El correo de prueba ya está vinculado a otro usuario: " + credencial.getCorreo());
            }
            return;
        }
        var porUsuario = credencialRepository.findByUsuarioId(credencial.getUsuarioId());
        if (porUsuario.isPresent()) {
            throw new IllegalStateException("El ID de usuario de prueba ya tiene otra credencial: " + credencial.getUsuarioId());
        }
        credencialRepository.save(credencial);
    }

    private Credencial credencial(Long usuarioId, String correo) {
        return Credencial.builder()
                .usuarioId(usuarioId)
                .correo(correo)
                .contrasena(cifradorContrasenas.encode("123456"))
                .primerIngreso(false)
                .build();
    }
}