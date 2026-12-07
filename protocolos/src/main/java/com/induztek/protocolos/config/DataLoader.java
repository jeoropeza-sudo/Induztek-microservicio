package com.induztek.protocolos.config;

import com.induztek.protocolos.model.HistorialEstado;
import com.induztek.protocolos.model.Medicion;
import com.induztek.protocolos.model.Protocolo;
import com.induztek.protocolos.repository.HistorialEstadoRepository;
import com.induztek.protocolos.repository.MedicionRepository;
import com.induztek.protocolos.repository.ProtocoloRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DataLoader implements CommandLineRunner {

    private static final String AISLAMIENTO = "Resistencia de aislación";

    private final ProtocoloRepository protocoloRepository;
    private final MedicionRepository medicionRepository;
    private final HistorialEstadoRepository historialRepository;

    @Override
    @Transactional
    public void run(String... args) {
        List<ProtocoloDatos> ejemplos = List.of(
                new ProtocoloDatos("PT-2024-0312", 5L, 6L, "2024-09-14", null,
                        18.0, 55.0, "APROBADO", "FORMALIZADO", null),
                new ProtocoloDatos("PT-2025-0288", 5L, 7L, "2025-09-13", null,
                        21.0, 48.0, "APROBADO", "FORMALIZADO", null),
                new ProtocoloDatos("PT-2026-0401", 5L, 6L, "2026-09-26", 1L,
                        19.0, 60.0, "OBSERVADO", "REGISTRADO_EN_TERRENO",
                        "Variación 1 min vs. anterior: −37,8 %; variación significativa."),
                new ProtocoloDatos("PT-2026-0402", 6L, 6L, "2026-09-26", 1L,
                        19.0, 60.0, "APROBADO", "REGISTRADO_EN_TERRENO", null),
                new ProtocoloDatos("PT-2026-0389", 8L, 8L, "2026-09-20", 2L,
                        22.0, 45.0, "OBSERVADO", "OBSERVADO",
                        "Falta número de serie del instrumento."),
                new ProtocoloDatos("PT-2026-0377", 10L, 9L, "2026-09-15", null,
                        24.0, 35.0, "APROBADO", "FORMALIZADO", null),
                new ProtocoloDatos("PT-2026-0360", 9L, 7L, "2026-09-08", null,
                        27.0, 20.0, "RECHAZADO", "FORMALIZADO", null)
        );

        for (ProtocoloDatos datos : ejemplos) {
            Protocolo protocolo = protocoloRepository.findByNumeroProtocolo(datos.numero())
                    .orElseGet(Protocolo::new);
            LocalDate fecha = LocalDate.parse(datos.fecha());
            protocolo.setNumeroProtocolo(datos.numero());
            protocolo.setUuidSync(UUID.nameUUIDFromBytes(datos.numero().getBytes(StandardCharsets.UTF_8)).toString());
            protocolo.setIdVisita(datos.idVisita());
            protocolo.setIdEquipo(datos.idEquipo());
            protocolo.setIdTecnico(datos.idTecnico());
            protocolo.setFechaHora(fecha.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
            protocolo.setTemperaturaC(datos.temperaturaC());
            protocolo.setHumedadPct(datos.humedadPct());
            protocolo.setTipoPrueba(datos.numero().startsWith("PT-2024")
                    || datos.numero().equals("PT-2025-0288")
                    || datos.numero().equals("PT-2026-0401")
                    ? AISLAMIENTO
                    : "No especificada en el anexo");
            protocolo.setResultado(datos.resultado());
            protocolo.setResultadoGlobal(datos.resultado());
            protocolo.setEstado(datos.estado());
            protocolo.setObservaciones(datos.observaciones());
            protocolo.setMotivoObservacion(datos.observaciones());
            protocolo = protocoloRepository.save(protocolo);
            asegurarHistorial(protocolo, fecha);
            asegurarMediciones(protocolo, datos.numero());
        }
    }

    private void asegurarHistorial(Protocolo protocolo, LocalDate fecha) {
        if (historialRepository.findByIdProtocoloOrderByIdAsc(protocolo.getIdProtocolo()).isEmpty()) {
            historialRepository.save(HistorialEstado.builder()
                    .idProtocolo(protocolo.getIdProtocolo())
                    .estadoNuevo(protocolo.getEstado())
                    .fechaHora(fechaEpochMillis(fecha))
                    .build());
        }
    }

    private void asegurarMediciones(Protocolo protocolo, String numero) {
        Medicion medicion = switch (numero) {
            case "PT-2024-0312" -> medicion(protocolo, "12.500", "31.250", "2,50",
                    "Sin historial previo", "APROBADO");
            case "PT-2025-0288" -> medicion(protocolo, "9.800", "21.560", "2,20",
                    "−21,6 %", "APROBADO");
            case "PT-2026-0401" -> medicion(protocolo, "6.100", "10.980", "1,80",
                    "−37,8 % → Variación significativa", "OBSERVADO");
            default -> null;
        };
        if (medicion == null) {
            return;
        }

        medicionRepository.deleteByIdProtocolo(protocolo.getIdProtocolo());
        medicionRepository.save(medicion);
    }

    private Medicion medicion(
            Protocolo protocolo,
            String lecturaUnMinuto,
            String lecturaDiezMinutos,
            String indicePolarizacion,
            String variacion,
            String resultado
    ) {
        return Medicion.builder()
                .idProtocolo(protocolo.getIdProtocolo())
                .tipoPrueba("AISLACION")
                .nombre(AISLAMIENTO)
                .valor1(lecturaUnMinuto)
                .valor2(lecturaDiezMinutos)
                .valor3(indicePolarizacion)
                .referencia("Variación 1 min vs. anterior: " + variacion)
                .unidad("MΩ")
                .resultado(resultado)
                .build();
    }

    private long fechaEpochMillis(LocalDate fecha) {
        return fecha.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private record ProtocoloDatos(
            String numero,
            Long idEquipo,
            Long idTecnico,
            String fecha,
            Long idVisita,
            Double temperaturaC,
            Double humedadPct,
            String resultado,
            String estado,
            String observaciones
    ) {
    }
}
