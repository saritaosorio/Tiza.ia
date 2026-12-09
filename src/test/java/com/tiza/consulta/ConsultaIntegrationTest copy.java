package com.tiza.consulta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiza.ai.GeminiClient;
import com.tiza.ai.GeminiException;
import com.tiza.repository.ConsultaRepository;
import com.tiza.repository.UsuarioRepository;
import com.tiza.security.JwtTokenProvider;

/**
 * Hito 4: POST /api/chat, GET /api/consultas y servicio de los recursos estáticos.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ConsultaIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ConsultaRepository consultaRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private GeminiClient geminiClient;

    private String registerAndGetToken() throws Exception {
        String email = "rector-" + UUID.randomUUID() + "@ie.edu.co";
        String json = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "password": "ClaveSegura123", "institucion": "IE Hito 4"}
                """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.institucion").value("IE Hito 4"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).get("token").asText();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String chatBody(String prompt) {
        return "{\"prompt\": \"" + prompt + "\"}";
    }

    @Test
    void chatRequiresJwt() throws Exception {
        mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content(chatBody("Hola")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/consultas"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void chatPersistsQueryAndReturnsIt() throws Exception {
        String token = registerAndGetToken();
        when(geminiClient.generate(anyString())).thenReturn("Respuesta jurídica de prueba");

        mvc.perform(post("/api/chat")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(chatBody("  ¿Qué es la Ley 1620?  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.prompt").value("¿Qué es la Ley 1620?"))
                .andExpect(jsonPath("$.respuesta").value("Respuesta jurídica de prueba"))
                .andExpect(jsonPath("$.fechaCreacion").isString())
                .andExpect(jsonPath("$.usuario").doesNotExist());

        verify(geminiClient).generate("¿Qué es la Ley 1620?");
    }

    @Test
    void historyIsDescendingAndScopedToAuthenticatedUser() throws Exception {
        String tokenA = registerAndGetToken();
        String tokenB = registerAndGetToken();
        when(geminiClient.generate(anyString())).thenAnswer(inv -> "R: " + inv.getArgument(0));

        for (String prompt : new String[] {"Primera", "Segunda", "Tercera"}) {
            mvc.perform(post("/api/chat").header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                            .contentType(MediaType.APPLICATION_JSON).content(chatBody(prompt)))
                    .andExpect(status().isOk());
            Thread.sleep(5); // garantiza marcas de tiempo distintas
        }
        mvc.perform(post("/api/chat").header(HttpHeaders.AUTHORIZATION, bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON).content(chatBody("De otro usuario")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/consultas").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].prompt").value("Tercera"))
                .andExpect(jsonPath("$[0].respuesta").value("R: Tercera"))
                .andExpect(jsonPath("$[2].prompt").value("Primera"));

        mvc.perform(get("/api/consultas").header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].prompt").value("De otro usuario"));
    }

    @Test
    void geminiFailureReturns502AndPersistsNothing() throws Exception {
        String token = registerAndGetToken();
        when(geminiClient.generate(anyString())).thenThrow(new GeminiException("HTTP 500: detalle interno"));
        long before = consultaRepository.count();

        mvc.perform(post("/api/chat").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(chatBody("Consulta")))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value(containsString("no está disponible")))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(containsString("detalle interno"))));

        assertThat(consultaRepository.count()).isEqualTo(before);
    }

    @Test
    void blankPromptIsRejectedWithoutCallingGemini() throws Exception {
        String token = registerAndGetToken();

        mvc.perform(post("/api/chat").header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(chatBody("   ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.prompt").exists());

        verify(geminiClient, never()).generate(anyString());
    }

    @Test
    void validTokenForDeletedUserReturns401() throws Exception {
        String token = jwtTokenProvider.generateToken("fantasma@ie.edu.co", "ROLE_USER", "BASICO");
        assertThat(usuarioRepository.findByEmail("fantasma@ie.edu.co")).isEmpty();

        mvc.perform(get("/api/consultas").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staticFrontendIsPublic() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tiza.ia")));
        mvc.perform(get("/css/styles.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("#1e3a2f")));
        mvc.perform(get("/js/app.js"))
                .andExpect(status().isOk());
    }
}
