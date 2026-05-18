FROM node:20-alpine AS deps
WORKDIR /app
RUN corepack enable && corepack prepare pnpm@9.0.0 --activate
COPY package.json pnpm-lock.yaml* ./
RUN pnpm install --frozen-lockfile=false

FROM node:20-alpine AS builder
WORKDIR /app
RUN corepack enable && corepack prepare pnpm@9.0.0 --activate
COPY --from=deps /app/node_modules ./node_modules
COPY . .
RUN pnpm build

FROM node:20-alpine AS runner
WORKDIR /app
ENV NODE_ENV=production
RUN addgroup -S reechi && adduser -S reechi -G reechi
COPY --from=builder --chown=reechi:reechi /app/dist ./dist
COPY --from=builder --chown=reechi:reechi /app/node_modules ./node_modules
COPY --from=builder --chown=reechi:reechi /app/package.json ./
USER reechi
EXPOSE 3000
CMD ["node", "dist/main.js"]
