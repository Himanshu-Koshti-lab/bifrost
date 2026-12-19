# Sanctum

Portal to every app of the suite. Backend `backend/` (Spring Boot 4.2, Java 25, no DB), UI `frontend/` (React 19 + Vite).

- Ports: backend 8105, Vite 5180, kind port-forward 8205, `kubectl proxy` for local dev 18105.
- Catalogue: `deploy/base/apps.yml` (ConfigMap `sanctum-apps-<hash>` in kind, mounted at /config/apps.yml).
- Kubernetes: `KubeClient` is plain JDK HttpClient, **pinned to HTTP/1.1** because kubectl proxy rejects the JDK's h2c
  upgrade (answers 500). RBAC: ClusterRole + RoleBindings in infra-dev and product-dev only; the overlay uses a
  `NamespaceTransformer` with `unsetOnly: true` so the product-dev RoleBinding keeps its namespace.
- Sign-in: Heimdall oauth2Login, session in memory (cookie SANCTUM_SESSION), so one replica. Refuses to start
  without a client secret unless SANCTUM_OPEN=true.
