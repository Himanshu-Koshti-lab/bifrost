package dev.bifrost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = { "BIFROST_APPS_FILE=src/test/resources/test-apps.yml",
		"BIFROST_HEIMDALL_CLIENT_SECRET=test-secret", "BIFROST_KUBE_URL=http://127.0.0.1:9" })
@AutoConfigureMockMvc
class SecurityTest {

	@Autowired
	MockMvc mvc;

	@Test
	void appsNeedASignIn() throws Exception {
		mvc.perform(get("/api/apps")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void healthAndOptionsArePublic() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk());
		mvc.perform(get("/api/auth/options")).andExpect(jsonPath("$.heimdall").value(true));
	}

	@Test
	void signInGoesToHeimdallWithPkce() throws Exception {
		String location = mvc.perform(get("/oauth2/authorization/heimdall"))
			.andExpect(status().is3xxRedirection())
			.andReturn()
			.getResponse()
			.getRedirectedUrl();
		assertThat(location).startsWith("http://localhost:8196/oauth2/authorize?")
			.contains("client_id=bifrost")
			.contains("code_challenge_method=S256");
	}

	@Test
	void logoutNeedsCsrf() throws Exception {
		mvc.perform(post("/api/auth/logout")).andExpect(status().isForbidden());
	}
}
