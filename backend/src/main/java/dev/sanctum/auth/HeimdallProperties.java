package dev.sanctum.auth;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * "Sign in with Heimdall" (OpenID Connect). On when {@code clientSecret} is set.
 * <p>
 * {@code issuer} is Heimdall's address as browsers see it and as every token's {@code iss} says (in kind:
 * http://localhost:8196, the port-forward). {@code url} is where Sanctum itself reaches Heimdall for tokens and keys (in
 * kind: the Service, since a pod cannot reach the laptop's localhost); blank means the issuer.
 * <p>
 * {@code allowed}: Heimdall account ids (sub) let in; empty lets in every Heimdall account.
 */
@ConfigurationProperties(prefix = "sanctum.heimdall")
public record HeimdallProperties(String issuer, String url, String clientId, String clientSecret, List<String> allowed) {

	public HeimdallProperties {
		issuer = trim(issuer == null || issuer.isBlank() ? "http://localhost:8196" : issuer);
		url = url == null || url.isBlank() ? issuer : trim(url);
		clientId = clientId == null || clientId.isBlank() ? "sanctum" : clientId.trim();
		allowed = allowed == null ? List.of() : allowed.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
	}

	public boolean enabled() {
		return clientSecret != null && !clientSecret.isBlank();
	}

	public boolean allows(String sub) {
		return allowed.isEmpty() || allowed.contains(sub);
	}

	private static String trim(String url) {
		return url.trim().replaceAll("/+$", "");
	}
}
