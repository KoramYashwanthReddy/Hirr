#!/usr/bin/env bash
set -euo pipefail

# HirrApp Production TLS Certificate Lifecycle Management Script
# Usage: ./scripts/security/manage-prod-certs.sh <generate|check-expiry|rotate> [cert_dir] [days_valid] [warn_days]

ACTION="${1:?Action required: generate | check-expiry | rotate}"
CERT_DIR="${2:-deploy/prod/certs}"
DAYS_VALID="${3:-365}"
WARN_DAYS="${4:-30}"

command -v openssl >/dev/null 2>&1 || { echo "openssl is required" >&2; exit 1; }

if [[ "$ACTION" == "check-expiry" ]]; then
    [[ -d "$CERT_DIR" ]] || { echo "Certificate directory not found: $CERT_DIR" >&2; exit 1; }
    WARN_SECONDS=$((WARN_DAYS * 86400))
    HAS_EXPIRING=0
    for cert in "$CERT_DIR"/*.crt; do
        [[ -e "$cert" ]] || continue
        END_DATE=$(openssl x509 -in "$cert" -noout -enddate)
        if ! openssl x509 -in "$cert" -noout -checkend "$WARN_SECONDS" >/dev/null 2>&1; then
            echo "[EXPIRING SOON] $(basename "$cert"): $END_DATE" >&2
            HAS_EXPIRING=1
        else
            echo "[OK] $(basename "$cert"): $END_DATE"
        fi
    done
    exit "$HAS_EXPIRING"
fi

: "${CERT_TRUSTSTORE_PASSWORD:?CERT_TRUSTSTORE_PASSWORD must be set}"
command -v keytool >/dev/null 2>&1 || { echo "keytool is required" >&2; exit 1; }

mkdir -p "$CERT_DIR"
CA_KEY="$CERT_DIR/ca.key"
CA_CRT="$CERT_DIR/ca.crt"

if [[ "$ACTION" == "generate" || ! -f "$CA_KEY" || ! -f "$CA_CRT" ]]; then
    openssl genrsa -out "$CA_KEY" 4096
    openssl req -x509 -new -nodes -key "$CA_KEY" -sha256 -days 1825 \
        -subj "/CN=HirrApp-Internal-Prod-CA/O=HirrApp" -out "$CA_CRT"
fi

declare -A SANS=(
    [postgres]="DNS:postgres-prod,DNS:localhost,IP:127.0.0.1"
    [redis]="DNS:redis-prod,DNS:localhost,IP:127.0.0.1"
    [kafka]="DNS:kafka-prod,DNS:localhost,IP:127.0.0.1"
    [opensearch]="DNS:opensearch-prod,DNS:localhost,IP:127.0.0.1"
)

for name in postgres redis kafka opensearch; do
    EXT_FILE=$(mktemp)
    printf "subjectAltName=%s\nextendedKeyUsage=serverAuth,clientAuth\n" "${SANS[$name]}" > "$EXT_FILE"
    openssl genrsa -out "$CERT_DIR/$name.key" 2048
    openssl req -new -key "$CERT_DIR/$name.key" -subj "/CN=$name-prod/O=HirrApp" -out "$CERT_DIR/$name.csr"
    openssl x509 -req -in "$CERT_DIR/$name.csr" -CA "$CA_CRT" -CAkey "$CA_KEY" -CAcreateserial \
        -out "$CERT_DIR/$name.crt" -days "$DAYS_VALID" -sha256 -extfile "$EXT_FILE"
    rm -f "$CERT_DIR/$name.csr" "$EXT_FILE"
    chmod 600 "$CERT_DIR/$name.key"
done

openssl pkcs12 -export -in "$CERT_DIR/kafka.crt" -inkey "$CERT_DIR/kafka.key" \
    -certfile "$CA_CRT" -name "kafka-prod" -out "$CERT_DIR/kafka-keystore.p12" \
    -passout "pass:$CERT_TRUSTSTORE_PASSWORD"

rm -f "$CERT_DIR/kafka-truststore.p12"
keytool -importcert -noprompt -trustcacerts -alias "hirrapp-ca" -file "$CA_CRT" \
    -keystore "$CERT_DIR/kafka-truststore.p12" -storetype PKCS12 -storepass "$CERT_TRUSTSTORE_PASSWORD"

echo "Certificate lifecycle operation '$ACTION' completed in $CERT_DIR."
