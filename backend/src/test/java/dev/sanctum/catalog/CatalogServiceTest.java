package dev.sanctum.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.sanctum.catalog.CatalogProperties.App;
import dev.sanctum.kube.KubeClient;
import dev.sanctum.kube.KubeProperties;
import tools.jackson.databind.json.JsonMapper;

class CatalogServiceTest {

	private final JsonMapper json = JsonMapper.builder().build();

	private final App app = new App("ers", "ERS", "d", "http://localhost:8198", "product", "product-dev", "ers", null,
			"#d97706", "ERS");

	@Test
	void versionIsTheImageTag() {
		assertThat(CatalogService.version("ers:2.3.0")).isEqualTo("2.3.0");
		assertThat(CatalogService.version("registry:5000/team/app:1.2@sha256:abc")).isEqualTo("1.2");
		assertThat(CatalogService.version("registry:5000/team/app")).isEqualTo("latest");
		assertThat(CatalogService.version("hawkeye:flow-chain")).isEqualTo("flow-chain");
		assertThat(CatalogService.version(null)).isNull();
	}

	@Test
	void stateComesFromReadyReplicas() {
		assertThat(view(1, 1).state()).isEqualTo("running");
		assertThat(view(2, 1).state()).isEqualTo("degraded");
		assertThat(view(1, 0).state()).isEqualTo("down");
		assertThat(view(0, 0).state()).isEqualTo("stopped");
		AppView v = view(1, 1);
		assertThat(v.version()).isEqualTo("2.3.0");
		assertThat(v.since()).isEqualTo("2026-12-19T11:58:43Z");
	}

	@Test
	void unreachableKubernetesGivesUnknownNotAnError() {
		var kube = new KubeClient(new KubeProperties("http://127.0.0.1:9", 0), json);
		var service = new CatalogService(new CatalogProperties(List.of(app)), kube, new KubeProperties("x", 0));
		AppView v = service.apps().getFirst();
		assertThat(v.state()).isEqualTo("unknown");
		assertThat(v.message()).contains("not reachable");
	}

	private AppView view(int replicas, int ready) {
		var d = json.readTree("""
				{"spec":{"replicas":%d,"template":{"spec":{"containers":[
				  {"name":"pgaas-agent","image":"pgaas-agent:0.11.0"},{"name":"ers","image":"ers:2.3.0"}]}}},
				 "status":{"readyReplicas":%d,"conditions":[{"type":"Available","status":"True",
				  "lastTransitionTime":"2026-12-19T11:58:43Z"}]}}
				""".formatted(replicas, ready));
		return CatalogService.fromDeployment(app, d);
	}
}
