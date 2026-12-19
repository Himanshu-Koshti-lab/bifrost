package dev.bifrost.catalog;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CatalogController {

	private final CatalogService catalog;

	public CatalogController(CatalogService catalog) {
		this.catalog = catalog;
	}

	/** Every app on the portal, in catalogue order, with its version and state. */
	@GetMapping("/api/apps")
	List<AppView> apps() {
		return catalog.apps();
	}
}
