package com.induztek.instrumentos.repository;

import com.induztek.instrumentos.model.Instrumento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InstrumentoRepository extends JpaRepository<Instrumento, Long> {
    Optional<Instrumento> findByNumeroSerieIgnoreCase(String numeroSerie);
    boolean existsByNumeroSerieIgnoreCase(String numeroSerie);
    boolean existsByNumeroSerieIgnoreCaseAndIdInstrumentoNot(String numeroSerie, Long idInstrumento);
    List<Instrumento> findByActivoTrueOrderByNombreAsc();
    List<Instrumento> findByTipoPruebaAndActivoTrueOrderByNombreAsc(String tipoPrueba);
}
