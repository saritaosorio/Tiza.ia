package com.tiza.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.tiza.model.entity.Consulta;
import com.tiza.model.entity.Usuario;
import com.tiza.repository.ConsultaRepository;
import com.tiza.repository.UsuarioRepository;

/**
 * Datos de ejemplo para el perfil {@code dev}: un rector y una consulta.
 * Es idempotente: si el usuario ya existe no inserta nada.
 */
@Component
@Profile("dev")
public class DataInitializer implements CommandLineRunner {

    static final String DEMO_EMAIL = "rector@colegiodemo.edu.co";
    static final String DEMO_PASSWORD = "Tiza2026*";

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UsuarioRepository usuarioRepository;
    private final ConsultaRepository consultaRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UsuarioRepository usuarioRepository, ConsultaRepository consultaRepository,
            PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.consultaRepository = consultaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (usuarioRepository.findByEmail(DEMO_EMAIL).isPresent()) {
            log.info("DataInitializer: datos de ejemplo ya presentes, no se insertan");
            return;
        }

        Usuario rector = usuarioRepository.save(new Usuario(
                DEMO_EMAIL,
                passwordEncoder.encode(DEMO_PASSWORD),
                "Institución Educativa Colegio Demo",
                Usuario.ROL_USER,
                Usuario.PLAN_BASICO));

        consultaRepository.save(new Consulta(
                rector,
                "¿Qué debe contener el manual de convivencia según la Ley 1620 de 2013?",
                "Según la Ley 1620 de 2013 y el Decreto 1965 de 2013, el manual de convivencia debe "
                        + "identificar las situaciones que afectan la convivencia escolar (tipos I, II y III), "
                        + "definir los protocolos de atención para cada tipo, establecer las pautas y acuerdos "
                        + "de convivencia, y articularse con la Ruta de Atención Integral. Esta orientación no "
                        + "sustituye la asesoría de un abogado."));

        log.info("DataInitializer: insertado usuario de ejemplo {} (id={}) con 1 consulta",
                rector.getEmail(), rector.getId());
    }
}
