# Image frontend — Node.js 22 LTS, Astro SSR (adapter Node standalone)
FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
ARG PUBLIC_WEB_URL=http://localhost:4321
ARG PUBLIC_API_URL=http://localhost:8080/api/v1
ARG PUBLIC_S3_URL=http://localhost:9000
ARG PUBLIC_USE_MOCK=true
ARG PUBLIC_REAL_API=auth,profile,security,upload,product,search,shop,address,wishlist,follow,coins,vendor,banner,audit,rbac,users,catalog,admin-catalog,commission,seller-products,catalog-products,product-moderation,catalog-proposals,cart,checkout,payment,checkout-vouchers,orders,seller-orders,vouchers,flash-sales,seller-vouchers,seller-flash-sales,admin-vouchers,admin-flash-sales,refunds,seller-refunds,admin-disputes,chat,notifications,platform-notifications,ledger,cod-remittances,seller-wallet,admin-withdrawals,seller-dashboard,seller-analytics,admin-dashboard,vacation,reviews,seller-reviews,review-moderation,sentiment,bank-transactions,carrier-claims,settlements,payment-refunds,seller-search,brands,campaigns
ENV PUBLIC_WEB_URL=$PUBLIC_WEB_URL \
    PUBLIC_API_URL=$PUBLIC_API_URL \
    PUBLIC_S3_URL=$PUBLIC_S3_URL \
    PUBLIC_USE_MOCK=$PUBLIC_USE_MOCK \
    PUBLIC_REAL_API=$PUBLIC_REAL_API
RUN npm run build

FROM node:22-alpine
WORKDIR /app
ENV NODE_ENV=production HOST=0.0.0.0 PORT=4321
COPY --from=build /app/package*.json ./
RUN npm ci --omit=dev
COPY --from=build /app/dist ./dist
USER node
EXPOSE 4321
CMD ["node", "./dist/server/entry.mjs"]
