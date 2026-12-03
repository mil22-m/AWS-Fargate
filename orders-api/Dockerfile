FROM golang:1.22-alpine AS build
RUN apk add --no-cache gcc musl-dev
WORKDIR /app
COPY go.mod main.go ./
RUN go mod tidy
RUN CGO_ENABLED=1 GOOS=linux go build -o orders-api main.go

FROM alpine:3.20
RUN apk add --no-cache sqlite-libs
WORKDIR /app
COPY --from=build /app/orders-api .
EXPOSE 8002

CMD ["./orders-api"]