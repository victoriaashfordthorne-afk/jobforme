
package MbemX2.example.JobForMe.Security;

import MbemX2.example.JobForMe.Config.ManualPaymentProperties;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({
  JwtProperties.class,
  ManualPaymentProperties.class
})
@RequiredArgsConstructor
public class SecurityConfig {

  private final JwtAuthenticationFilter jwtAuthenticationFilter;

  private final CustomOAuth2UserService customOAuth2UserService;

  private final OAuth2AuthenticationSuccessHandler oauth2AuthenticationSuccessHandler;

  private final OAuth2AuthenticationFailureHandler oauth2AuthenticationFailureHandler;

  private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;

  private final RestAccessDeniedHandler restAccessDeniedHandler;

  @Bean
  public CorsConfigurationSource corsConfigurationSource(
    @Value("${app.frontend-url:http://localhost:4200}")
    String frontendUrl
  ) {

    CorsConfiguration configuration = new CorsConfiguration();

    configuration.setAllowedOrigins(
      List.of(frontendUrl.trim())
    );

    configuration.setAllowedMethods(List.of(
      "GET",
      "POST",
      "PUT",
      "PATCH",
      "DELETE",
      "OPTIONS"
    ));

    configuration.setAllowedHeaders(List.of(
      "Authorization",
      "Content-Type",
      "Accept",
      "Origin",
      "X-Requested-With"
    ));

    configuration.setExposedHeaders(List.of(
      "Authorization"
    ));

    configuration.setAllowCredentials(true);

    configuration.setMaxAge(3600L);

    UrlBasedCorsConfigurationSource source =
      new UrlBasedCorsConfigurationSource();

    source.registerCorsConfiguration("/**", configuration);

    return source;
  }

  @Bean
  public SecurityFilterChain securityFilterChain(
    HttpSecurity http,
    CorsConfigurationSource corsConfigurationSource
  ) throws Exception {

    http
      .cors(cors ->
        cors.configurationSource(corsConfigurationSource)
      )

      .csrf(AbstractHttpConfigurer::disable)

      .formLogin(AbstractHttpConfigurer::disable)
      .httpBasic(AbstractHttpConfigurer::disable)
      .logout(AbstractHttpConfigurer::disable)

      .sessionManagement(session ->
        session.sessionCreationPolicy(
          SessionCreationPolicy.IF_REQUIRED
        )
      )

      .exceptionHandling(exception -> exception
        .authenticationEntryPoint(restAuthenticationEntryPoint)
        .accessDeniedHandler(restAccessDeniedHandler)
      )

      .oauth2Login(oauth2 -> oauth2
        .userInfoEndpoint(userInfo ->
          userInfo.userService(customOAuth2UserService)
        )
        .successHandler(oauth2AuthenticationSuccessHandler)
        .failureHandler(oauth2AuthenticationFailureHandler)
      )

      .authorizeHttpRequests(auth -> auth

        .requestMatchers("/api/auth/**").permitAll()

        .requestMatchers(
          "/oauth2/**",
          "/login/oauth2/**"
        ).permitAll()

        .requestMatchers(
          "/swagger-ui/**",
          "/swagger-ui.html",
          "/v3/api-docs/**"
        ).permitAll()

        .requestMatchers("/actuator/health").permitAll()

        .anyRequest().authenticated()
      )

      .addFilterBefore(
        jwtAuthenticationFilter,
        UsernamePasswordAuthenticationFilter.class
      );

    return http.build();
  }
}
