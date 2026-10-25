# Kubernetes manifests (Batch 10.5)

Target: Docker Desktop built-in Kubernetes (kind provisioner recommended).
Namespace: votingapp
Secrets: plain K8s Secrets (base64-encoded; production should use Sealed Secrets).

## Apply order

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
    # optional: kubectl apply -f k8s/40-ingress.yaml

Or all at once (order-independent since K8s reconciles):

    kubectl apply -f k8s/

## Verify

    kubectl get pods -n votingapp
    kubectl get svc -n votingapp

Wait for all pods to be `Running`. Then:

    kubectl port-forward -n votingapp svc/api-gateway 8080:8080

Test: `curl http://localhost:8080/actuator/health`

## Teardown

    kubectl delete -f k8s/
    # or: kubectl delete namespace votingapp