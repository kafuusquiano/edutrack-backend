package com.edutrack.config;

import com.edutrack.security.jwt.JwtAuthFilter;
import com.edutrack.security.FiltroPlataforma;
import com.edutrack.security.jwt.JwtEntryPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@RequiredArgsConstructor
@EnableMethodSecurity       
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final JwtEntryPoint jwtEntryPoint;

    @Value("${app.cors.origins}")
    private String allowedOrigins;

    // Credenciales para leer las métricas de /actuator (Prometheus, Grafana o un script). Vacías = solo health e info
    @Value("${app.monitoreo.usuario:}")
    private String monitoreoUsuario;

    @Value("${app.monitoreo.password:}")
    private String monitoreoPassword;

    /**
     * Cadena propia para /actuator, separada de la del JWT: las herramientas de monitoreo no pueden renovar un token
     * de sesión, así que leen las métricas con HTTP Basic y un usuario que solo existe para eso (no es un usuario
     * de EduTrack ni toca la base de datos). health e info siguen públicos para UptimeRobot y Render.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain actuatorFilterChain(HttpSecurity http, PasswordEncoder encoder) throws Exception {
        boolean conCredenciales = !monitoreoUsuario.isBlank() && !monitoreoPassword.isBlank();
        http
            .securityMatcher("/actuator/**")
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sess -> sess.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll();
                if (conCredenciales) auth.anyRequest().hasRole("MONITOREO");
                else auth.anyRequest().denyAll();
            })
            .httpBasic(Customizer.withDefaults());
        if (conCredenciales) {
            UserDetails monitor = User.withUsername(monitoreoUsuario)
                    .password(encoder.encode(monitoreoPassword))
                    .roles("MONITOREO")
                    .build();
            DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(new InMemoryUserDetailsManager(monitor));
            proveedor.setPasswordEncoder(encoder);
            http.authenticationManager(new ProviderManager(proveedor));
        }
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // Usa el bean corsConfigurationSource definido abajo
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .exceptionHandling(ex -> ex.authenticationEntryPoint(jwtEntryPoint))
            .sessionManagement(sess -> sess.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Preflight de CORS: no lleva token, debe pasar siempre
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                .requestMatchers(
                    // Despacho interno de errores: sin esto un 403/404 llega al cliente como 401 (y cierra la sesión)
                    "/error",
                    "/api/auth/**",
                    "/api/public/**",
                    // Apertura del WebSocket: se autentica con el JWT en el CONNECT de STOMP (AutenticacionWebSocket)
                    "/ws",
                    "/actuator/health",
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/v3/api-docs/**",
                    "/webjars/**"
                ).permitAll()

                // El asistente solo es accesible para estudiantes
                .requestMatchers("/api/asistente/**").hasRole("ESTUDIANTE")

                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            // Se crea aquí (no como @Component) para que solo corra dentro de la cadena de seguridad
            .addFilterAfter(new FiltroPlataforma(), JwtAuthFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        // Orígenes desde CORS_ORIGINS (separados por coma)
        config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(o -> !o.isEmpty())
                .toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}