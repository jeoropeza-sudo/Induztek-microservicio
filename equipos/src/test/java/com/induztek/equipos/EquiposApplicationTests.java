package com.induztek.equipos;

import com.induztek.equipos.model.Equipo;
import com.induztek.equipos.config.DataLoader;
import com.induztek.equipos.repository.EquipoRepository;
import com.induztek.equipos.repository.InstalacionRepository;
import com.induztek.equipos.repository.VisitaEquipoRepository;
import com.induztek.equipos.repository.VisitaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:equipos-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"eureka.client.enabled=false",
		"jwt.secreto=equipos-test-secret-key-that-is-at-least-32-bytes"
})
class EquiposApplicationTests {

	@Autowired
	private EquipoRepository equipoRepository;

	@Autowired
	private InstalacionRepository instalacionRepository;

	@Autowired
	private VisitaRepository visitaRepository;

	@Autowired
	private VisitaEquipoRepository visitaEquipoRepository;

	@Autowired
	private DataLoader dataLoader;

	@Test
	void contextLoads() {
	}

	@Test
	void cargaDatosDelAnexoDeFormaCompletaEIdempotente() {
		assertEquals(9, instalacionRepository.count());
		assertEquals(12, equipoRepository.count());
		assertEquals(2, visitaRepository.count());
		assertEquals(3, visitaEquipoRepository.count());

		Equipo cable = equipoRepository.findByIdInstalacionAndTagIgnoreCase(9L, "CAB-MT-02").orElseThrow();
		assertEquals(240.0, cable.getSeccionMm2());
		assertEquals(180.0, cable.getLongitudM());
		assertNull(cable.getIdCliente());

		dataLoader.run();

		assertEquals(9, instalacionRepository.count());
		assertEquals(12, equipoRepository.count());
		assertEquals(2, visitaRepository.count());
		assertEquals(3, visitaEquipoRepository.count());
	}

	@Test
	@Transactional
	void equipoSePersisteYSePuedeConsultarPorInstalacion() {
		Equipo equipo = new Equipo();
		equipo.setCodigo("EQ-" + java.util.UUID.randomUUID());
		equipo.setTag("TAG-" + java.util.UUID.randomUUID());
		equipo.setTipo("Celda MT");
		equipo.setIdInstalacion(25L);
		equipo.setIdCliente(30L);
		equipoRepository.save(equipo);

		assertTrue(equipoRepository.findByIdInstalacion(25L)
				.stream()
				.anyMatch(registro -> equipo.getTag().equals(registro.getTag())));
	}
}
