# Changelog

## 0.1.0 (2026-12-19)

### Added
- The portal: one credit-card-sized card per app, with name, description, live version (the Deployment's image tag)
  and state (ready replicas). A click opens the app in a new window.
- The catalogue in `deploy/base/apps.yml`, a ConfigMap in kind, with the 10 apps of the suite.
- A browser-side check of each app's address, which flags a port-forward that is down.
- Sign in with Heimdall (OIDC, PKCE). Signing out ends Sanctum's session only.
- Search (`/`), Infra/Product filter, dark/light theme, profile menu top right, refresh every 15 s.
- kind deployment in infra-dev: read-only RBAC on Deployments in infra-dev and product-dev.
