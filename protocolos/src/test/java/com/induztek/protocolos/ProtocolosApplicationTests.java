package com.induztek.protocolos;

import com.induztek.protocolos.model.Protocolo;
import com.induztek.protocolos.config.DataLoader;
import com.induztek.protocolos.repository.MedicionRepository;
import com.induztek.protocolos.repository.ProtocoloRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:protocolos-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"eureka.client.enabled=false",
		"jwt.secreto=protocolos-test-secret-key-that-is-at-least-32-bytes"
})
class ProtocolosApplicationTests {

	@Autowired
	private ProtocoloRepository protocoloRepository;

	@Autowired
	private MedicionRepository medicionRepository;

	@Autowired
	private DataLoader dataLoader;

	@Test
	void contextLoads() {
	}

	@Test
	void cargaProtocolosYMedicionesDelAnexoDeFormaIdempotente() {
		assertEquals(7, protocoloRepository.count());
		assertEquals(3, medicionRepository.count());

		Protocolo observado = protocoloRepository.findByNumeroProtocolo("PT-2026-0401").orElseThrow();
		assertEquals("OBSERVADO", observado.getResultado());
		assertEquals("REGISTRADO_EN_TERRENO", observado.getEstado());
		var medicion = medicionRepository.findByIdProtocoloOrderByIdMedicionAsc(observado.getIdProtocolo())
				.getFirst();
		assertEquals("6.100", medicion.getValor1());
		assertEquals("10.980", medicion.getValor2());
		assertEquals("1,80", medicion.getValor3());

		dataLoader.run();

		assertEquals(7, protocoloRepository.count());
		assertEquals(3, medicionRepository.count());
	}

	@Test
	@Transactional
	void protocoloSePersisteYSePuedeConsultarPorUuid() {
		String uuid = java.util.UUID.randomUUID().toString();
		Protocolo protocolo = new Protocolo();
		protocolo.setUuidSync(uuid);
		protocolo.setIdEquipo(25L);
		protocolo.setIdTecnico(30L);
		protocolo.setFechaHora(System.currentTimeMillis());
		protocolo.setTipoPrueba("AISLACION");
		protocolo.setResultado("APROBADO");
		protocolo.setEstado("REGISTRADO");
		protocoloRepository.save(protocolo);

		assertTrue(protocoloRepository.findByUuidSync(uuid).isPresent());
	}
}
