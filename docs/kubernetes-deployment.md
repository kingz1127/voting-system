# Kubernetes Deployment

**Last updated:** Batch 11.3

How to deploy the full 14-container stack to Docker Desktop's built-in Kubernetes (kind provisioner). The manifests live in `backend/k8s/`.

**This document is scoped to Docker Desktop K8s.** Deploying to a cloud cluster (EKS, GKE, AKS) requires additional changes: LoadBalancer services, cloud storage classes, ingress controller installation, and per-cloud secrets management. Those are documented as out of scope.

## Prerequisites

- **Docker Desktop with Kubernetes enabled.** Settings → Kubernetes → Enable Kubernetes → Apply & Restart.
- **`kind` provisioner** preferred over `kubeadm` (faster to start, supports multi-node — not needed here, but the manifests are portable).
- **`kubectl` on PATH.** Comes with Docker Desktop.
- **All service images built locally.** `docker images | findstr voting` should show 11 `voting/*:dev` images.

Verify the cluster is running:

```cmd
kubectl config use-context docker-desktop
kubectl get nodes
```

Expected:

```text
NAME                    STATUS   ROLES           AGE    VERSION
desktop-control-plane   Ready    control-plane   ...    v1.xx.x
```

If `kubectl` falls back to `localhost:8080`, the context is not set. Run `kubectl config use-context docker-desktop` to fix it.

## Directory layout

```text
backend/k8s/
├── 00-namespace.yaml
├── 01-configmap.yaml
├── 02-secret.yaml
├── 10-postgres.yaml
├── 11-redis.yaml
├── 12-kafka.yaml
├── 20-identity.yaml
├── 21-auth.yaml
├── 22-election.yaml
├── 23-candidate.yaml
├── 24-voter.yaml
├── 25-ballot.yaml
├── 26-tally.yaml
├── 27-live-results.yaml
├── 28-notification.yaml
├── 29-audit.yaml
├── 30-gateway.yaml
├── 40-ingress.yaml       (optional — requires NGINX Ingress Controller)
└── README.md
```

The numeric prefixes enforce apply order: namespace first, configuration and secrets next, infrastructure (StatefulSets), then services, then gateway, then ingress.

## Apply order

Run these commands from the `backend/` directory:

```cmd
kubectl apply -f k8s/00-namespace.yaml
kubectl apply -f k8s/01-configmap.yaml
kubectl apply -f k8s/02-secret.yaml
kubectl apply -f k8s/10-postgres.yaml
kubectl apply -f k8s/11-redis.yaml
kubectl apply -f k8s/12-kafka.yaml
kubectl apply -f k8s/20-identity.yaml
kubectl apply -f k8s/21-auth.yaml
kubectl apply -f k8s/22-election.yaml
kubectl apply -f k8s/23-candidate.yaml
kubectl apply -f k8s/24-voter.yaml
kubectl apply -f k8s/25-ballot.yaml
kubectl apply -f k8s/26-tally.yaml
kubectl apply -f k8s/27-live-results.yaml
kubectl apply -f k8s/28-notification.yaml
kubectl apply -f k8s/29-audit.yaml
kubectl apply -f k8s/30-gateway.yaml

# Optional — requires an ingress controller:
# kubectl apply -f k8s/40-ingress.yaml
```

Or apply everything at once:

```cmd
kubectl apply -f k8s/
```

Kubernetes reconciles resources and dependencies automatically — the explicit order is mainly for readability in the output.

## What gets created

| Kind | Count | Names |
|---|---:|---|
| Namespace | 1 | `votingapp` |
| ConfigMap | 2 | `votingapp-config`, `postgres-init` |
| Secret | 1 | `votingapp-secrets` |
| StatefulSet | 3 | `postgres`, `redis`, `kafka` |
| Deployment | 11 | One per backend service plus gateway |
| Service | 14 | One per container (ClusterIP for services, headless for infrastructure) |
| Ingress | 1 (optional) | `votingapp-gateway` |

## Watching the deployment

After `kubectl apply -f k8s/`:

```cmd
kubectl get pods -n votingapp -w
```

Expected startup sequence:

