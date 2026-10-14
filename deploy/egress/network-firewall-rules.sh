#!/usr/bin/env bash
# ==============================================================================
# Production Network Firewall & Egress Control Enforcement Rules
# ==============================================================================
# Enforces that backend application containers cannot bypass the egress proxy.
# ==============================================================================

set -euo pipefail

PROXY_PORT=4750
PROXY_IP="10.0.1.50" # Example static/internal IP of egress proxy in VPC
DNS_SERVER="10.0.0.2" # VPC DNS / CoreDNS IP

echo "[INFO] Configuring Linux iptables egress enforcement for HirrApp backend host/pod..."

# 1. Flush existing custom egress chains if present
iptables -N HIRRAPP_EGRESS || true
iptables -F HIRRAPP_EGRESS

# 2. Allow loopback traffic
iptables -A HIRRAPP_EGRESS -o lo -j ACCEPT

# 3. Allow established and related connections
iptables -A HIRRAPP_EGRESS -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT

# 4. Allow DNS resolution to internal DNS server only (port 53 UDP/TCP)
iptables -A HIRRAPP_EGRESS -p udp -d "${DNS_SERVER}" --dport 53 -j ACCEPT
iptables -A HIRRAPP_EGRESS -p tcp -d "${DNS_SERVER}" --dport 53 -j ACCEPT

# 5. Allow egress traffic ONLY to the egress proxy port
iptables -A HIRRAPP_EGRESS -p tcp -d "${PROXY_IP}" --dport "${PROXY_PORT}" -j ACCEPT

# 6. Block all direct traffic to cloud metadata service (169.254.169.254)
iptables -A HIRRAPP_EGRESS -d 169.254.169.254 -j DROP

# 7. Block all direct egress to public internet on ports 80 and 443
iptables -A HIRRAPP_EGRESS -p tcp --dport 80 -j REJECT --reject-with icmp-port-unreachable
iptables -A HIRRAPP_EGRESS -p tcp --dport 443 -j REJECT --reject-with icmp-port-unreachable

# 8. Log and drop any other unexpected egress attempts
iptables -A HIRRAPP_EGRESS -m limit --limit 5/min -j LOG --log-prefix "[HIRRAPP_EGRESS_BLOCKED] " --log-level 4
iptables -A HIRRAPP_EGRESS -j DROP

# Attach to OUTPUT chain
iptables -C OUTPUT -j HIRRAPP_EGRESS 2>/dev/null || iptables -A OUTPUT -j HIRRAPP_EGRESS

echo "[SUCCESS] Egress firewall rules active. All outbound traffic forced through ${PROXY_IP}:${PROXY_PORT}."
