package com.induztek.protocolos.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "protocolos")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Protocolo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idProtocolo;

    @Column(name = "numero_protocolo", unique = true, length = 50)
    private String numeroProtocolo;

    @Column(name = "id_visita")
    private Long idVisita;

    @Column(name = "uuid_sync", length = 36, unique = true)
    private String uuidSync;

    @NotNull(message = "El ID del equipo es obligatorio")
    private Long idEquipo;

    @NotNull(message = "El ID del técnico es obligatorio")
    private Long idTecnico;

    @NotNull(message = "La fecha y hora son obligatorias")
    private Long fechaHora;

    @Column(name = "temperatura_c")
    private Double temperaturaC;

    @Column(name = "humedad_pct")
    private Double humedadPct;

    @NotBlank(message = "El tipo de prueba es obligatorio")
    private String tipoPrueba;

    private Double atBt;
    private Double atTierra;
    private Double btTierra;
    private Double indicePolarizacion;

    @NotBlank(message = "El resultado es obligatorio")
    private String resultado; // APROBADO, RECHAZADO, OBSERVACION

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    @NotBlank(message = "El estado es obligatorio")
    private String estado; // BORRADOR, FORMALIZADO

    @Lob
    @Column(columnDefinition = "LONGBLOB")
    private byte[] foto;

    @Column(name = "resultado_global", length = 20)
    private String resultadoGlobal;

    @Column(name = "motivo_observacion", columnDefinition = "TEXT")
    private String motivoObservacion;

    @Column(name = "id_usuario_formaliza")
    private Long idUsuarioFormaliza;

    @Column(name = "fecha_formalizacion")
    private Long fechaFormalizacion;

    @Column(name = "evidencia_equipo", columnDefinition = "LONGBLOB")
    private byte[] evidenciaEquipo;
}