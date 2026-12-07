package com.induztek.protocolos.repository;

import com.induztek.protocolos.model.Protocolo;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProtocoloRepository extends JpaRepository<Protocolo, Long> {
    Optional<Protocolo> findByNumeroProtocolo(String numeroProtocolo);
    List<Protocolo> findByIdEquipoOrderByIdProtocoloDesc(Long idEquipo);
    List<Protocolo> findByIdEquipoInOrderByIdProtocoloDesc(List<Long> idsEquipos);
    List<Protocolo> findByIdTecnicoOrderByIdProtocoloDesc(Long idTecnico);
    List<Protocolo> findByIdVisitaOrderByIdProtocoloDesc(Long idVisita);
    boolean existsByUuidSync(String uuidSync);
    java.util.Optional<Protocolo> findByUuidSync(String uuidSync);
}