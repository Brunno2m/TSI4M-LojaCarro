package br.org.edu.ifrn.LojaCarro.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.RegexRequestMatcher;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;
import java.security.SecureRandom;
import java.util.Arrays;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Value("${app.jwt.secret-base64:}")
    private String segredo;

    @Autowired
    private Environment environment;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecretKey jwtSecretKey() {
        byte[] chave;
        if (segredo == null || segredo.isBlank()) {
            // Somente no perfil deploy (demonstração localhost): não bloquear
            // a aplicação por ausência de JWT_SECRET_BASE64.
            if (environment == null
                    || !Arrays.asList(environment.getActiveProfiles()).contains("deploy")) {
                throw new IllegalStateException(
                        "Configure JWT_SECRET_BASE64 com pelo menos 32 bytes em Base64.");
            }
            chave = new byte[32];
            new SecureRandom().nextBytes(chave);
            log.warn("JWT demo: chave temporaria gerada em memoria. Tokens expiram ao reiniciar. "
                    + "Use o iniciador AWS para preservar uma chave local entre execucoes.");
        } else {
            try {
                chave = Base64.getDecoder().decode(segredo);
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException("JWT_SECRET_BASE64 deve conter Base64 valido.", e);
            }
        }
        if (chave.length < 32) {
            throw new IllegalStateException("A chave JWT deve possuir pelo menos 32 bytes.");
        }
        return new SecretKeySpec(chave, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey chave) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chave));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey chave) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(chave)
                .macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("loja-carros"));
        return decoder;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("perfil");
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.POST, "/auth/cadastro", "/auth/login").permitAll()

                // Gestao de usuarios e veiculos da Semana 2.
                .requestMatchers("/carro/admin", "/carro/admin/**", "/carro/logs",
                        "/auth/clientes", "/auth/clientes/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/carro", "/carro/listarCarros").permitAll()
                .requestMatchers(new RegexRequestMatcher(
                        "^/carro/[0-9]+(?:/foto)?(?:\\?.*)?$", "GET")).permitAll()
                .requestMatchers(HttpMethod.POST, "/carro", "/carro/salvar").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/carro/{id}").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/carro/{id}").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/carro/{id}/vender").hasRole("ADMIN")

                // Semana 3 - consulta publica de disponibilidade.
                .requestMatchers(HttpMethod.GET, "/api/agendamentos/disponibilidade").permitAll()
                // O cliente cria e consulta somente suas proprias reservas.
                .requestMatchers(HttpMethod.POST, "/api/agendamentos").hasRole("CLIENTE")
                .requestMatchers(HttpMethod.GET, "/api/agendamentos/meus").hasRole("CLIENTE")
                // O administrador consulta todas as reservas, por data e veiculo.
                .requestMatchers(HttpMethod.GET, "/api/agendamentos/admin").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/agendamentos/{id}/iniciar",
                        "/api/agendamentos/{id}/concluir").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/agendamentos/{id}/cancelar")
                        .hasAnyRole("CLIENTE", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/agendamentos/{id}")
                        .hasAnyRole("CLIENTE", "ADMIN")

                // Endpoints Thymeleaf e REST legados permanecem bloqueados.
                .anyRequest().denyAll()
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt ->
                    jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }
}
