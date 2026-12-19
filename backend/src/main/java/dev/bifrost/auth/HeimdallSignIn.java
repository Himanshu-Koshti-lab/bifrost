package dev.bifrost.auth;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

/**
 * "Sign in with Heimdall": Bifrost is a confidential client (secret + PKCE) and uses Spring Security's oauth2Login for
 * the protocol (state, nonce, code exchange, ID token signature and issuer). After sign-in the person's Heimdall
 * identity sits in Bifrost's HTTP session (cookie BIFROST_SESSION); there is no database.
 * <p>
 * The client registration is built here instead of from discovery, because browsers and Bifrost reach Heimdall at
 * different addresses in kind, and so Bifrost starts even when Heimdall is down.
 */
final class HeimdallSignIn {

	static final String REGISTRATION_ID = "heimdall";

	private static final Logger log = LoggerFactory.getLogger(HeimdallSignIn.class);

	private HeimdallSignIn() {
	}

	static ClientRegistrationRepository registrations(HeimdallProperties p) {
		return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId(REGISTRATION_ID)
			.clientName("Heimdall")
			.clientId(p.clientId())
			.clientSecret(p.clientSecret())
			.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
			.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
			.clientSettings(ClientRegistration.ClientSettings.builder().requireProofKey(true).build())
			.redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
			.scope("openid", "profile", "email")
			.issuerUri(p.issuer())
			.authorizationUri(p.issuer() + "/oauth2/authorize")
			.tokenUri(p.url() + "/oauth2/token")
			.jwkSetUri(p.url() + "/oauth2/jwks")
			// No user-info URI: the ID token already carries name and email.
			.userNameAttributeName("sub")
			.build());
	}

	/** Lets an account in only when it is on the allowed list (or the list is empty). */
	static OAuth2UserService<OidcUserRequest, OidcUser> users(HeimdallProperties p) {
		OidcUserService oidc = new OidcUserService();
		return request -> {
			OidcUser user = oidc.loadUser(request);
			if (!p.allows(user.getSubject())) {
				log.warn("Heimdall account {} ({}) is not on BIFROST_HEIMDALL_ALLOWED", user.getSubject(), user.getEmail());
				throw new OAuth2AuthenticationException(new OAuth2Error("not_allowed", user.getSubject(), null));
			}
			log.info("'{}' signed in with Heimdall", user.getPreferredUsername());
			return user;
		};
	}

	/** Back to the sign-in page with {@code ?signin=not-allowed&sub=…}, {@code cancelled} or {@code failed}. */
	static AuthenticationFailureHandler failure() {
		return (req, res, ex) -> {
			String target = "/?signin=failed";
			if (ex instanceof OAuth2AuthenticationException o) {
				String code = o.getError().getErrorCode();
				if ("not_allowed".equals(code)) {
					target = "/?signin=not-allowed&sub="
							+ URLEncoder.encode(o.getError().getDescription(), StandardCharsets.UTF_8);
				}
				else if ("access_denied".equals(code)) {
					target = "/?signin=cancelled";
				}
				else {
					log.warn("Heimdall sign-in failed: {}", ex.getMessage());
				}
			}
			var session = req.getSession(false);
			if (session != null) {
				session.invalidate();
			}
			res.sendRedirect(req.getContextPath() + target);
		};
	}
}
