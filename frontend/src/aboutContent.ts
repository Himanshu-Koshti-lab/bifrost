import type { AboutContent } from './About'

export const ABOUT: AboutContent = {
  app: 'Bifrost',
  tagline: 'the portal to every app',
  intro:
    'Bifrost is one page with a card for every app of the suite: its name, what it does, the version that is running and whether it is up. To put your app on it you add one entry to a file; Bifrost reads your Deployment from Kubernetes to show the live version and state. No code change in your app.',
  diagramTitle: 'How your app gets its card',
  nodes: [
    { id: 'catalogue', col: 0, row: 0, title: 'apps.yml', sub: 'ConfigMap bifrost-apps', tone: 'violet' },
    { id: 'you', col: 0, row: 1, title: 'You', sub: 'in a browser', tone: 'muted' },
    { id: 'bifrost', col: 1, row: 1, title: 'Bifrost', sub: 'portal', tone: 'accent' },
    { id: 'k8s', col: 2, row: 1, title: 'Kubernetes API', sub: 'Deployments', tone: 'sky' },
    { id: 'app', col: 2, row: 2, title: 'Your app', sub: 'its own sign-in', tone: 'ok' },
  ],
  steps: [
    { from: 'catalogue', to: 'bifrost', route: 'hv', label: 'reads your entry', detail: 'id, url, namespace, deployment', at: { x: 400, y: 24, anchor: 'middle' } },
    { from: 'you', to: 'bifrost', lane: -1, label: 'signs in with Heimdall', detail: 'GET /api/apps every 15 s' },
    { from: 'bifrost', to: 'k8s', lane: -1, label: 'gets your Deployment', detail: 'get/list only, cached 5 s' },
    { from: 'k8s', to: 'bifrost', lane: 1, label: 'image tag + ready', detail: '→ version and state' },
    { from: 'bifrost', to: 'you', lane: 1, label: 'your card', detail: 'v2.4.0 · Running' },
    { from: 'you', to: 'app', label: 'opens your app', detail: 'your url, in a new tab', at: { x: 500, y: 328, anchor: 'middle' } },
  ],
  stepsTitle: 'Put your app on Bifrost in four steps',
  cards: [
    {
      title: 'Add an entry to apps.yml',
      body: 'Edit `deploy/base/apps.yml`. The order in the file is the order on the page.',
      code: '- id: orders\n  name: Orders\n  description: Orders API and admin UI.\n  url: http://localhost:8110\n  group: product            # infra or product\n  namespace: product-dev\n  deployment: orders\n  accent: "#2563eb"',
      note: 'Leave out `namespace` and `deployment` for an app outside Kubernetes: the card then shows no version.',
    },
    {
      title: 'Deploy Bifrost',
      body: 'The file becomes the ConfigMap `bifrost-apps-<hash>`, so a change rolls Bifrost by itself.',
      code: 'make deploy',
    },
    {
      title: 'Run in a namespace Bifrost may read',
      body: 'Bifrost may only `get`/`list` Deployments, and only in `infra-dev` and `product-dev`. The version is your image tag (`orders:2.4.0` → v2.4.0); the state comes from ready replicas.',
    },
    {
      title: 'Make your url answer',
      body: 'The browser checks each address too: a card says "no answer at localhost:8110" while your port-forward is not running.',
      code: 'kubectl -n product-dev port-forward svc/orders 8110:8080',
    },
  ],
  codeTitle: 'Check it',
  stacks: [
    {
      name: 'RBAC',
      hint: 'What Bifrost’s ServiceAccount may do:',
      code: 'kubectl auth can-i list deployments -n product-dev --as=system:serviceaccount:infra-dev:bifrost   # yes\nkubectl auth can-i get secrets -n infra-dev --as=system:serviceaccount:infra-dev:bifrost           # no',
    },
    {
      name: 'Your card’s data',
      hint: 'What Bifrost sends to the browser for each card:',
      code: 'curl -s -b cookies.txt http://localhost:8205/api/apps | jq \'.[] | select(.id=="orders")\'\n# { "id": "orders", "state": "Running", "version": "v2.4.0", "ready": 1, "replicas": 1, … }',
    },
  ],
  talks: [
    ['apps.yml → Bifrost', 'the catalogue (ConfigMap mounted at /config/apps.yml)', 'at start; a change rolls Bifrost', 'reviewed like any other file in git'],
    ['You → Bifrost', 'sign in, `GET /api/apps`', 'on open and every 15 s', 'Sign in with Heimdall, session cookie BIFROST_SESSION'],
    ['Bifrost → Kubernetes', '`get`/`list` Deployments', 'when the cards refresh (cached 5 s)', 'its ServiceAccount, RoleBindings in infra-dev and product-dev only'],
    ['You → your app', 'opens the card’s url', 'when you click', 'your app’s own sign-in'],
  ],
  foot: 'Signing out of Bifrost keeps you signed in to Heimdall; each app still asks for its own sign-in. Details: `README.md` · `docs/heimdall.md`.',
}
