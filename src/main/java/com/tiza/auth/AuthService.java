package com.tiza.auth;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tiza.auth.dto.AuthResponse;
import com.tiza.auth.dto.LoginRequest;
import com.tiza.auth.dto.RegisterRequest;
import com.tiza.model.entity.Usuario;
import com.tiza.repository.UsuarioRepository;
import com.tiza.security.JwtTokenProvider;

/**
 * Registro e inicio de sesión. Los emails se normalizan (trim + minúsculas) antes de
 * guardarlos o buscarlos, para que "Rector@IE.edu.co" y "rector@ie.edu.co" sean la misma cuenta.
 */
@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager, JwtTokenProvider jwtTokenProvider) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (usuarioRepository.findByEmail(email).isPresent()) {
            throw new EmailAlreadyRegisteredException(email);
        }

        Usuario usuario = new Usuario(
                email,
                passwordEncoder.encode(request.password()),
                request.institucion().trim(),
                Usuario.ROL_USER,
                Usuario.PLAN_BASICO);

        try {
            usuario = usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            // Registro concurrente con el mismo email: la restricción UNIQUE lo detecta
            throw new EmailAlreadyRegisteredException(email);
        }

        return toAuthResponse(usuario);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());

        // Lanza BadCredentialsException si el email no existe o la contraseña no coincide
        authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));
        return toAuthResponse(usuario);
    }

    private AuthResponse toAuthResponse(Usuario usuario) {
        String token = jwtTokenProvider.generateToken(usuario.getEmail(), usuario.getRol(), usuario.getPlan());
        return AuthResponse.bearer(token, usuario.getEmail(), usuario.getInstitucion(), usuario.getRol(),
                usuario.getPlan());
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
