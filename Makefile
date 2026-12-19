.PHONY: install backend frontend build run test image kind-load heimdall-secret check-secret deploy status port-forward undeploy clean

# Recipes use bash: `trap` in backend.
SHELL := /bin/bash

VERSION := $(shell awk '/<artifactId>bifrost<\/artifactId>/{f=1} f && /<version>/{gsub(/.*<version>|<\/version>.*/, ""); print; exit}' backend/pom.xml)
IMAGE ?= bifrost:$(VERSION)

KIND_CLUSTER ?= learn
ENV          ?= dev
NS           := infra-$(ENV)
OVERLAY      := deploy/overlays/$(ENV)
# Local ports: 8105 the local run, 5180 Vite, 8205 the kind port-forward.
LOCAL_PORT   ?= 8205
# `make backend` reads Deployments through `kubectl proxy` on this port (your kubeconfig's rights).
KUBE_PROXY_PORT ?= 18105

## Small JVMs for development: Maven only launches the app, the app gets a 256 MiB heap, serial GC and C1 only.
DEV_MAVEN_OPTS ?= -Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1
DEV_JVM_ARGS ?= -Xms64m -Xmx256m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k

## "Sign in with Heimdall" locally: the same client secret as in kind (make heimdall-secret), and Heimdall's
## port-forward (8196). With no secret in kind yet, `make backend OPEN=true` runs without sign-in (development only).
HEIMDALL_SECRET = $$(kubectl -n $(NS) get secret bifrost-heimdall -o jsonpath='{.data.BIFROST_HEIMDALL_CLIENT_SECRET}' 2>/dev/null | base64 -d 2>/dev/null)
OPEN ?= false

install:
	cd frontend && npm install

## Local development: `make backend` and `make frontend` in two terminals, open http://localhost:5180.
backend:
	kubectl proxy --port=$(KUBE_PROXY_PORT) >/dev/null & trap "kill $$!" EXIT; \
	cd backend && BIFROST_HEIMDALL_CLIENT_SECRET="$(HEIMDALL_SECRET)" BIFROST_OPEN=$(OPEN) \
	  BIFROST_KUBE_URL=http://127.0.0.1:$(KUBE_PROXY_PORT) BIFROST_APPS_FILE=../deploy/base/apps.yml \
	  MAVEN_OPTS="$(DEV_MAVEN_OPTS)" ./mvnw spring-boot:run -Dspring-boot.run.jvmArguments="$(DEV_JVM_ARGS)"

frontend:
	cd frontend && npm install && npm run dev

## Single jar with the UI bundled in: open http://localhost:8105 (needs `kubectl proxy --port=$(KUBE_PROXY_PORT)`).
build:
	cd frontend && npm ci && npm run build
	cd backend && ./mvnw -q -DskipTests package

run: build
	BIFROST_HEIMDALL_CLIENT_SECRET="$(HEIMDALL_SECRET)" BIFROST_OPEN=$(OPEN) BIFROST_KUBE_URL=http://127.0.0.1:$(KUBE_PROXY_PORT) \
	  BIFROST_APPS_FILE=deploy/base/apps.yml java -jar backend/target/bifrost-$(VERSION).jar

## Backend tests and the UI type check + lint
test:
	cd backend && ./mvnw -q test
	cd frontend && npm run build && npm run lint

image:
	docker build -t $(IMAGE) .

# ---- kind --------------------------------------------------------------------------------------------------------
# Bifrost in the local kind cluster: namespace infra-$(ENV), manifests in deploy/overlays/$(ENV)/.
#   make heimdall-secret  store the client secret Heimdall showed when "bifrost" was registered (once)
#   make deploy           image → load into kind → apply → wait
#   make port-forward     open http://localhost:$(LOCAL_PORT)
#   make undeploy         delete Bifrost (the shared namespace stays)

kind-load: image
	kind load docker-image $(IMAGE) --name $(KIND_CLUSTER)

## The client secret Heimdall showed once when the app "bifrost" was registered (Heimdall → My apps; docs/heimdall.md).
heimdall-secret:
	@kubectl apply -f $(OVERLAY)/namespace.yaml >/dev/null
	@printf "Heimdall client secret for bifrost: "; stty -echo 2>/dev/null; read secret; stty echo 2>/dev/null; echo; \
	  test -n "$$secret" || { echo "no secret given"; exit 1; }; \
	  kubectl -n $(NS) create secret generic bifrost-heimdall --from-literal=BIFROST_HEIMDALL_CLIENT_SECRET="$$secret" \
	    --dry-run=client -o yaml | kubectl label --local -f - app.kubernetes.io/part-of=bifrost -o yaml \
	    | kubectl apply -f - >/dev/null && echo "secret/bifrost-heimdall saved"
	@kubectl -n $(NS) rollout restart deploy/bifrost >/dev/null 2>&1 || true

check-secret:
	@kubectl -n $(NS) get secret bifrost-heimdall >/dev/null 2>&1 || \
	  { echo "No Heimdall client secret yet: register bifrost at Heimdall (docs/heimdall.md), then: make heimdall-secret"; exit 1; }

deploy: kind-load check-secret
	@# Same image tag after a rebuild: if it was already running, restart it so the pod picks up the new image.
	@existed=$$(kubectl -n $(NS) get deploy/bifrost -o name 2>/dev/null); \
	  kubectl apply -k $(OVERLAY) && \
	  if [ -n "$$existed" ]; then kubectl -n $(NS) rollout restart deploy/bifrost; fi
	kubectl -n $(NS) rollout status deploy/bifrost --timeout=180s
	@echo "Now: make port-forward  ->  http://localhost:$(LOCAL_PORT)"

status:
	kubectl -n $(NS) get pods,svc -l app.kubernetes.io/part-of=bifrost -o wide

port-forward:
	kubectl -n $(NS) port-forward svc/bifrost $(LOCAL_PORT):8105

## The namespace is shared with the other infra apps, so only Bifrost's own objects go.
undeploy:
	kubectl delete -k $(OVERLAY) --ignore-not-found -l app.kubernetes.io/part-of=bifrost
	kubectl -n $(NS) delete secret bifrost-heimdall --ignore-not-found

clean:
	rm -rf backend/target frontend/dist
