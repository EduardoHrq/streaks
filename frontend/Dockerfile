# Estágio 1: compila o site estático (Next com output: 'export' gera a pasta out/).
FROM node:24-alpine AS build
WORKDIR /app

# Copia só os manifestos primeiro: a camada do `npm ci` fica em cache
# enquanto as dependências não mudarem, mesmo que o código mude.
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
# NODE_ENV=production ativa o output: 'export' do next.config.ts.
ENV NODE_ENV=production
RUN npm run build

# Estágio 2: só o nginx e os arquivos estáticos (sem Node na imagem final).
# A variante "unprivileged" roda como uid 101 (sem root) e escuta na 8080.
FROM nginxinc/nginx-unprivileged:1.29-alpine
COPY --from=build /app/out /usr/share/nginx/html
# A config do nginx (proxy de /api etc.) virá de um ConfigMap montado em
# /etc/nginx/conf.d/default.conf; até lá vale a config padrão da imagem.
EXPOSE 8080
