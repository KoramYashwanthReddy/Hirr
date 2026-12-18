# SSRF & Outbound Egress Hardening

## Application-Layer Controls

- **`OutboundNetworkSecurityService`** (`src/main/java/com/hyrrapp/modules/integration/resilience/OutboundNetworkSecurityService.java`):
  - Enforces HTTPS (`allow-http: false` by default).
  - Rejects embedded URI credentials (`user:pass@host`) and restricts ports to `{80, 443, 8080, 8443}`.
  - Blocks `localhost`, `.local`, `.internal`, `.lan`, `.home.arpa`, `metadata.google.internal`, `instance-data.ec2.internal`, `metadata.packet.net`, and `169.254.169.254`.
  - Resolves all DNS records via `HostAddressResolver` and rejects if **any** IPv4/IPv6 record is loopback, RFC 1918, CGNAT (`100.64.0.0/10`), link-local/metadata (`169.254.0.0/16`, `fe80::/10`), IPv6 ULA (`fc00::/7`), multicast, benchmark (`198.18.0.0/15`), `0.0.0.0/8`, `240.0.0.0/4`, or IPv4-mapped IPv6 (`::ffff:x.x.x.x`).
  - Disables HTTP redirects (`HttpClient.Redirect.NEVER`) and supports optional egress forward proxy routing (`EGRESS_PROXY_ENABLED`, `EGRESS_PROXY_HOST`, `EGRESS_PROXY_PORT`).
- **`WebhookDestinationValidator`** (`modules/webhook/security/`) & **`WebhookSignature`** (`modules/webhook/delivery/`): Validates webhook URLs and signs payloads with HMAC-SHA256 (`v1=<hex>`).

## Infrastructure Egress Controls (`deploy/egress/`)

- `deploy/egress/envoy.yaml`, `deploy/egress/smokescreen.config.yaml`, `deploy/egress/k8s-network-policy.yaml`, `deploy/egress/network-firewall-rules.sh`, and `deploy/egress/docker-compose.egress.yml`.

## Verified Test Evidence (2026-12-19)

- `.\mvnw.cmd test -Dtest=OutboundNetworkSecurityServiceTest,WebhookDestinationValidatorTest,WebhookSignatureTest` passed **25 tests, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESS`).
