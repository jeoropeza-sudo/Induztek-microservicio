package com.induztek.instrumentos;

import com.induztek.instrumentos.model.Instrumento;
import com.induztek.instrumentos.config.DataLoader;
import com.induztek.instrumentos.repository.CalibracionRepository;
import com.induztek.instrumentos.repository.InstrumentoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:instrumentos-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "eureka.client.enabled=false",
        "jwt.secreto=instrumentos-test-secret-key-that-is-at-least-32-bytes"
})
class InstrumentosApplicationTests {

    @Autowired
    private InstrumentoRepository instrumentoRepository;

    @Autowired
    private CalibracionRepository calibracionRepository;

    @Autowired
    private DataLoader dataLoader;

    @Test
    void contextLoads() {
    }

    @Test
    void cargaInstrumentosYCalibracionesExactosDeFormaIdempotente() {
        assertEquals(5, instrumentoRepository.count());
        assertEquals(5, calibracionRepository.count());

        Instrumento microohmimetro = instrumentoRepository
                .findByNumeroSerieIgnoreCase("DLR-10882").orElseThrow();
        assertEquals("DLRO10X", microohmimetro.getModelo());
        assertTrue(microohmimetro.isBloqueadoPorVencimiento());

        var calibracion = calibracionRepository
                .findFirstByIdInstrumentoOrderByFechaVencimientoDesc(microohmimetro.getIdInstrumento())
                .orElseThrow();
        assertEquals(java.time.LocalDate.of(2025, 8, 20), calibracion.getFechaCalibracion());
        assertEquals(java.time.LocalDate.of(2026, 8, 20), calibracion.getFechaVencimiento());

        dataLoader.run();

        assertEquals(5, instrumentoRepository.count());
        assertEquals(5, calibracionRepository.count());
    }

    @Test
    @Transactional
    void instrumentoSePersisteYSePuedeConsultarPorSerie() {
        String serie = "SERIE-" + java.util.UUID.randomUUID();
        Instrumento instrumento = Instrumento.builder()
                .nombre("Instrumento de prueba")
                .numeroSerie(serie)
                .tipoPrueba("AISLACION")
                .build();
        instrumentoRepository.save(instrumento);

        assertTrue(instrumentoRepository.existsByNumeroSerieIgnoreCase(serie));
    }
}
