package dev.sanctum.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Who may call what: the UI's files, the sign-in endpoints and health probes are public; /api/** needs a Heimdall
 * sign-in (or nothing at all with SANCTUM_OPEN=true, for development). CSRF uses the double-submit cookie
 * (XSRF-TOKEN cookie, X-XSRF-TOKEN header), as in the other apps.
 */
@Configuration
public class SecurityConfig {

	private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

	@Bean
	SecurityFilterChain api(HttpSecurity http, AuthProperties auth, HeimdallProperties heimdall) throws Exception {
		if (!heimdall.enabled() && !auth.open()) {
			throw new IllegalStateException("No sign-in configured: set SANCTUM_HEIMDALL_CLIENT_SECRET (Sign in with "
					+ "Heimdall), or SANCTUM_OPEN=true for local development only");
		}
		http.csrf(c -> c.spa())
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.requestCache(AbstractHttpConfigurer::disable)
			.exceptionHandling(e -> e
				.authenticationEntryPoint((req, res, ex) -> json(res, HttpServletResponse.SC_UNAUTHORIZED, "Sign in first"))
				.accessDeniedHandler((req, res, ex) -> json(res, HttpServletResponse.SC_FORBIDDEN,
						"Forbidden (reload the page if it was open for a long time)")));
		if (heimdall.enabled()) {
			http.authorizeHttpRequests(a -> a
				.requestMatchers("/api/auth/**", "/actuator/health", "/actuator/health/**")
				.permitAll()
				.requestMatchers("/api/**", "/actuator/**")
				.authenticated()
				.anyRequest()
				.permitAll());
			// GET /oauth2/authorization/heimdall starts it, Heimdall comes back to /login/oauth2/code/heimdall, then
			// the person lands on /, or on /?signin=... when it did not work.
			http.oauth2Login(o -> o.loginPage("/")
				.clientRegistrationRepository(HeimdallSignIn.registrations(heimdall))
				.userInfoEndpoint(u -> u.oidcUserService(HeimdallSignIn.users(heimdall)))
				.defaultSuccessUrl("/", true)
				.failureHandler(HeimdallSignIn.failure()));
		}
		else {
			log.warn("SANCTUM_OPEN=true: no sign-in, anyone who reaches Sanctum sees the portal (development only)");
			http.authorizeHttpRequests(a -> a.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info")
				.permitAll()
				.requestMatchers("/actuator/**")
				.denyAll()
				.anyRequest()
				.permitAll());
		}
		return http.build();
	}

	/** Only so Spring Boot does not create its default in-memory user. */
	@Bean
	UserDetailsService noUserDetails() {
		return username -> {
			throw new UsernameNotFoundException("Sign in with Heimdall");
		};
	}

	private static void json(HttpServletResponse res, int status, String message) throws java.io.IOException {
		res.setStatus(status);
		res.setContentType(MediaType.APPLICATION_JSON_VALUE);
		res.getWriter().write("{\"message\":\"" + message.replace("\"", "'") + "\"}");
	}
}
