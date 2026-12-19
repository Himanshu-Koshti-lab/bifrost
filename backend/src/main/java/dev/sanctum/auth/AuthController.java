package dev.sanctum.auth;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	/** The signed-in person as the UI shows them. {@code open}: no sign-in configured (development). */
	public record Me(String sub, String name, String username, String email, boolean open) {
	}

	private final AuthProperties auth;

	private final HeimdallProperties heimdall;

	public AuthController(AuthProperties auth, HeimdallProperties heimdall) {
		this.auth = auth;
		this.heimdall = heimdall;
	}

	/** Sets the XSRF-TOKEN cookie (reading the token makes Spring write it). */
	@GetMapping("/csrf")
	Map<String, String> csrf(CsrfToken token) {
		return Map.of("header", token.getHeaderName());
	}

	/** What the sign-in page needs: whether Heimdall is on, and where it is (for "Sign out of Heimdall too"). */
	@GetMapping("/options")
	Map<String, Object> options() {
		return Map.of("heimdall", heimdall.enabled(), "open", !heimdall.enabled() && auth.open(), "issuer",
				heimdall.issuer());
	}

	@GetMapping("/me")
	ResponseEntity<?> me(Authentication authentication) {
		if (authentication != null && authentication.getPrincipal() instanceof OidcUser u) {
			String name = u.getFullName() != null ? u.getFullName() : u.getPreferredUsername();
			return ResponseEntity.ok(new Me(u.getSubject(), name, u.getPreferredUsername(), u.getEmail(), false));
		}
		if (!heimdall.enabled() && auth.open()) {
			return ResponseEntity.ok(new Me("dev", "Developer", "dev", null, true));
		}
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Sign in first"));
	}

	/**
	 * Ends only Sanctum's session, as with "Sign in with Google": the person stays signed in to Heimdall and the other
	 * apps.
	 */
	@PostMapping("/logout")
	ResponseEntity<Void> logout(HttpServletRequest request) {
		var session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		SecurityContextHolder.clearContext();
		return ResponseEntity.noContent().build();
	}
}
