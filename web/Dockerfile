FROM nginx:1.27-alpine

# SPA static files copied from the Spring Boot static folder
COPY src/main/resources/static/ /usr/share/nginx/html/

# Reverse-proxy config for /api and /actuator
COPY web/nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

# healthcheck so compose waits for nginx to be ready
HEALTHCHECK --interval=10s --timeout=3s --retries=5 \
    CMD wget --quiet --tries=1 --spider http://127.0.0.1/ || exit 1
