package com.tiza.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import com.tiza.model.entity.Usuario;
import com.tiza.repository.ConsultaRepository;
import com.tiza.repository.UsuarioRepository;

@SpringBootTest
@ActiveProfiles("dev")
class DataInitializerTest {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ConsultaRepository consultaRepository;

    @Autowired
    private DataInitializer dataInitializer;

    @Test
    void seedsOnePrincipalWithOneQueryAndIsIdempotent() {
        long usuariosAntes = usuarioRepository.count();
        long consultasAntes = consultaRepository.count();

        dataInitializer.run(); // segunda ejecución: no debe duplicar

        // Otras clases de prueba pueden compartir la BD en memoria, por eso se compara antes/después
        assertThat(usuarioRepository.count()).isEqualTo(usuariosAntes);
        assertThat(consultaRepository.count()).isEqualTo(consultasAntes);

        Usuario rector = usuarioRepository.findByEmail(DataInitializer.DEMO_EMAIL).orElseThrow();
        assertThat(rector.getRol()).isEqualTo(Usuario.ROL_USER);
        assertThat(rector.getPlan()).isEqualTo(Usuario.PLAN_BASICO);
        assertThat(rector.getFechaRegistro()).isNotNull();
        assertThat(new BCryptPasswordEncoder().matches(DataInitializer.DEMO_PASSWORD, rector.getPasswordHash()))
                .isTrue();

        assertThat(consultaRepository.findByUsuarioIdOrderByFechaCreacionDesc(rector.getId())).hasSize(1);
    }
}
