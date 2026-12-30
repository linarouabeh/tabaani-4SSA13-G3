FROM node:22-alpine
WORKDIR /app
ENV NODE_ENV=production
COPY package*.json ./
RUN npm ci --omit=dev
COPY src ./src
USER node
EXPOSE 8085
HEALTHCHECK --interval=10s --timeout=3s --start-period=15s --retries=10 CMD wget -qO- http://127.0.0.1:8085/actuator/health || exit 1
CMD ["node", "src/server.js"]