1. `postgres-0`, `redis-xxxxx`, `kafka-0` — Running, then Ready within 30–60 seconds.
2. `identity-service-xxxxx`, `election-service-xxxxx` — Running in 60–90 seconds.
3. `auth-service`, `voter-service` — Start after identity is ready.
4. `candidate-service`, `ballot-service` — Start after their upstreams are ready.
5. `tally-service` — Starts after election.
6. `live-results-service` — Starts after tally.
7. `notification-service`, `audit-service` — Start when infrastructure is ready.
8. `api-gateway` — Starts last, after all services are ready.

**Full time to all 14 Ready:** 5–8 minutes. Spring Boot startup is not faster in Kubernetes than in Docker.

## The image loading problem (critical)

Docker Desktop Kubernetes does not share its containerd image store with the host Docker daemon. Images built with `docker compose build` are visible to Docker Compose but not to the Kubernetes cluster. This causes `ImagePullBackOff` or `ErrImagePull` when a pod starts.

There are two ways to get images into the cluster.

### Method 1 — `docker save` + `ctr import` (used in Batch 10.5)

For each image that isn't already in the cluster:

```cmd
docker save voting/api-gateway:dev -o api-gateway.tar
docker cp api-gateway.tar desktop-control-plane:/tmp/api-gateway.tar
docker exec desktop-control-plane ctr -n k8s.io images import /tmp/api-gateway.tar
```

The `-n k8s.io` namespace is required — Kubernetes' containerd uses that namespace, not the default `moby` or default namespace.

**Note on `docker cp`:** It sometimes places the file in a container layer that `ctr` can't read from the same path. If you get `ctr: open /tmp/api-gateway.tar: no such file or directory`, use the pipe form instead:

```cmd
docker save voting/api-gateway:dev | docker exec -i desktop-control-plane ctr -n k8s.io images import -
```

The pipe avoids the intermediate file entirely.

Verify the import:

```cmd
docker exec desktop-control-plane ctr -n k8s.io images ls | findstr voting
```

This should list all 11 `voting/*:dev` images.

### Method 2 — Local Docker registry

More reliable for repeated deployments:

```cmd
:: Start a local registry
docker run -d -p 5000:5000 --name registry registry:2

:: Tag and push each image
docker tag voting/api-gateway:dev localhost:5000/voting/api-gateway:dev
docker push localhost:5000/voting/api-gateway:dev

:: Repeat for all 11 images
```

Then update the manifests to use `localhost:5000/voting/api-gateway:dev` instead of `voting/api-gateway:dev`, and re-apply.

**When to use which:**

- **Method 1:** One-off testing of the Kubernetes manifests. Simpler setup.
- **Method 2:** Repeated deployments or frequent manifest iteration. More setup, but no manual image loading per deployment.

## Verifying the deployment

### Pods are running

```cmd
kubectl get pods -n votingapp
```

All 14 should show `1/1 Running`. If a pod shows `0/1 Running` for more than 90 seconds, its readiness probe is failing — check the logs.

### Services are reachable from inside the cluster

Use `kubectl exec`:

```cmd
kubectl exec -n votingapp deployment/api-gateway -- wget -qO- http://auth-service:8083/actuator/health
```

Expected response:

```json
{"status":"UP",...}
```

### Access from your host

The gateway Service is `ClusterIP` — it is not exposed directly to the host. Use port forwarding:

```cmd
kubectl port-forward -n votingapp svc/api-gateway 8080:8080
```

Leave this command running. In another terminal:

```cmd
curl http://localhost:8080/actuator/health
```

Expected response:

```json
{"status":"UP",...}
```

### Swagger UI (if the `dev` profile is active)

The ConfigMap's `SPRING_PROFILES_ACTIVE` value controls whether Swagger is enabled. If it is `dev`:

```cmd
curl http://localhost:8080/webjars/swagger-ui/index.html
```

This should return HTML. If the profile is `docker` (the default), Swagger is disabled and `/v3/api-docs` returns 404.

## Common failures

### Pod stuck in `Pending`

```cmd
kubectl describe pod <pod-name> -n votingapp
```

Look at `Events`. Common causes:

