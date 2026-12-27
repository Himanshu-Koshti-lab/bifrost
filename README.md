# Bifrost

> *"The Bifrost: the way between the realms, watched over by Heimdall."*

Bifrost is the one portal to every app of the suite. Each app is a credit-card-sized card with its name, a short
description, its **live version** and its **state**. Click a card to open the app in a new tab.

**Watch the video** (63 seconds, with sound):

https://github.com/user-attachments/assets/ac3f093d-815a-467f-9388-073ba8b033be

![Bifrost: running apps first, then stopped ones, each card with its version and uptime](docs/screenshots/portal.png)

- **Version and state come from Kubernetes.** The version is the image tag of the app's Deployment (`ers:2.3.0` →
  `v2.3.0`). The state comes from its ready replicas: Running, Degraded, Down, Stopped, Not deployed.
- **The browser checks each address too.** A card says "no answer at localhost:8101" when that app's port-forward is
  not running.
- **Sign in with Heimdall.** Any Heimdall account can sign in, unless `BIFROST_HEIMDALL_ALLOWED` lists account ids.
  Each app still asks for its own sign-in, so Bifrost only shows where the apps are. Signing out of Bifrost keeps
  you signed in to Heimdall.
- **The catalogue is a file**, [`deploy/base/apps.yml`](deploy/base/apps.yml), which becomes a ConfigMap in kind. To
  add an app, edit the file and run `make deploy`. No code change is needed.
- Search with `/`, filter by Infra or Product, refresh every 15 s. Light theme only.

Stack: Spring Boot 4.2 (Java 25) + React 19/Vite, no database. Sessions live in memory, so it runs one replica.

## Screenshots

| Filtered to Product | Sign-in |
|---|---|
| ![Only the Product apps (all stopped here, so each says no answer)](docs/screenshots/portal-product.png) | ![Sign in with Heimdall](docs/screenshots/sign-in.png) |

![Profile menu: account, sign out of Bifrost only](docs/screenshots/profile-menu.png)

## About

**ⓘ About** (top right, or `#about`) shows how an app gets its card on Bifrost: a moving diagram of who talks to whom, the steps with copyable snippets, code examples and how each call is secured.

| The About page | Who talks to whom, in order |
|---|---|
| ![About: what Bifrost is and how to connect your app](docs/screenshots/about.png) | ![The moving diagram of the messages between your app and Bifrost](docs/screenshots/about-flow.gif) |

## Ports

| What | Port |
|---|---|
| Backend (`make backend`, `make run`) | 8105 |
| Vite (`make frontend`) | 5180 |
| kind port-forward (`make port-forward`) | 8205 |
| `kubectl proxy` used by `make backend` | 18105 |

## Run it

```bash
# kind (namespace infra-dev)
make heimdall-secret   # once: the client secret of "bifrost" at Heimdall (docs/heimdall.md)
make deploy
make port-forward      # http://localhost:8205

# local development (reads Deployments through kubectl proxy with your kubeconfig)
make backend           # :8105; uses the client secret stored in kind. Without one: make backend OPEN=true
make frontend          # http://localhost:5180

make test              # backend tests + UI type check and lint
```

## How it reads Kubernetes

Bifrost calls the API server itself with plain JDK `HttpClient`, with no client library. In kind it uses its own
ServiceAccount token and the cluster CA. RBAC gives it only `get`/`list` on Deployments: a ClusterRole
`bifrost-deployment-reader` is bound by **RoleBindings in `infra-dev` and `product-dev` only**
([`deploy/overlays/dev/rbac.yaml`](deploy/overlays/dev/rbac.yaml)), so it cannot read Secrets or anything in other
namespaces. Answers are cached for 5 s (`BIFROST_KUBE_CACHE_SECONDS`).

```bash
kubectl auth can-i list deployments -n product-dev --as=system:serviceaccount:infra-dev:bifrost   # yes
kubectl auth can-i get secrets -n infra-dev --as=system:serviceaccount:infra-dev:bifrost           # no
```

## Configuration

| Variable | Default | Meaning |
|---|---|---|
| `BIFROST_APPS_FILE` | `../deploy/base/apps.yml` | the catalogue (kind: `/config/apps.yml`, from the ConfigMap) |
| `BIFROST_KUBE_URL` | in-cluster | API server URL, e.g. `http://127.0.0.1:18105` for `kubectl proxy` |
| `BIFROST_KUBE_CACHE_SECONDS` | `5` | how long one answer from Kubernetes is reused |
| `HEIMDALL_ISSUER` | `http://localhost:8196` | Heimdall as browsers see it |
| `HEIMDALL_URL` | the issuer | Heimdall as Bifrost reaches it (kind: the Service) |
| `BIFROST_HEIMDALL_CLIENT_ID` | `bifrost` | |
| `BIFROST_HEIMDALL_CLIENT_SECRET` | | turns on sign-in; required unless `BIFROST_OPEN=true` |
| `BIFROST_HEIMDALL_ALLOWED` | empty (all) | Heimdall account ids (sub) allowed in, comma-separated |
| `BIFROST_OPEN` | `false` | **development only**: no sign-in at all |
| `BIFROST_SECURE_COOKIE` | `false` | Secure session cookie behind HTTPS |
| `BIFROST_SESSION_TIMEOUT` | `12h` | idle session timeout |

## API

| | |
|---|---|
| `GET /api/apps` | the cards: catalogue entry + `state`, `version`, `image`, `ready`/`replicas`, `since` |
| `GET /api/auth/me` | the signed-in person, or 401 |
| `GET /api/auth/options` | whether Heimdall sign-in is on |
| `POST /api/auth/logout` | ends Bifrost's session only (CSRF header needed) |
| `GET /oauth2/authorization/heimdall` | starts "Sign in with Heimdall" |
