package com.tiza.consulta;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tiza.ai.GeminiClient;
import com.tiza.consulta.dto.ConsultaResponse;
import com.tiza.model.entity.Consulta;
import com.tiza.model.entity.Usuario;
import com.tiza.repository.ConsultaRepository;
import com.tiza.repository.UsuarioRepository;

/**
 * Consultas legales: envío a Gemini, persistencia e historial por usuario.
 */
@Service
public class ConsultaService {

    private final UsuarioRepository usuarioRepository;
    private final ConsultaRepository consultaRepository;
    private final GeminiClient geminiClient;

    public ConsultaService(UsuarioRepository usuarioRepository, ConsultaRepository consultaRepository,
            GeminiClient geminiClient) {
        this.usuarioRepository = usuarioRepository;
        this.consultaRepository = consultaRepository;
        this.geminiClient = geminiClient;
    }

    /**
     * Envía el prompt a Gemini y guarda la consulta con su respuesta.
     * <p>
     * Deliberadamente sin {@code @Transactional}: la llamada a Gemini puede tardar decenas de
     * segundos y no debe retener una conexión de base de datos. Si Gemini falla se propaga
     * {@link com.tiza.ai.GeminiException} y no se guarda nada (la respuesta es obligatoria).
     */
    public ConsultaResponse crear(String email, String prompt) {
        Usuario usuario = buscarUsuario(email);
        String pregunta = prompt.trim();
        String respuesta = geminiClient.generate(pregunta);
        Consulta guardada = consultaRepository.save(new Consulta(usuario, pregunta, respuesta));
        return ConsultaResponse.from(guardada);
    }

    /** Historial del usuario, de la más reciente a la más antigua. */
    @Transactional(readOnly = true)
    public List<ConsultaResponse> historial(String email) {
        Usuario usuario = buscarUsuario(email);
        return consultaRepository.findByUsuarioIdOrderByFechaCreacionDesc(usuario.getId()).stream()
                .map(ConsultaResponse::from)
                .toList();
    }

    private Usuario buscarUsuario(String email) {
        return usuarioRepository.findByEmail(email).orElseThrow(SesionInvalidaException::new);
    }
}
