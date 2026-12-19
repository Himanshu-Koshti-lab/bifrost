package dev.sanctum.catalog;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The apps Sanctum shows, in order (deploy/base/apps.yml).
 *
 * @param apps one entry per app; see {@link App}
 */
@ConfigurationProperties(prefix = "sanctum")
public record CatalogProperties(List<App> apps) {

	private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");

	public CatalogProperties {
		apps = apps == null ? List.of() : List.copyOf(apps);
		long ids = apps.stream().map(App::id).distinct().count();
		if (ids != apps.size()) {
			throw new IllegalArgumentException("sanctum.apps: every app needs its own id");
		}
	}

	/**
	 * One app on the portal.
	 *
	 * @param id short unique id, e.g. red-skull
	 * @param name what the card says
	 * @param description one line about the app
	 * @param url where the browser opens it (in kind: its port-forward on localhost)
	 * @param group infra or product: the filter chips, and the card's "issuer"
	 * @param namespace and deployment: where Sanctum reads version and state; leave both out for an app outside
	 *        Kubernetes (its card then shows no version)
	 * @param container the container whose image tag is the version; blank: the one named like the deployment, else
	 *        the first
	 * @param accent the card colour, #rrggbb
	 * @param glyph two or three letters on the card, e.g. RS
	 */
	public record App(String id, String name, String description, String url, String group, String namespace,
			String deployment, String container, String accent, String glyph) {

		public App {
			if (id == null || id.isBlank() || name == null || name.isBlank() || url == null || url.isBlank()) {
				throw new IllegalArgumentException("sanctum.apps: id, name and url are required (" + id + ")");
			}
			if (!url.startsWith("http://") && !url.startsWith("https://")) {
				throw new IllegalArgumentException("sanctum.apps[" + id + "].url must be http(s)");
			}
			description = description == null ? "" : description.trim();
			group = group == null || group.isBlank() ? "other" : group.trim().toLowerCase();
			accent = accent != null && HEX.matcher(accent).matches() ? accent : "#64748b";
			glyph = glyph == null || glyph.isBlank() ? name.substring(0, Math.min(2, name.length())).toUpperCase()
					: glyph.trim();
		}

		public boolean inKubernetes() {
			return namespace != null && !namespace.isBlank() && deployment != null && !deployment.isBlank();
		}
	}
}
