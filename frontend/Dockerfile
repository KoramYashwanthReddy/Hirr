# ==============================================================================
# HirrApp Frontend Production Dockerfile (Vanilla JS / Nginx Alpine)
# ==============================================================================

FROM nginx:1.27-alpine

LABEL maintainer="HirrApp Platform Engineering" \
      service="hyrrapp-frontend" \
      runtime="nginx-alpine"

# Remove default nginx static assets
RUN rm -rf /usr/share/nginx/html/*

# Copy production nginx configuration
COPY nginx.conf /etc/nginx/nginx.conf

# Copy frontend static application assets
COPY app /usr/share/nginx/html/app
COPY assets /usr/share/nginx/html/assets
COPY auth /usr/share/nginx/html/auth
COPY css /usr/share/nginx/html/css
COPY js /usr/share/nginx/html/js
COPY landing /usr/share/nginx/html/landing
COPY *.html /usr/share/nginx/html/

# Create non-root permissions and required cache directories
RUN touch /var/run/nginx.pid && \
    chown -R nginx:nginx /var/run/nginx.pid /var/cache/nginx /usr/share/nginx/html

# Expose standard HTTP port
EXPOSE 80

# Health check probe against dedicated /healthz endpoint
HEALTHCHECK --interval=30s --timeout=5s --start-period=5s --retries=3 \
  CMD wget --quiet --tries=1 --spider http://localhost/healthz || exit 1

CMD ["nginx", "-g", "daemon off;"]

