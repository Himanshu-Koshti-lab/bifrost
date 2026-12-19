package dev.bifrost.kube;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.Optional;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A very small read-only Kubernetes client: it only GETs single Deployments. Plain JDK HttpClient instead of a client
 * library, because that is all Bifrost needs.
 * <p>
 * In the cluster it uses the pod's service account: the token (re-read on every call, since Kubernetes rotates it)
 * and the cluster CA. What it may read is set by RBAC in deploy/ (get on Deployments in infra-dev and product-dev).
 * Locally it talks to {@code kubectl proxy}, which adds your own kubeconfig credentials.
 */
@Component
public class KubeClient {

	private static final Path SA = Path.of("/var/run/secrets/kubernetes.io/serviceaccount");

	private final KubeProperties props;

	private final JsonMapper json;

	private final HttpClient http;

	private final String base;

	public KubeClient(KubeProperties props, JsonMapper json) {
		this.props = props;
		this.json = json;
		var builder = HttpClient.newBuilder()
			// HTTP/1.1: kubectl proxy refuses the h2c upgrade the JDK client tries on plain http.
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(Duration.ofSeconds(3));
		if (props.inCluster() && Files.exists(SA.resolve("ca.crt"))) {
			builder.sslContext(clusterCa(SA.resolve("ca.crt")));
		}
		this.http = builder.build();
		this.base = props.inCluster() ? "https://kubernetes.default.svc" : props.url();
	}

	/** The Deployment, or empty when it does not exist. Throws when Kubernetes cannot be asked or says no. */
	public Optional<JsonNode> deployment(String namespace, String name) {
		var request = HttpRequest.newBuilder(URI.create(base + "/apis/apps/v1/namespaces/" + namespace + "/deployments/" + name))
			.timeout(Duration.ofSeconds(4))
			.header("Accept", "application/json")
			.GET();
		token().ifPresent(t -> request.header("Authorization", "Bearer " + t));
		HttpResponse<InputStream> response;
		try {
			response = http.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
		}
		catch (IOException e) {
			throw new KubeException("Kubernetes API not reachable at " + base + ": " + e.getMessage());
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new KubeException("interrupted");
		}
		try (InputStream body = response.body()) {
			return switch (response.statusCode()) {
				case 200 -> Optional.of(json.readTree(body));
				case 404 -> Optional.empty();
				case 401, 403 -> throw new KubeException("Kubernetes refused to show deployment " + namespace + "/" + name
						+ " (HTTP " + response.statusCode() + "): check Bifrost's RBAC");
				default -> throw new KubeException("Kubernetes answered HTTP " + response.statusCode());
			};
		}
		catch (IOException e) {
			throw new KubeException("Cannot read Kubernetes' answer: " + e.getMessage());
		}
	}

	private Optional<String> token() {
		if (!props.inCluster()) {
			return Optional.empty();
		}
		try {
			return Optional.of(Files.readString(SA.resolve("token")).trim());
		}
		catch (IOException e) {
			return Optional.empty();
		}
	}

	private static SSLContext clusterCa(Path caFile) {
		try (InputStream in = Files.newInputStream(caFile)) {
			KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
			store.load(null, null);
			int i = 0;
			for (var cert : CertificateFactory.getInstance("X.509").generateCertificates(in)) {
				store.setCertificateEntry("ca-" + i++, cert);
			}
			TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
			tmf.init(store);
			SSLContext ssl = SSLContext.getInstance("TLS");
			ssl.init(null, tmf.getTrustManagers(), null);
			return ssl;
		}
		catch (Exception e) {
			throw new IllegalStateException("Cannot load the cluster CA from " + caFile, e);
		}
	}

	public static class KubeException extends RuntimeException {

		public KubeException(String message) {
			super(message);
		}
	}
}
