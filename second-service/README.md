# Second Service

This Spring Boot API can be run as two identical containers behind HAProxy.
Clients send requests to HAProxy; it distributes them between healthy service
instances using round-robin balancing.

## Run the load-balanced deployment

Prerequisites: Java 17, Maven, Docker, and Docker Compose.

Build the executable JAR and start both application instances plus HAProxy:

```bash
mvn clean package
docker compose up --build -d
```

HAProxy listens on <http://localhost:8082>. It forwards requests to the two
backends on the Docker network. The backend containers both listen on port 8081,
but their ports are not published directly to the host.

Useful commands:

```bash
docker compose ps
docker compose logs -f haproxy
docker compose down
```

HAProxy checks each backend using `GET /actuator/health`. A backend that fails
the configured checks is temporarily removed from rotation and is added back
after it recovers. `haproxy/haproxy.cfg` contains the balancing and health-check
configuration.

The host port 8082 is intentional: it avoids conflicting with the Navigator
project's Zuul gateway on port 8080. The Navigator gateway must be running for
requests that call the main route API.

## API endpoints

Send requests through HAProxy rather than to an individual container:

```text
GET  http://localhost:8082/navigator/routes/{id-from}/{id-to}/{order-by}
POST http://localhost:8082/navigator/route/add/{id-from}/{id-to}/{distance}
```

For example:

```bash
curl 'http://localhost:8082/navigator/routes/1/100/id,name?sortDirection=ASC'
```

Example create request:

```bash
curl -X POST http://localhost:8082/navigator/route/add/1/2/100 \
  -H 'Content-Type: application/json' \
  -d '{"name":"Route A","coordinates":{"x":1.5,"y":2.5}}'
```

The application health endpoint can also be requested through HAProxy:

```bash
curl http://localhost:8082/actuator/health
```

The endpoint contract is documented in `swagger/SecondService.yaml`.

## How the load balancing works

Both backend containers use the same image and run the same Spring Boot
application. Each listens on port 8081 inside its own container. Docker Compose
places the backends and HAProxy on a private network, so clients only need to
know HAProxy's host address and port.

HAProxy's `roundrobin` policy selects the next healthy backend for each request.
The active health check uses Spring Boot Actuator's health endpoint. There is no
session affinity configured.

The service's Navigator API URL is configurable with
`NAVIGATOR_API_BASE_URL`. When run directly on the host, the default is
`http://localhost:8080/api/v1`. Compose sets it to
`http://host.docker.internal:8080/api/v1` so containers can reach the Navigator
gateway on the host. Override `NAVIGATOR_API_BASE_URL` in the environment when
the gateway is at a different address.

This second service does not maintain shared local state between instances; its
route operations call the Navigator API. The Navigator API currently stores
routes in memory, so its own persistence and scaling limitations are separate
from the HAProxy setup here.

## Run one instance locally

For development without Docker:

```bash
mvn spring-boot:run
```

The local application listens on port 8081 by default. Configure its downstream
Navigator URL with the `NAVIGATOR_API_BASE_URL` environment variable if needed.
