FROM node:24-alpine AS build
WORKDIR /app
COPY package*.json .
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
RUN npm run build
FROM nginx:alpine
COPY nginx.conf /etc/nginx/nginx.conf
COPY --from=build /app/dist/browser /usr/share/nginx/html
