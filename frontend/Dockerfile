FROM nginx:1.27-alpine
COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY vehicle-rental-service/src/main/resources/static/ /usr/share/nginx/html/
