FROM node:20-alpine

WORKDIR /app

COPY docker-preview/ ./docker-preview/
COPY .env.example ./

ENV PORT=3000
EXPOSE 3000

CMD ["node", "docker-preview/server.js"]
