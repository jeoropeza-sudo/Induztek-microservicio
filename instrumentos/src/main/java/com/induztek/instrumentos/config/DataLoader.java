package com.induztek.instrumentos.config;

import com.induztek.instrumentos.model.Calibracion;
import com.induztek.instrumentos.model.Instrumento;
import com.induztek.instrumentos.repository.CalibracionRepository;
import com.induztek.instrumentos.repository.InstrumentoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DataLoader implements CommandLineRunner {

    private final InstrumentoRepository instrumentoRepository;
    private final CalibracionRepository calibracionRepository;

    @Override
    public void run(String... args) {
        List<InstrumentoDatos> ejemplos = List.of(
                new InstrumentoDatos("Megóhmetro 5 kV", "Megger", "MIT525", "MIT-0045821",
                        "AISLACION", "MIT-0045821", LocalDate.of(2026, 3, 15),
                        LocalDate.of(2027, 3, 15), false),
                new InstrumentoDatos("Megóhmetro 10 kV", "Megger", "MIT1025", "MIT-0071233",
                        "AISLACION", "MIT-0071233", LocalDate.of(2025, 10, 10),
                        LocalDate.of(2026, 10, 10), false),
                new InstrumentoDatos("Medidor de relación (TTR)", "Megger", "TTR300", "TTR-30044",
                        "TTR", "TTR-330-119", LocalDate.of(2026, 6, 2),
                        LocalDate.of(2027, 6, 2), false),
                new InstrumentoDatos("Micro-ohmímetro", "Megger", "DLRO10X", "DLR-10882",
                        "DEVANADOS", "DLRO-10-071", LocalDate.of(2025, 8, 20),
                        LocalDate.of(2026, 8, 20), true),
                new InstrumentoDatos("Equipo de inyección secundaria", "Omicron", "CMC 356", "CMC-HB411",
                        "RELE", "CMC-356-004", LocalDate.of(2026, 1, 5),
                        LocalDate.of(2027, 1, 5), false)
        );

        for (InstrumentoDatos datos : ejemplos) {
            Instrumento instrumento = instrumentoRepository.findByNumeroSerieIgnoreCase(datos.numeroSerie())
                    .or(() -> instrumentoRepository.findByNumeroSerieIgnoreCase(datos.serieAnterior()))
                    .orElseGet(Instrumento::new);
            instrumento.setNombre(datos.nombre());
            instrumento.setMarca(datos.marca());
            instrumento.setModelo(datos.modelo());
            instrumento.setNumeroSerie(datos.numeroSerie());
            instrumento.setTipoPrueba(datos.tipoPrueba());
            instrumento.setActivo(true);
            instrumento.setBloqueadoPorVencimiento(datos.vencido());
            instrumento = instrumentoRepository.save(instrumento);

            Calibracion calibracion = calibracionRepository
                    .findFirstByIdInstrumentoOrderByFechaVencimientoDesc(instrumento.getIdInstrumento())
                    .orElseGet(Calibracion::new);
            calibracion.setIdInstrumento(instrumento.getIdInstrumento());
            calibracion.setFechaCalibracion(datos.fechaCalibracion());
            calibracion.setFechaVencimiento(datos.fechaVencimiento());
            calibracion.setLaboratorio(null);
            calibracion.setCertificado(null);
            calibracionRepository.save(calibracion);
        }
    }

    private record InstrumentoDatos(
            String nombre,
            String marca,
            String modelo,
            String numeroSerie,
            String tipoPrueba,
            String serieAnterior,
            LocalDate fechaCalibracion,
            LocalDate fechaVencimiento,
            boolean vencido
    ) {
    }
}
