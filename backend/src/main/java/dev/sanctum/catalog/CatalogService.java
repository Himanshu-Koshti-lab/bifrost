package dev.sanctum.catalog;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import dev.sanctum.kube.KubeClient;
import dev.sanctum.kube.KubeProperties;
import tools.jackson.databind.JsonNode;

/**
 * Builds the cards: each catalogue entry plus its Deployment's version (image tag) and readiness. All Deployments are
 * read in parallel, and the whole answer is reused for a few seconds.
 */
@Service
public class CatalogService {

	private static final Logger log = LoggerFactory.getLogger(CatalogService.class);

	private final CatalogProperties catalog;

	private final KubeClient kube;

	private final Duration ttl;

	private final Clock clock;

	private volatile Snapshot last;

	@Autowired
	public CatalogService(CatalogProperties catalog, KubeClient kube, KubeProperties props) {
		this(catalog, kube, props, Clock.systemUTC());
	}

	CatalogService(CatalogProperties catalog, KubeClient kube, KubeProperties props, Clock clock) {
		this.catalog = catalog;
		this.kube = kube;
		this.ttl = Duration.ofSeconds(props.cacheSeconds());
		this.clock = clock;
	}

	public List<AppView> apps() {
		Snapshot s = last;
		Instant now = clock.instant();
		if (s != null && now.isBefore(s.at().plus(ttl))) {
			return s.apps();
		}
		List<AppView> fresh = load();
		last = new Snapshot(now, fresh);
		return fresh;
	}

	private List<AppView> load() {
		try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
			List<Future<AppView>> futures = catalog.apps().stream().map(app -> pool.submit(() -> view(app))).toList();
			return futures.stream().map(CatalogService::join).toList();
		}
	}

	private static AppView join(Future<AppView> f) {
		try {
			return f.get();
		}
		catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	AppView view(CatalogProperties.App app) {
		if (!app.inKubernetes()) {
			return AppView.of(app, "external", null, null, 0, 0, null, null);
		}
		try {
			return kube.deployment(app.namespace(), app.deployment())
				.map(d -> fromDeployment(app, d))
				.orElseGet(() -> AppView.of(app, "missing", null, null, 0, 0, null,
						"No deployment " + app.namespace() + "/" + app.deployment()));
		}
		catch (KubeClient.KubeException e) {
			log.warn("{}: {}", app.id(), e.getMessage());
			return AppView.of(app, "unknown", null, null, 0, 0, null, e.getMessage());
		}
	}

	static AppView fromDeployment(CatalogProperties.App app, JsonNode d) {
		int replicas = d.path("spec").path("replicas").asInt(1);
		int ready = d.path("status").path("readyReplicas").asInt(0);
		String image = image(app, d.path("spec").path("template").path("spec").path("containers"));
		String since = null;
		for (JsonNode c : d.path("status").path("conditions")) {
			if ("Available".equals(c.path("type").asString()) && "True".equals(c.path("status").asString())) {
				since = c.path("lastTransitionTime").asString(null);
			}
		}
		String state = replicas == 0 ? "stopped" : ready >= replicas ? "running" : ready > 0 ? "degraded" : "down";
		return AppView.of(app, state, version(image), image, ready, replicas, since, null);
	}

	/** The image of the container named in the catalogue, else the one named like the Deployment, else the first. */
	static String image(CatalogProperties.App app, JsonNode containers) {
		String wanted = app.container() == null || app.container().isBlank() ? app.deployment() : app.container();
		String first = null;
		for (JsonNode c : containers) {
			String img = c.path("image").asString(null);
			if (first == null) {
				first = img;
			}
			if (wanted.equals(c.path("name").asString())) {
				return img;
			}
		}
		return first;
	}

	/** ers:2.3.0 → 2.3.0; registry:5000/team/app:1.2@sha256:… → 1.2; no tag → latest. */
	static String version(String image) {
		if (image == null || image.isBlank()) {
			return null;
		}
		String ref = image.contains("@") ? image.substring(0, image.indexOf('@')) : image;
		int slash = ref.lastIndexOf('/');
		int colon = ref.lastIndexOf(':');
		return colon > slash ? ref.substring(colon + 1) : "latest";
	}

	private record Snapshot(Instant at, List<AppView> apps) {
	}
}
