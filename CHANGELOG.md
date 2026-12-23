# Changelog

## 0.2.2 — 2026-12-23
### Changed
- The ERS and EDS cards read the Deployments `event-register-service` and `event-data-service` (were `ers` and `eds`).

## 0.2.1 — 2026-12-23
### Changed
- **Bolder text.** The base font weight is 500 instead of 400, so body text no longer looks faint.

## 0.2.0 (2026-12-22)
### Added
- **About** (`ⓘ About` at the top right, `#about`): how an app gets its card on Bifrost. A moving diagram plays the messages
  between your app and Bifrost in order, followed by the steps with copyable snippets, code examples and a
  who-talks-to-whom table. No API change.

### Removed
- **Dark theme.** Bifrost is light only: the Dark / Light switch is gone from the profile menu, a saved
  `bifrost.theme` choice is ignored, and a dark OS setting no longer makes Bifrost dark.

## 0.1.0 (2026-12-19)

### Added
- The portal: one credit-card-sized card per app, with name, description, live version (the Deployment's image tag)
  and state (ready replicas). A click opens the app in a new tab.
- The catalogue in `deploy/base/apps.yml`, a ConfigMap in kind, with the 10 apps of the suite.
- A browser-side check of each app's address, which flags a port-forward that is down.
- Sign in with Heimdall (OIDC, PKCE). Signing out ends Bifrost's session only.
- Search (`/`), Infra/Product filter, dark/light theme, profile menu top right, refresh every 15 s.
- kind deployment in infra-dev: read-only RBAC on Deployments in infra-dev and product-dev.