- **Insufficient CPU or memory on the node.** Docker Desktop Kubernetes shares resources with the Docker daemon. If 8 GB is allocated, hosting 14 pods plus infrastructure may exceed it. Increase Docker Desktop memory.
- **PVC not bound.** Postgres, Redis, and Kafka use `emptyDir` in the current manifests, so there should be no PVCs. If you've added PVCs, check `kubectl get pvc -n votingapp`.

### Pod in `ImagePullBackOff` or `ErrImagePull`

The image isn't in the cluster's containerd. See [The image loading problem](#the-image-loading-problem-critical).

Verify that the image is available:

```cmd
docker exec desktop-control-plane ctr -n k8s.io images ls | findstr voting
```

If the image is missing, load it. If it's present but the pod still fails, delete the pod:

```cmd
kubectl delete pod <pod-name> -n votingapp
```

The Deployment recreates it; the new pod will find the image.

### Pod in `CrashLoopBackOff`

Spring Boot is failing to start. Get the previous run's logs:

```cmd
kubectl logs <pod-name> -n votingapp --previous --tail 60
```

Common causes:

- **`Connection refused: postgres:5432`** — Postgres is not ready yet. Check `kubectl get pods -n votingapp | findstr postgres`. If Postgres is running, the failure may be transient; the next restart may succeed.
- **`UnknownHostException: kafka`** — Kafka Service is not resolvable. Check `kubectl get svc -n votingapp | findstr kafka`.
- **`database "identity" does not exist`** — The `postgres-init` ConfigMap's SQL didn't run. Check:

  ```cmd
  kubectl logs postgres-0 -n votingapp | findstr "running /docker-entrypoint-initdb.d"
  ```

  If the message is missing, the Postgres pod may have started with a non-empty data directory from a previous run. Wipe the StatefulSet's volume or delete the pod and recreate it with an empty volume.

- **`TALLY_AES_KEY is required`** — The Secret's value is empty. Check:

  ```cmd
  kubectl get secret votingapp-secrets -n votingapp -o jsonpath="{.data.TALLY_AES_KEY}" | base64 --decode
  ```

  This should return the key. Treat the output as sensitive; avoid sharing it in logs or screenshots.

### Readiness probe failing but pod is Running

The pod is up, but `/actuator/health` isn't returning `UP`. Two possibilities:

1. **Still starting.** Spring Boot can take 90–120 seconds in a slow cluster. Wait. The `startupProbe` (added in Batch 10.5) allows up to 5 minutes before the liveness probe fires.
2. **A dependency is down.** Check the health response directly:

   ```cmd
   kubectl exec -n votingapp <pod-name> -- wget -qO- http://localhost:<port>/actuator/health
   ```

   The `components` block shows which dependency is down.

### TLS handshake timeout from `kubectl apply`

Docker Desktop's API server is overloaded. Restart Docker Desktop. If it persists, the cluster may be out of memory — increase Docker Desktop memory and restart.

This was a real issue during Batch 10.5: the API server timed out when `kubectl` was run while four Maven builds were consuming memory. Building sequentially and then waiting for the cluster to settle fixes it.

### Ingress 404

If you applied `40-ingress.yaml` but `http://votingapp.local/actuator/health` returns 404:

- **Ingress controller not installed.** Docker Desktop Kubernetes does not ship with one. Install NGINX Ingress Controller first (see the header comment in `40-ingress.yaml`).
- **Hosts file not updated.** Add `127.0.0.1 votingapp.local` to `C:\Windows\System32\drivers\etc\hosts`.
- **Ingress class mismatch.** The manifest uses `ingressClassName: nginx`. If your controller uses a different class (e.g., Traefik), the Ingress is ignored.

For local development, skip Ingress entirely. Use `kubectl port-forward` — it is simpler and works without an ingress controller.

## Teardown

### Remove resources but keep the namespace

```cmd
kubectl delete -f k8s/
```

### Remove everything, including the namespace

```cmd
kubectl delete namespace votingapp
```

Also delete the images from the cluster's containerd to free disk space:

```cmd
docker exec desktop-control-plane ctr -n k8s.io images rm docker.io/voting/api-gateway:dev

:: Repeat for each image
```

## How this compares to Docker Compose

| Aspect | Docker Compose | Kubernetes |
|---|---|---|
| Startup time | 4–6 minutes (first run) | 5–8 minutes |
| Data persistence | Named volumes (survive `down`) | `emptyDir` (lost on pod deletion); PVCs are required for persistence |
| Image visibility | Host Docker daemon | Cluster's containerd — images must be loaded separately |
| Healthchecks | `healthcheck` in Compose | `readinessProbe` + `livenessProbe` + `startupProbe` |
| Dependency ordering | `depends_on: condition: service_healthy` | No native ordering — readiness probes and `startupProbe` handle it |
| Port exposure | Host ports via `ports:` | `ClusterIP` by default; port-forward or Ingress for host access |
| Secrets | `.env` file | Secret resource (base64-encoded data) |
| Configuration | `.env` file | ConfigMap |
| Scaling | `docker compose up --scale` | `kubectl scale deployment` |
| Restart policy | `restart: unless-stopped` | `restartPolicy: Always` (default) |

For local development, Docker Compose is simpler. Use Kubernetes when you need to test the Kubernetes manifests or when moving toward production — which this project is not doing. See `docs/voting-integrity-limitations.md`.

## What is not implemented in the Kubernetes manifests

- **No HorizontalPodAutoscaler (HPA).** The product document mentions autoscaling for ballot and live-results services during peak voting. It is not implemented and requires a metrics-server.
- **No NetworkPolicy.** Services can communicate with each other freely. Production would restrict this.
- **No PodSecurityPolicy / PodSecurityAdmission configuration.** Containers run as non-root (`USER app` in the Dockerfile), but there is no `securityContext` in the manifests. Production would add `runAsNonRoot: true`, `readOnlyRootFilesystem: true`, and `drop: [ALL]`.
- **No resource requests or limits.** Every pod gets the default. Production would set explicit limits.
- **No liveness-probe delay tuning.** Startup probes are generous (5 minutes); production would tune them.
- **No readiness gate for the gateway.** The gateway's readiness check reflects `/actuator/health`, which returns `UP` even before downstream services are healthy. This is a design decision: the gateway routes per request, so its health is independent of downstream services.
- **No mTLS.** Services communicate over plain HTTP on the cluster network. See `docs/security-threat-model.md` for the production requirement.
- **No per-service database users.** All services use the Postgres superuser. Production would create a per-service role with limited grants.
- **No persistent storage.** Postgres, Redis, and Kafka use `emptyDir`; data is lost when a pod is deleted. Production would use PVCs with a storage class.

Each of these is a documented limitation, not a bug. The manifests demonstrate that the Kubernetes deployment works; production hardening is out of scope.

## If you want to deploy to a cloud cluster

The required changes, in priority order:

1. Create a managed Kubernetes cluster (EKS, GKE, or AKS).
2. Set up a container registry (ECR, GCR, or ACR) and push images there.
3. Update manifests to reference the registry images.
4. Install an ingress controller (NGINX Ingress is standard).
5. Install cert-manager for TLS certificates.
6. Set up a secret manager (Vault, AWS Secrets Manager, or External Secrets Operator) and replace the base64 Secret.
7. Create PVCs for Postgres, Redis, and Kafka, or use managed services (RDS, ElastiCache, MSK).
8. Add resource requests/limits and HPAs.
9. Add NetworkPolicies for service-to-service isolation.
10. Add a PodSecurityContext to every pod.

This is a multi-week project and has not been attempted for this demo.

## Summary

| Task | Command |
|---|---|
| Enable Kubernetes | Docker Desktop → Settings → Kubernetes → Enable |
| Verify cluster | `kubectl get nodes` |
| Apply all manifests | `kubectl apply -f k8s/` |
| Watch pods | `kubectl get pods -n votingapp -w` |
| Load an image | `docker save <image> \| docker exec -i desktop-control-plane ctr -n k8s.io images import -` |
| Access a service | `kubectl port-forward -n votingapp svc/api-gateway 8080:8080` |
| Debug a failing pod | `kubectl describe pod <name> -n votingapp` |
| Get logs | `kubectl logs <name> -n votingapp --previous --tail 60` |
| Teardown | `kubectl delete namespace votingapp` |

The Kubernetes manifests were verified in Batch 10.5 — all 14 pods reached `1/1 Running`. The deployment works; this is **not** a claim of production readiness.
