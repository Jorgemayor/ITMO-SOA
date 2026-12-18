# Navigator

Navigator is a Spring Boot route API behind a Spring Cloud Netflix Zuul gateway.
The Config Server and Eureka Server are separate applications in this project.
The gateway uses Eureka service discovery and Ribbon to resolve `navigator-service`.

The Navigator services use Spring Boot 2.3.12 and Spring Cloud Hoxton.SR12 because
the requested Zuul and Ribbon integrations are from that legacy Spring Cloud
release line. Java 11 is the supported runtime for these versions.

## Applications and ports

| Application | Port | Purpose |
| --- | ---: | --- |
| Config Server | 8888 | Serves configuration from `config-server/src/main/resources/config-repo` |
| Eureka Server | 8761 | Service registry |
| Navigator API | 8081 | Route API; registers as `navigator-service` |
| Zuul Gateway | 8080 | Public entry point; routes `/api/v1/**` to Navigator API |

## Run locally

Use Java 11 and Maven. Start each application in a separate terminal, in this order.
Run each command from the `navigator` directory:

Config Server:
```bash
cd config-server && ../mvnw spring-boot:run
```

Eureka Server:
```bash
cd eureka-server && ../mvnw spring-boot:run
```

Navigator API:
```bash
./mvnw spring-boot:run
```

Zuul Gateway:
```bash
cd api-gateway && ../mvnw spring-boot:run
```

The Config Server must be available before Eureka, the API, and the gateway start.
The defaults target localhost. Override `CONFIG_SERVER_URI` or
`EUREKA_SERVER_URL` when running the applications in another environment.

## Run with Docker Compose

Build the four executable JARs, then start the services:

```bash
./mvnw clean package
(cd config-server && ../mvnw clean package)
(cd eureka-server && ../mvnw clean package)
(cd api-gateway && ../mvnw clean package)
docker compose up --build
```

or 

```bash
docker compose up --build --scale navigator-service=2
```

for multiple instances

Open the Eureka dashboard at <http://localhost:8761> and send API requests through
the gateway at <http://localhost:8080>.

## API

The existing route API is available directly on port 8081 for local development
and through the gateway on port 8080:

```bash
curl http://localhost:8080/api/v1/routes
```

The gateway keeps the `/api/v1` prefix so the public paths match the API paths.
Configuration for the API, gateway, and Eureka Server is under
`config-server/src/main/resources/config-repo`.

The route store is currently in memory. Running multiple Navigator API instances
behind Ribbon would give each instance independent route data; use shared
persistence before scaling the API if writes must be visible across instances.
