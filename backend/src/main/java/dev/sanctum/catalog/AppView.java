package dev.sanctum.catalog;

/**
 * One card on the portal: the catalogue entry plus what Kubernetes says about it now.
 *
 * @param state running (all replicas ready), degraded (some ready), down (none ready), stopped (scaled to 0),
 *        missing (no such Deployment), unknown (Kubernetes could not be asked) or external (not in Kubernetes)
 * @param version the image tag of the app's container, e.g. 2.3.0; null when not known
 * @param since when the Deployment last became available (ISO-8601), or null
 * @param message why the state is unknown or missing, for the card's tooltip
 */
public record AppView(String id, String name, String description, String url, String group, String accent,
		String glyph, String namespace, String deployment, String state, String version, String image, int ready,
		int replicas, String since, String message) {

	static AppView of(CatalogProperties.App app, String state, String version, String image, int ready, int replicas,
			String since, String message) {
		return new AppView(app.id(), app.name(), app.description(), app.url(), app.group(), app.accent(), app.glyph(),
				app.namespace(), app.deployment(), state, version, image, ready, replicas, since, message);
	}
}
