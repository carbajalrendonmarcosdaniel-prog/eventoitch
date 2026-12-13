package itch.tspw.security;

import javax.sql.DataSource;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.JdbcUserDetailsManager;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class DatabaseWebSecurity {

    // Encriptador de contraseñas BCrypt
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Administrador de usuarios basado en JDBC con las tablas del proyecto:
    // autenticacion (username, password_hash) -> usuario (estatus) y tipo_usuario (perfil / rol)
    @Bean
    public UserDetailsManager usuarios(DataSource dataSource) {
        JdbcUserDetailsManager users = new JdbcUserDetailsManager(dataSource);
        // Solo puede entrar si la cuenta y el usuario están activos (estatus = 1)
        users.setUsersByUsernameQuery(
                "SELECT a.username, a.password_hash, (a.estatus = 1 AND u.estatus = 1) " +
                "FROM autenticacion a " +
                "INNER JOIN usuario u ON u.id = a.usuario_id " +
                "WHERE a.username = ?");
        users.setAuthoritiesByUsernameQuery(
                "SELECT a.username, t.nombre FROM autenticacion a " +
                "INNER JOIN tipo_usuario t ON t.id = a.rol_id " +
                "WHERE a.username = ?");
        return users;
    }

    // Reglas de acceso y seguridad por URLs
    @Bean
    public SecurityFilterChain filtrosUsuarios(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                // Recursos estáticos públicos
                .requestMatchers("/assets/**", "/imagenes/**", "/favicon.ico").permitAll()

                // 0. Sin iniciar sesión: localhost (eventos presentes y futuros) y login
                .requestMatchers("/", "/login", "/error").permitAll()

                // 1. Administrador: Usuarios, Categorías, Espacios, Solicitudes, días habilitados y corregir asistencias
                .requestMatchers("/usuario/**", "/categoria/**", "/espacio/**", "/solicitud/**",
                        "/agenda/dias-habilitados", "/agenda/dias-habilitados/**",
                        "/asistencia/editar/**", "/asistencia/eliminar/**")
                    .hasAnyAuthority("ADMINISTRADOR")

                // 2. Organizador y Administrador: CRUD eventos, agenda, inscripciones, ver QR, asistencia manual,
                //    alerta de clima, notificaciones, reportes y constancias (define el % de asistencia)
                .requestMatchers("/evento/**", "/agenda/**", "/inscripcion/**", "/asistencia/**", "/clima/**",
                        "/notificacion/**", "/reporte/**", "/constancia/listaconstancia", "/constancia/generar",
                        "/constancia/eliminar/**")
                    .hasAnyAuthority("ORGANIZADOR", "ADMINISTRADOR")

                // 3. Docente: buscar y ver la asistencia de los alumnos
                .requestMatchers("/consulta/asistencia")
                    .hasAnyAuthority("DOCENTE", "ORGANIZADOR", "ADMINISTRADOR")

                // 4. Estudiante: inscribirse solo, cancelar y ver su asistencia
                .requestMatchers("/mi/inscribir/**", "/mi/cancelar/**", "/mi/asistencia")
                    .hasAnyAuthority("ESTUDIANTE")

                // Docente e Invitado: piden entrar a un evento (el administrador lo aprueba en Solicitudes)
                .requestMatchers("/mi/solicitar-inscripcion/**")
                    .hasAnyAuthority("DOCENTE", "INVITADO")

                // 5. Estudiante, Docente e Invitado: sus eventos inscritos y QR (1), constancias (3),
                //    notificaciones (5) y proponer organizar un evento (Mis solicitudes)
                .requestMatchers("/mi/**")
                    .hasAnyAuthority("ESTUDIANTE", "DOCENTE", "INVITADO")

                // Cualquier otra ruta requiere autenticación (perfil, PDF de constancia)
                .anyRequest().authenticated()
        )
        .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", true)
                .permitAll()
        )
        .logout(logout -> logout
                .logoutSuccessUrl("/login?logout")
                .permitAll()
        )
        // El PDF del reporte se muestra incrustado (iframe) dentro de la misma aplicación
        .headers(h -> h.frameOptions(f -> f.sameOrigin()));

        return http.build();
    }
}
