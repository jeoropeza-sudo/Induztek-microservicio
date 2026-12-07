package com.induztek.equipos.config;

import com.induztek.equipos.model.AsignacionTecnico;
import com.induztek.equipos.model.Equipo;
import com.induztek.equipos.model.Instalacion;
import com.induztek.equipos.model.Visita;
import com.induztek.equipos.model.VisitaEquipo;
import com.induztek.equipos.repository.AsignacionTecnicoRepository;
import com.induztek.equipos.repository.EquipoRepository;
import com.induztek.equipos.repository.InstalacionRepository;
import com.induztek.equipos.repository.VisitaEquipoRepository;
import com.induztek.equipos.repository.VisitaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DataLoader implements CommandLineRunner {

    private final EquipoRepository equipoRepository;
    private final InstalacionRepository instalacionRepository;
    private final VisitaRepository visitaRepository;
    private final VisitaEquipoRepository visitaEquipoRepository;
    private final AsignacionTecnicoRepository asignacionRepository;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) {
        permitirInstalacionesSinCuentaCliente();
        asegurarInstalacionesLegadas();
        asegurarInstalacionesDeEjemplo();
        asegurarEquiposLegados();
        asegurarEquiposDeEjemplo();
        asegurarAsignacionesTecnicos();
        asegurarVisitasDeEjemplo();
    }

    private void permitirInstalacionesSinCuentaCliente() {
        String database = jdbcTemplate.execute((ConnectionCallback<String>) connection ->
                connection.getMetaData().getDatabaseProductName());
        if (database.startsWith("H2")) {
            return;
        }
        if (!database.equalsIgnoreCase("MySQL") && !database.equalsIgnoreCase("MariaDB")) {
            throw new IllegalStateException("No se puede actualizar la columna id_usuario_cliente en " + database);
        }

        Boolean nullable = jdbcTemplate.execute((ConnectionCallback<Boolean>) connection -> {
            try (ResultSet columns = connection.getMetaData().getColumns(
                    connection.getCatalog(), null, "instalaciones", "id_usuario_cliente")) {
                if (!columns.next()) {
                    throw new IllegalStateException("No se encontró la columna instalaciones.id_usuario_cliente");
                }
                return "YES".equalsIgnoreCase(columns.getString("IS_NULLABLE"));
            }
        });
        if (!Boolean.TRUE.equals(nullable)) {
            // Hibernate schema update does not reliably relax an existing NOT NULL column.
            jdbcTemplate.execute("ALTER TABLE instalaciones MODIFY COLUMN id_usuario_cliente BIGINT NULL");
        }
    }

    private void asegurarInstalacionesLegadas() {
        asegurarInstalacion(2L, 2L, "Planta Lampa", "Camino Los Maitenes 1200, Lampa", null, null);
        asegurarInstalacion(2L, 2L, "Planta Quilicura", "Av. Américo Vespucio 1500, Quilicura", null, null);
        asegurarInstalacion(3L, 3L, "Planta Puerto Montt", "Ruta 5 Sur Km 1020, Puerto Montt", null, null);
    }

    private void asegurarInstalacionesDeEjemplo() {
        asegurarInstalacion(4L, 13L, "Planta Lampa", "Sector industrial", "Lampa",
                "Inducción obligatoria de 30 min");
        asegurarInstalacion(5L, null, "Planta Elevadora Sur", "Sector rural poniente", "San Bernardo",
                "Sala eléctrica subterránea, sin señal");
        asegurarInstalacion(6L, 15L, "Faena Til Til", "Acceso por Ruta 5 Norte", "Til Til",
                "Sin señal en toda la faena");
        asegurarInstalacion(7L, 14L, "Edificio Clínico", "Zona urbana", "La Florida",
                "Cortes solo domingos 06:00–10:00");
        asegurarInstalacion(8L, null, "Planta Molienda", "Sector precordillera", "Puente Alto",
                "Uso obligatorio de respirador");
        asegurarInstalacion(9L, null, "Site Huechuraba", "Parque empresarial", "Huechuraba",
                "Acompañamiento permanente del cliente");
    }

    private Instalacion asegurarInstalacion(
            Long idEmpresa,
            Long idUsuarioCliente,
            String nombre,
            String direccion,
            String comuna,
            String observacionesAcceso
    ) {
        Instalacion instalacion = instalacionRepository
                .findByIdEmpresaAndNombreIgnoreCase(idEmpresa, nombre)
                .orElseGet(() -> Instalacion.builder()
                        .idEmpresa(idEmpresa)
                        .idUsuarioCliente(idUsuarioCliente)
                        .nombre(nombre)
                        .direccion(direccion)
                        .activa(true)
                        .build());
        instalacion.setIdUsuarioCliente(idUsuarioCliente);
        instalacion.setDireccion(direccion);
        instalacion.setComuna(comuna);
        instalacion.setObservacionesAcceso(observacionesAcceso);
        instalacion.setActiva(true);
        return instalacionRepository.save(instalacion);
    }

    private void asegurarEquiposLegados() {
        Instalacion lampa = instalacion(2L, "Planta Lampa");
        Instalacion quilicura = instalacion(2L, "Planta Quilicura");
        Instalacion puertoMontt = instalacion(3L, "Planta Puerto Montt");
        guardarEquipo(equipo("TR-0142", "Transformador", "Rhona", "500 kVA", "RH-0142", 500.0,
                "12 / 0.4 kV", "2012", "3", "Dyn11", lampa, 2L,
                "Planta Lampa · S/E-02", "Camino Los Maitenes 1200, Lampa", -33.2845, -70.8752));
        guardarEquipo(equipo("TR-0098", "Transformador", "Tusan", "300 kVA", "TS-0098", 300.0,
                "12 / 0.4 kV", "2017", "2", "Dyn11", lampa, 2L,
                "Planta Lampa · S/E-01", "Camino Los Maitenes 1200, Lampa", -33.2845, -70.8752));
        guardarEquipo(equipo("TR-0215", "Transformador", "ABB", "1000 kVA", "ABB-0215", 1000.0,
                "23 / 0.4 kV", "2009", "1", "Dyn1", quilicura, 2L,
                "Planta Quilicura · S/E-03", "Av. Américo Vespucio 1500, Quilicura", -33.3611, -70.7305));
        guardarEquipo(equipo("TR-0330", "Transformador", "Schneider", "750 kVA", "SE-0330", 750.0,
                "23 / 6.6 kV", "2011", "4", "Dyn11", puertoMontt, 3L,
                "Planta Puerto Montt · S/E-01", "Ruta 5 Sur Km 1020, Puerto Montt", -41.4693, -72.9424));
    }

    private void asegurarEquiposDeEjemplo() {
        Instalacion lampa = instalacion(4L, "Planta Lampa");
        Instalacion sanitaria = instalacion(5L, "Planta Elevadora Sur");
        Instalacion tilTil = instalacion(6L, "Faena Til Til");
        Instalacion clinica = instalacion(7L, "Edificio Clínico");
        Instalacion molienda = instalacion(8L, "Planta Molienda");
        Instalacion huechuraba = instalacion(9L, "Site Huechuraba");

        guardarEquipo(equipo("TR-01", "Transformador", "Rhona", null, "RH-18733", 1_500.0,
                "12 / 0,4 kV", "2012", null, null, lampa, 13L, lampa.getNombre(), lampa.getDireccion()));
        guardarEquipo(equipo("TR-02", "Transformador", "Rhona", null, "RH-21904", 1_000.0,
                "12 / 0,4 kV", "2017", null, null, lampa, 13L, lampa.getNombre(), lampa.getDireccion()));
        guardarEquipo(equipo("TR-A", "Transformador", "Tusan", null, "TS-5521", 2_500.0,
                "23 / 0,4 kV", "2009", null, null, sanitaria, null,
                sanitaria.getNombre(), sanitaria.getDireccion()));
        Equipo celda = equipo("CEL-MT-03", "Celda MT", "Ormazabal", null, "OR-77812", null,
                "12 kV", "2018", null, null, clinica, 14L, clinica.getNombre(), clinica.getDireccion());
        celda.setCorrienteNominalA(630.0);
        celda.setResistenciaContactoMaxUohm(60.0);
        guardarEquipo(celda);

        Equipo interruptor = equipo("INT-52-1", "Interruptor", "Schneider", null, "SE-449021", null,
                "23 kV", "2015", null, null, tilTil, 15L, tilTil.getNombre(), tilTil.getDireccion());
        interruptor.setCorrienteNominalA(1_250.0);
        interruptor.setResistenciaContactoMaxUohm(45.0);
        guardarEquipo(interruptor);

        Equipo rele = equipo("REL-50/51-A", "Relé de protección", "SEL", null, "SEL-751-30219", null,
                null, "2020", null, null, molienda, null, molienda.getNombre(), molienda.getDireccion());
        rele.setObservaciones("Sobrecorriente, ajuste 5 A");
        guardarEquipo(rele);

        Equipo cable = equipo("CAB-MT-02", "Cable de poder", "Nexans", null, "NX-2201-B", null,
                "15 kV", "2019", null, null, huechuraba, null, huechuraba.getNombre(), huechuraba.getDireccion());
        cable.setSeccionMm2(240.0);
        cable.setLongitudM(180.0);
        guardarEquipo(cable);

        guardarEquipo(equipo("TR-SS-01", "Transformador", "ABB", null, "ABB-1180442", 5_000.0,
                "23 / 6,6 kV", "2011", null, null, tilTil, 15L, tilTil.getNombre(), tilTil.getDireccion()));
    }

    private Equipo equipo(
            String tag,
            String tipo,
            String marca,
            String modelo,
            String serie,
            Double potenciaKva,
            String tensiones,
            String ano,
            String tap,
            String grupo,
            Instalacion instalacion,
            Long idCliente,
            String nombreInstalacion,
            String direccion
    ) {
        Equipo equipo = new Equipo();
        equipo.setCodigo(tag);
        equipo.setTag(tag);
        equipo.setTipo(tipo);
        equipo.setMarca(marca);
        equipo.setModelo(modelo);
        equipo.setNumeroSerie(serie);
        equipo.setPotenciaKva(potenciaKva);
        equipo.setTensiones(tensiones);
        equipo.setAnoFabricacion(ano);
        equipo.setPosicionTap(tap);
        equipo.setGrupoConexion(grupo);
        equipo.setIdInstalacion(instalacion.getIdInstalacion());
        equipo.setInstalacion(nombreInstalacion);
        equipo.setDireccion(direccion);
        equipo.setIdCliente(idCliente);
        return equipo;
    }

    private Equipo equipo(
            String tag,
            String tipo,
            String marca,
            String modelo,
            String serie,
            Double potenciaKva,
            String tensiones,
            String ano,
            String tap,
            String grupo,
            Instalacion instalacion,
            Long idCliente,
            String nombreInstalacion,
            String direccion,
            Double latitud,
            Double longitud
    ) {
        Equipo equipo = equipo(tag, tipo, marca, modelo, serie, potenciaKva, tensiones, ano,
                tap, grupo, instalacion, idCliente, nombreInstalacion, direccion);
        equipo.setLatitud(latitud);
        equipo.setLongitud(longitud);
        return equipo;
    }

    private void guardarEquipo(Equipo equipo) {
        Equipo existente = equipoRepository.findByIdInstalacionAndTagIgnoreCase(
                equipo.getIdInstalacion(), equipo.getTag()
        ).orElse(null);
        if (existente != null) {
            existente.setCodigo(equipo.getCodigo());
            existente.setTipo(equipo.getTipo());
            existente.setClasificacion(equipo.getClasificacion());
            existente.setMarca(equipo.getMarca());
            existente.setModelo(equipo.getModelo());
            existente.setNumeroSerie(equipo.getNumeroSerie());
            existente.setPotenciaKva(equipo.getPotenciaKva());
            existente.setTensiones(equipo.getTensiones());
            existente.setAnoFabricacion(equipo.getAnoFabricacion());
            existente.setPosicionTap(equipo.getPosicionTap());
            existente.setGrupoConexion(equipo.getGrupoConexion());
            existente.setResistenciaContactoMaxUohm(equipo.getResistenciaContactoMaxUohm());
            existente.setCorrienteNominalA(equipo.getCorrienteNominalA());
            existente.setSeccionMm2(equipo.getSeccionMm2());
            existente.setLongitudM(equipo.getLongitudM());
            existente.setObservaciones(equipo.getObservaciones());
            existente.setInstalacion(equipo.getInstalacion());
            existente.setDireccion(equipo.getDireccion());
            existente.setIdCliente(equipo.getIdCliente());
            equipoRepository.save(existente);
            return;
        }
        equipoRepository.save(equipo);
    }

    private Instalacion instalacion(Long idEmpresa, String nombre) {
        return instalacionRepository.findByIdEmpresaAndNombreIgnoreCase(idEmpresa, nombre)
                .orElseThrow(() -> new IllegalStateException("No se pudo cargar la instalación de ejemplo: " + nombre));
    }

    private void asegurarAsignacionesTecnicos() {
        asignar(6L, 4L);
        asignar(7L, 4L);
        asignar(8L, 7L);
        asignar(9L, 8L);
        asignar(7L, 6L);
    }

    private void asignar(Long idTecnico, Long idInstalacion) {
        if (asignacionRepository.findByIdTecnicoAndIdInstalacion(idTecnico, idInstalacion).isEmpty()) {
            asignacionRepository.save(AsignacionTecnico.builder()
                    .idTecnico(idTecnico)
                    .idInstalacion(idInstalacion)
                    .build());
        }
    }

    private void asegurarVisitasDeEjemplo() {
        Visita lampa = asegurarVisita("OT-2026-1187", LocalDate.of(2026, 9, 26),
                4L, 6L, 10L, "Marcela Fuentes Rojas", "14.226.791-8",
                "Jefa de Mantenimiento", 13, 42, 19.0, 60.0);
        asociarEquipo(lampa.getIdVisita(), equipoId(4L, "Planta Lampa", "TR-01"), 1);
        asociarEquipo(lampa.getIdVisita(), equipoId(4L, "Planta Lampa", "TR-02"), 2);

        Visita clinica = asegurarVisita("OT-2026-1154", LocalDate.of(2026, 9, 20),
                7L, 8L, 11L, "Tomás Leiva Araya", "18.390.452-3",
                "Supervisor Eléctrico", 9, 55, 22.0, 45.0);
        asociarEquipo(clinica.getIdVisita(), equipoId(7L, "Edificio Clínico", "CEL-MT-03"), 1);
    }

    private Visita asegurarVisita(
            String numeroOt,
            LocalDate fecha,
            Long idInstalacion,
            Long idTecnico,
            Long idIngeniero,
            String receptor,
            String receptorRut,
            String receptorCargo,
            int horaRecepcion,
            int minutoRecepcion,
            Double temperaturaC,
            Double humedadPct
    ) {
        Visita visita = visitaRepository.findByNumeroOt(numeroOt).orElseGet(Visita::new);
        visita.setUuidSync(UUID.nameUUIDFromBytes(numeroOt.getBytes(StandardCharsets.UTF_8)).toString());
        visita.setNumeroOt(numeroOt);
        visita.setFechaVisita(fecha.atStartOfDay());
        visita.setIdInstalacion(idInstalacion);
        visita.setIdTecnico(idTecnico);
        visita.setIdIngeniero(idIngeniero);
        visita.setTipoVisita("PRUEBAS_ELECTRICAS");
        visita.setTemperaturaC(temperaturaC);
        visita.setHumedadPct(humedadPct);
        visita.setReceptorNombre(receptor);
        visita.setReceptorRut(receptorRut);
        visita.setReceptorCargo(receptorCargo);
        visita.setFechaHoraRecepcion(LocalDateTime.of(fecha.getYear(), fecha.getMonthValue(), fecha.getDayOfMonth(),
                horaRecepcion, minutoRecepcion));
        return visitaRepository.save(visita);
    }

    private Long equipoId(Long idEmpresa, String nombreInstalacion, String tag) {
        Instalacion instalacion = instalacion(idEmpresa, nombreInstalacion);
        return equipoRepository.findByIdInstalacionAndTagIgnoreCase(instalacion.getIdInstalacion(), tag)
                .orElseThrow(() -> new IllegalStateException("No se pudo cargar el equipo de ejemplo: " + tag))
                .getIdEquipo();
    }

    private void asociarEquipo(Long idVisita, Long idEquipo, int orden) {
        VisitaEquipo relacion = visitaEquipoRepository.findByIdVisitaAndIdEquipo(idVisita, idEquipo)
                .orElseGet(VisitaEquipo::new);
        relacion.setIdVisita(idVisita);
        relacion.setIdEquipo(idEquipo);
        relacion.setOrden(orden);
        visitaEquipoRepository.save(relacion);
    }
}
