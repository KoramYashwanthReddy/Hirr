# ==============================================================================
# HirrApp Frontend Production Dockerfile (React SPA / Nginx Alpine Multi-Stage)
# ==============================================================================

# ------------------------------------------------------------------------------
# Stage 1: Build React Landing Experience Bundle
# ------------------------------------------------------------------------------
FROM node:20-alpine AS build-stage

WORKDIR /app
COPY package*.json tsconfig*.json vite.config.ts ./
RUN npm ci

COPY src ./src
COPY css ./css
COPY assets ./assets
COPY scripts ./scripts
COPY index.html ./
RUN npm run build

# ------------------------------------------------------------------------------
# Stage 2: Production Nginx Runtime & Hybrid Asset Server
# ------------------------------------------------------------------------------
FROM nginx:1.27-alpine

LABEL maintainer="HirrApp Platform Engineering" \
      service="hyrrapp-frontend" \
      runtime="nginx-alpine"

# Remove default nginx static assets
RUN rm -rf /usr/share/nginx/html/*

# Copy production nginx configuration
COPY nginx.conf /etc/nginx/nginx.conf

# Copy compiled React application distribution
COPY --from=build-stage /app/dist /usr/share/nginx/html

# Copy unmigrated legacy workspaces & assets to maintain 100% backward compatibility
COPY app /usr/share/nginx/html/app
COPY assets /usr/share/nginx/html/assets
COPY auth /usr/share/nginx/html/auth
COPY css /usr/share/nginx/html/css
COPY js /usr/share/nginx/html/js

# Create non-root permissions and required cache directories
RUN touch /var/run/nginx.pid && \
    chown -R nginx:nginx /var/run/nginx.pid /var/cache/nginx /usr/share/nginx/html

# Expose standard HTTP port
EXPOSE 80

# Health check probe against dedicated /healthz endpoint
HEALTHCHECK --interval=30s --timeout=5s --start-period=5s --retries=3 \
  CMD wget --quiet --tries=1 --spider http://127.0.0.1/healthz || exit 1

CMD ["/bin/sh", "-c", "GH=\"${GATEWAY_HOST:-hyrrapp-gateway}\"; GP=\"${GATEWAY_PORT:-8080}\"; sed -i -e \"s|\\${GATEWAY_HOST:-hyrrapp-gateway}|${GH}|g\" -e \"s|\\${GATEWAY_PORT:-8080}|${GP}|g\" /etc/nginx/nginx.conf && exec nginx -g 'daemon off;'"]

