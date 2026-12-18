# Navigator technologies and architecture

This guide describes the Spring Cloud technologies used by the Navigator project,
what each one does, how requests move through the system, and how to run and use
the applications.

## At a glance

```text
Client
  |
  | HTTP request: /api/v1/...
  v
Zuul API Gateway (:8080)
  | asks Eureka for navigator-service instances
  | Ribbon selects an instance
  v
Navigator API (:8081)
  |
  v
RouteController -> RouteService -> in-memory route store

Config Server (:8888) supplies application settings
Eureka Server (:8761) holds service registrations
```

In this implementation, the gateway and Navigator API are Eureka clients.
They fetch configuration from Config Server when they start and register with
Eureka. Zuul uses Ribbon to find and select a `navigator-service` instance.

## Technologies

### Spring Boot

Spring Boot runs each application as a standalone Java process with an embedded
web server. It replaces the previous Payara deployment for the Navigator API.
The API is now an executable JAR, as are Config Server, Eureka Server, and the
gateway.

The route API is the main application in this directory. Its HTTP endpoints are
implemented in `src/main/java/soa/resource/RouteController.java`; route
operations are handled by `RouteService`.

### Spring Cloud Config Server

Config Server provides configuration to the other applications from one
centralized endpoint. The Navigator project uses the Config Server's **native**
profile, which serves files packaged in the Config Server application rather
than fetching them from a remote Git repository.

Configuration files are in:

```text
config-server/src/main/resources/config-repo/
├── eureka-server.yml
├── gateway.yml
└── navigator-service.yml
```

Each application's `spring.application.name` determines which file Config
Server returns. For example, `navigator-service` requests the configuration
named `navigator-service`.

Useful endpoints:

```text
http://localhost:8888/navigator-service/default
http://localhost:8888/gateway/default
http://localhost:8888/eureka-server/default
```

These return JSON containing the requested configuration. The client
applications contact Config Server during startup. Restart a client after
changing configuration so it loads the new values.

### Eureka Service Discovery

Eureka is a registry of running service instances. Instead of requiring the
gateway to know the Navigator API's host and port, the API registers itself
under the service name `navigator-service`. The gateway looks up that name in
Eureka when forwarding a request.

The Eureka dashboard is available at <http://localhost:8761>. It should show
`NAVIGATOR-SERVICE` and `GATEWAY` as registered applications after both have
started. Eureka Server itself is configured not to register with or fetch from
another Eureka server.

Service registration is based on application names, not container names or a
fixed API address. When running in Docker Compose, the Eureka URL is changed
with the `EUREKA_SERVER_URL` environment variable.

### Zuul API Gateway

Zuul is the system's public HTTP entry point. Its configured route is:

```yaml
zuul:
  routes:
    navigator-api:
      path: /api/v1/**
      serviceId: navigator-service
      stripPrefix: false
```

So a request to `http://localhost:8080/api/v1/routes` is sent to an instance of
`navigator-service` with the same `/api/v1/routes` path. `stripPrefix: false`
is important because `/api/v1` is part of the API's own controller mapping.

Clients should normally call the gateway rather than address the API instance
directly. The API's port is still available for local troubleshooting.

### Ribbon client-side load balancing

Ribbon runs in the gateway. It obtains the available `navigator-service`
instances through Eureka and chooses an instance for each request. This is
client-side load balancing: the gateway makes the selection rather than
forwarding to a separate load-balancer server.

The current setup runs one Navigator API instance by default. Ribbon still
resolves the service through Eureka, but balancing across multiple instances
requires more than one healthy registration. The route store is currently
in-memory, so separate API instances would have separate data. Add shared
persistence before scaling if writes must be visible to every instance.

### Spring Boot Actuator

Actuator exposes operational endpoints used for health and basic service
information. For example:

```bash
curl http://localhost:8081/actuator/health
curl http://localhost:8080/actuator/health
```

The Navigator API and gateway expose `health` and `info`; the gateway also
exposes its Zuul `routes` endpoint.

## Request and startup flows

### Startup

1. Start Config Server. It serves the configuration files listed above.
2. Start Eureka Server. It loads its configuration from Config Server.
3. Start Navigator API. It loads `navigator-service.yml` and registers as
   `navigator-service`.
4. Start the gateway. It loads `gateway.yml` and registers as `gateway`.
5. Send client requests to the gateway on port `8080`.

The first application has no Config Server dependency. The other three require
Config Server to be available when they start; the API and gateway also need
Eureka for discovery.

### Example request

```bash
curl http://localhost:8080/api/v1/routes
```

The response contains the routes and pagination fields. To create a route:

```bash
curl -X POST http://localhost:8080/api/v1/route \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "Example route",
    "coordinates": {"x": 12, "y": 34.5},
    "distance": 75
  }'
```

Other operations include retrieving, updating, and deleting `/api/v1/routes/{id}`,
getting `/api/v1/route/minimum-name`, and querying the equal- or less-distance
endpoints. The API contract is also described in `swagger/MainService.yaml`.

## Run the applications

Use Java 11 and Maven. Run each command in a separate terminal, from the
`navigator` directory:

```bash
cd config-server && ../mvnw spring-boot:run
```

```bash
cd eureka-server && ../mvnw spring-boot:run
```

```bash
./mvnw spring-boot:run
```

```bash
cd api-gateway && ../mvnw spring-boot:run
```

The commands correspond to Config Server, Eureka Server, Navigator API, and
gateway, respectively. Start them in that order. See [README.md](README.md) for
the Docker Compose workflow.

When running outside Docker Compose, the defaults point to localhost. Set
`CONFIG_SERVER_URI` to change the Config Server address or `EUREKA_SERVER_URL`
to change the Eureka endpoint. Compose supplies container-network addresses for
these settings.

## Version note

The project uses Spring Boot `2.3.12.RELEASE` and Spring Cloud `Hoxton.SR12` to
meet the requirement for Netflix Zuul and Ribbon. These are legacy technologies
and are no longer the recommended stack for new Spring Cloud systems. The
project targets Java 11 for compatibility with this release line. A modern
upgrade would require replacing Zuul with Spring Cloud Gateway and Ribbon with
Spring Cloud LoadBalancer, which would be a separate migration.

## Scope note

These Config Server, Eureka, Ribbon, and Zuul changes apply to the Navigator
project. The separate `second-service` project has its own requirement to run
two copies behind HAProxy; it is not configured by this document.
