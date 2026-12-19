package dev.sanctum.kube;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param url the API server; blank means in-cluster (https://kubernetes.default.svc with the service account token)
 * @param cacheSeconds how long one answer is reused
 */
@ConfigurationProperties(prefix = "sanctum.kube")
public record KubeProperties(String url, Integer cacheSeconds) {

	public KubeProperties {
		url = url == null ? "" : url.trim().replaceAll("/+$", "");
		cacheSeconds = cacheSeconds == null || cacheSeconds < 0 ? 5 : cacheSeconds;
	}

	public boolean inCluster() {
		return url.isEmpty();
	}
}
