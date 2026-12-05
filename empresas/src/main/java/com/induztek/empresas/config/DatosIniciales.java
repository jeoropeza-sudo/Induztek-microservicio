package com.induztek.empresas.config;

import com.induztek.empresas.model.Empresa;
import com.induztek.empresas.repository.EmpresaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DatosIniciales implements CommandLineRunner {

    private final EmpresaRepository empresaRepository;

    @Override
    public void run(String... args) {
        if (empresaRepository.count() == 0) {
            empresaRepository.saveAll(List.of(
                    Empresa.builder().nombre("Induztek Ingeniería SpA").rut("76.123.456-7").giro("Ingeniería eléctrica").direccion("Av. Providencia 1234, Providencia").contactoNombre("Contacto Induztek").contactoCorreo("contacto@induztek.cl").contactoTelefono("+56911112222").build(),
                    Empresa.builder().nombre("Industrias Aurora S.A.").rut("76.234.567-8").giro("Manufactura").direccion("Camino Los Maitenes 1200, Lampa").contactoNombre("Contacto Aurora").contactoCorreo("contacto@aurora.cl").contactoTelefono("+56933334444").build(),
                    Empresa.builder().nombre("Envases del Sur S.A.").rut("76.345.678-9").giro("Envases").direccion("Ruta 5 Sur Km 1020, Puerto Montt").contactoNombre("Contacto Envases").contactoCorreo("contacto@envases.cl").contactoTelefono("+56955556666").build()
            ));
        }
        List.of(
                Empresa.builder().nombre("Envasadora del Pacífico S.A.").rut("76.482.915-8").giro("Agroindustria").direccion("Sector industrial, Lampa").contactoNombre("Marcela Fuentes Rojas").contactoCorreo("mfuentes@envpacifico.ejemplo").contactoTelefono("+56900000101").build(),
                Empresa.builder().nombre("Sanitaria Valle Central S.A.").rut("96.731.540-0").giro("Servicios sanitarios").direccion("Sector rural poniente, San Bernardo").contactoNombre("Jorge Arancibia Leiva").contactoCorreo("jarancibia@svcentral.ejemplo").contactoTelefono("+56900000102").build(),
                Empresa.builder().nombre("Minera Cerro Alto SpA").rut("77.105.362-9").giro("Minería").direccion("Faena Til Til").contactoNombre("Patricio Navarro Soto").contactoCorreo("pnavarro@cerroalto.ejemplo").contactoTelefono("+56900000103").build(),
                Empresa.builder().nombre("Clínica Los Aromos Ltda.").rut("76.903.218-5").giro("Salud").direccion("Zona urbana, La Florida").contactoNombre("Carolina Méndez Pizarro").contactoCorreo("cmendez@losaromos.ejemplo").contactoTelefono("+56900000104").build(),
                Empresa.builder().nombre("Cementos Lomas Blancas S.A.").rut("99.524.170-6").giro("Construcción").direccion("Sector precordillera, Puente Alto").contactoNombre("Luis Bravo Castillo").contactoCorreo("lbravo@lomasblancas.ejemplo").contactoTelefono("+56900000105").build(),
                Empresa.builder().nombre("Data Center Andes Norte SpA").rut("78.214.635-1").giro("Tecnología").direccion("Parque empresarial, Huechuraba").contactoNombre("Felipe Órdenes Vera").contactoCorreo("fordenes@andesnorte.ejemplo").contactoTelefono("+56900000106").build()
        ).forEach(this::guardarSiNoExiste);
    }

    private void guardarSiNoExiste(Empresa empresa) {
        if (!empresaRepository.existsByNombreIgnoreCase(empresa.getNombre())) {
            empresaRepository.save(empresa);
        }
    }
}