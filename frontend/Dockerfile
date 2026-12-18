# syntax=docker/dockerfile:1

# ---------- build stage ----------
FROM node:22-alpine AS build
WORKDIR /app

# Copy manifests before the sources so `npm ci` caches in its own layer and only
# re-runs when dependencies change.
COPY package.json package-lock.json ./

# `npm ci` (not `npm install`) installs exactly what package-lock.json pins,
# which is what makes the build reproducible.
RUN npm ci

COPY . .

# Vite emits static assets to dist/. Nothing in this app needs a Node runtime
# at serve time, which is why the runtime stage below is nginx, not node.
RUN npm run build

# ---------- runtime stage ----------
FROM nginx:alpine AS runtime

# React Router uses BrowserRouter, so /notebook is not a real file. This config
# adds the try_files fallback that serves index.html for unknown paths.
COPY nginx.conf /etc/nginx/conf.d/default.conf

COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80
