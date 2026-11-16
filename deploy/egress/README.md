# HirrApp Enterprise Integration Platform â€” Outbound Egress Architecture

## Overview
This directory contains production deployment configurations for enforcing strict, connection-level outbound network security across all external integration connectors (Slack, Greenhouse, Workday, OpenAI, webhooks, etc.).

## Threat Model & TOCTOU DNS Rebinding Defense
Standard application-level preflight DNS validation cannot guarantee that the IP address validated at $T_0$ remains identical to the socket connection IP opened at $T_1$ if an attacker operates a DNS nameserver with $TTL = 0$.

Furthermore, rewriting URLs in application code to raw IP addresses breaks:
1. **TLS Server Name Indication (SNI)**: Virtual-hosted HTTPS endpoints cannot select the appropriate TLS certificate.
2. **TLS Certificate Hostname Verification**: Java's standard `HttpClient` checks the certificate's Subject Alternative Names (SANs) against the request host, throwing `SSLHandshakeException`.

### Solution: Forward Egress Proxy with Connection-Level IP Pinning
By routing all outbound traffic through a dedicated forward proxy (Smokescreen or Envoy):
1. HirrApp issues an HTTP `CONNECT host:port` request to the egress proxy.
2. The egress proxy resolves the hostname once, directly checks the resolved IP against blocked CIDR ranges (`127.0.0.0/8`, `10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`, `169.254.0.0/16`), and pins the socket directly to that IP.
3. The proxy establishes the TCP tunnel.
4. HirrApp conducts standard TLS handshakes through the tunnel with full certificate validation and SNI integrity intact.
5. Direct outbound egress from backend application pods is completely blocked by network firewalls (`iptables` / Kubernetes `NetworkPolicy`).

## Proxy Selection Strategy
- **Primary Production Choice (Recommended)**: **Stripe Smokescreen** (`smokescreen.config.yaml`). Smokescreen is a dedicated CONNECT proxy explicitly engineered for SSRF and DNS rebinding mitigation. It resolves hostnames once, strictly checks the IP against CIDR blocklists, and pins the outbound TCP socket to that IP.
- **Alternative Architecture**: **Envoy Proxy** (`envoy.yaml`). Suitable for Kubernetes clusters already standardized on an Envoy/Istio service mesh. Note that dynamic forward proxy in Envoy requires external RBAC filtering to achieve identical CIDR restrictions.

## Included Deployment Artifacts
- `smokescreen.config.yaml`: Primary Smokescreen proxy configuration with CIDR blocklists and JSON access logging.
- `envoy.yaml`: Alternative Envoy forward proxy configuration with dynamic forward proxy and DNS cache pinning.
- `docker-compose.egress.yml`: Docker Compose overlay implementing network isolation between backend and WAN (configured for Smokescreen on port 4750).
- `network-firewall-rules.sh`: Linux iptables firewall rules preventing direct outbound WAN connections.
- `k8s-network-policy.yaml`: Kubernetes NetworkPolicy allowing egress only to DNS, DB, Cache, and Egress Proxy.

## Verification Procedure
1. **Verification of Permitted Destinations**:
   `curl -x http://localhost:4750 https://api.slack.com/api/api.test`
   Expected: HTTP 200 with successful TLS handshake.
2. **Verification of Blocked Private Destinations (SSRF / Rebinding)**:
   `curl -x http://localhost:4750 http://169.254.169.254/latest/meta-data/`
   Expected: HTTP 403 Forbidden generated directly by proxy.
3. **Verification of Bypass Prevention**:
   Attempting `curl -v https://api.slack.com` directly from the backend container without `-x` fails with connection timeout / rejected by firewall.

