package com.tiza.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiza.ai.GeminiClient;
import com.tiza.model.entity.Usuario;
import com.tiza.repository.UsuarioRepository;
import com.tiza.security.JwtTokenProvider;

/**
 * Prueba de extremo a extremo de registro, login y protección JWT.
 * GeminiClient se simula para no depender de la red ni de GEMINI_API_KEY.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthSecurityIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private GeminiClient geminiClient;

    private static String uniqueEmail() {
        return "rector-" + UUID.randomUUID() + "@ie.edu.co";
    }

    private MvcResult register(String email, String password) throws Exception {
        String body = """
                {"email": "%s", "password": "%s", "institucion": "IE Prueba"}
                """.formatted(email, password);
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn();
    }

    private String loginBody(String email, String password) {
        return """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
    }

    @Test
    void registerCreatesBasicUserWithHashedPasswordAndReturnsJwt() throws Exception {
        String email = uniqueEmail();

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "password": "ClaveSegura123", "institucion": "IE Prueba"}
                """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value(not(emptyOrNullString())))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.rol").value("ROLE_USER"))
                .andExpect(jsonPath("$.plan").value("BASICO"));

        Usuario saved = usuarioRepository.findByEmail(email).orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo("ClaveSegura123");
    }

    @Test
    void registerNormalizesEmailAndRejectsDuplicates() throws Exception {
        String email = uniqueEmail();
        assertThat(register(email.toUpperCase(), "ClaveSegura123").getResponse().getStatus()).isEqualTo(201);
        assertThat(usuarioRepository.findByEmail(email)).isPresent();

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "password": "OtraClave123", "institucion": "IE Otra"}
                """.formatted(email)))
                .andExpect(status().isConflict());
    }

    @Test
    void registerValidatesInput() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "no-es-email", "password": "corta", "institucion": ""}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.institucion").exists());

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{malformado"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginReturnsJwtForValidCredentials() throws Exception {
        String email = uniqueEmail();
        register(email, "ClaveSegura123");

        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, "ClaveSegura123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.rol").value("ROLE_USER"))
                .andExpect(jsonPath("$.plan").value("BASICO"))
                .andReturn();

        String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        assertThat(jwtTokenProvider.getEmailFromToken(token)).isEqualTo(email);
    }

    @Test
    void loginWorksForSeededPrincipal() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("rector@colegiodemo.edu.co", "Tiza2026*")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("rector@colegiodemo.edu.co"));
    }

    @Test
    void loginRejectsWrongPasswordAndUnknownUserWithSameMessage() throws Exception {
        String email = uniqueEmail();
        register(email, "ClaveSegura123");

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, "ClaveIncorrecta")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email o contraseña incorrectos"));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(uniqueEmail(), "ClaveSegura123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email o contraseña incorrectos"));
    }

    @Test
    void protectedEndpointRequiresValidBearerToken() throws Exception {
        when(geminiClient.generate(anyString())).thenReturn("Respuesta simulada de Gemini");
        when(geminiClient.model()).thenReturn("gemini-test");
        String prompt = "{\"prompt\": \"¿Qué es el PEI?\"}";

        // Sin token -> 401
        mvc.perform(post("/api/dev/gemini").contentType(MediaType.APPLICATION_JSON).content(prompt))
                .andExpect(status().isUnauthorized());

        // Token inválido -> 401
        mvc.perform(post("/api/dev/gemini").contentType(MediaType.APPLICATION_JSON).content(prompt)
                        .header("Authorization", "Bearer token.invalido.xyz"))
                .andExpect(status().isUnauthorized());

        // Token válido -> 200 con la respuesta de la IA
        String email = uniqueEmail();
        JsonNode auth = objectMapper.readTree(register(email, "ClaveSegura123").getResponse().getContentAsString());
        mvc.perform(post("/api/dev/gemini").contentType(MediaType.APPLICATION_JSON).content(prompt)
                        .header("Authorization", "Bearer " + auth.get("token").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Respuesta simulada de Gemini"))
                .andExpect(jsonPath("$.model").value("gemini-test"));
    }

    @Test
    void chatNamespaceIsProtected() throws Exception {
        mvc.perform(get("/api/chat/cualquier-cosa")).andExpect(status().isUnauthorized());
    }

    @Test
    void h2ConsoleIsPublicAndFramable() throws Exception {
        MvcResult result = mvc.perform(get("/h2-console/")).andReturn();

        assertThat(result.getResponse().getStatus()).isNotIn(401, 403);
        assertThat(result.getResponse().getHeader("X-Frame-Options")).isNull();
    }
}
