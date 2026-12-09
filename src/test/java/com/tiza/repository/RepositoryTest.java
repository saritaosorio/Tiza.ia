package com.tiza.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import com.tiza.model.entity.Consulta;
import com.tiza.model.entity.Usuario;
import com.tiza.security.crypto.AesGcmEncryptor;
import com.tiza.security.crypto.EncryptionProperties;

/** {@code @DataJpaTest} no escanea componentes: se importa el cifrador (y su configuración) que usa el conversor JPA. */
@DataJpaTest
@Import(AesGcmEncryptor.class)
@EnableConfigurationProperties(EncryptionProperties.class)
class RepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ConsultaRepository consultaRepository;

    private Usuario nuevoUsuario(String email) {
        return new Usuario(email, "$2a$10$hash", "IE Prueba", Usuario.ROL_USER, Usuario.PLAN_AVANZADO);
    }

    @Test
    void findByEmailReturnsUserWithAutoPopulatedDate() {
        usuarioRepository.save(nuevoUsuario("a@ie.edu.co"));
        em.flush();
        em.clear();

        Usuario encontrado = usuarioRepository.findByEmail("a@ie.edu.co").orElseThrow();

        assertThat(encontrado.getId()).isNotNull();
        assertThat(encontrado.getPlan()).isEqualTo(Usuario.PLAN_AVANZADO);
        assertThat(encontrado.getFechaRegistro()).isNotNull();
        assertThat(usuarioRepository.findByEmail("noexiste@ie.edu.co")).isEmpty();
    }

    @Test
    void emailMustBeUnique() {
        usuarioRepository.saveAndFlush(nuevoUsuario("dup@ie.edu.co"));

        assertThatThrownBy(() -> usuarioRepository.saveAndFlush(nuevoUsuario("dup@ie.edu.co")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void consultasAreFilteredByUserAndOrderedNewestFirst() {
        Usuario u1 = usuarioRepository.save(nuevoUsuario("u1@ie.edu.co"));
        Usuario u2 = usuarioRepository.save(nuevoUsuario("u2@ie.edu.co"));

        Consulta antigua = new Consulta(u1, "pregunta antigua", "respuesta antigua");
        antigua.setFechaCreacion(LocalDateTime.of(2026, 1, 10, 9, 0));
        Consulta reciente = new Consulta(u1, "pregunta reciente", "respuesta reciente");
        reciente.setFechaCreacion(LocalDateTime.of(2026, 3, 5, 14, 30));
        consultaRepository.saveAll(List.of(antigua, reciente, new Consulta(u2, "otra", "otra")));
        em.flush();
        em.clear();

        List<Consulta> historial = consultaRepository.findByUsuarioIdOrderByFechaCreacionDesc(u1.getId());

        assertThat(historial).extracting(Consulta::getPrompt)
                .containsExactly("pregunta reciente", "pregunta antigua");
    }

    @Test
    void longTextIsStoredInTextColumns() {
        Usuario u = usuarioRepository.save(nuevoUsuario("largo@ie.edu.co"));
        String textoLargo = "x".repeat(20_000);
        Consulta c = consultaRepository.save(new Consulta(u, textoLargo, textoLargo));
        em.flush();
        em.clear();

        Consulta leida = consultaRepository.findById(c.getId()).orElseThrow();

        assertThat(leida.getPrompt()).hasSize(20_000);
        assertThat(leida.getRespuesta()).hasSize(20_000);
        assertThat(leida.getFechaCreacion()).isNotNull();
    }

    @Test
    void promptAndRespuestaAreEncryptedAtRest() {
        Usuario u = usuarioRepository.save(nuevoUsuario("cifrado@ie.edu.co"));
        Consulta c = consultaRepository.save(new Consulta(u, "Caso del estudiante Juan Pérez", "Activar protocolo tipo II"));
        em.flush();
        em.clear();

        Object[] raw = (Object[]) em.getEntityManager()
                .createNativeQuery("SELECT prompt, respuesta FROM consultas WHERE id = :id")
                .setParameter("id", c.getId())
                .getSingleResult();
        String promptEnBd = raw[0].toString();
        String respuestaEnBd = raw[1].toString();

        assertThat(promptEnBd).doesNotContain("Juan").matches("^[A-Za-z0-9+/]+=*$");
        assertThat(respuestaEnBd).doesNotContain("protocolo").matches("^[A-Za-z0-9+/]+=*$");

        Consulta leida = consultaRepository.findById(c.getId()).orElseThrow();
        assertThat(leida.getPrompt()).isEqualTo("Caso del estudiante Juan Pérez");
        assertThat(leida.getRespuesta()).isEqualTo("Activar protocolo tipo II");
    }
}
