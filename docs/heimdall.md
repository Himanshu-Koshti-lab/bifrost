# Bifrost at Heimdall

Bifrost is a **confidential** client at Heimdall, with PKCE and no consent screen (it is part of the suite).

| Field | Value |
|---|---|
| Client id | `bifrost` |
| Redirect URIs | `http://localhost:8205/login/oauth2/code/heimdall` (kind), `http://localhost:8105/…` (jar), `http://localhost:5180/…` (Vite) |
| Scopes | `openid profile email` |
| Consent | off |

Register it in Heimdall → **My apps** → New app, signed in as an admin. Then store the secret, which is shown only
once:

```bash
make heimdall-secret   # asks for it without echoing; writes Secret bifrost-heimdall in infra-dev
```

If the secret is lost, rotate it in Heimdall (My apps → bifrost → New secret) and run `make heimdall-secret` again.
