package soa.resource;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import soa.dto.ErrorResponse;
import soa.dto.RouteRequest;
import soa.dto.RouteResponse;
import soa.model.Route;
import soa.service.RouteService;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = "*")
public class RouteController {

    private final RouteService routeService;

    public RouteController(RouteService routeService) {
        this.routeService = routeService;
    }

    @GetMapping("/routes")
    public ResponseEntity<RouteResponse> getRoutes(
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(defaultValue = "10") Integer limit,
            @RequestParam(required = false) Integer offset,
            @RequestParam(required = false) List<String> sort,
            @RequestParam(defaultValue = "ASC") String sortDirection,
            @RequestParam(required = false) List<String> filter) {
        if (page < 0) {
            throw new IllegalArgumentException("Page must be >= 0");
        }
        if (pageSize < 1) {
            throw new IllegalArgumentException("PageSize must be >= 1");
        }

        List<Route> routes = routeService.getRoutes(
                page, pageSize, limit, offset, sort, sortDirection, filter);
        int total = routeService.getTotalCount(filter);
        return ResponseEntity.ok(new RouteResponse(routes, total, page, pageSize, limit, offset));
    }

    @PostMapping("/route")
    public ResponseEntity<Route> createRoute(@RequestBody RouteRequest routeRequest) {
        if (routeRequest.getName() == null || routeRequest.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Route name is required and cannot be empty");
        }
        if (routeRequest.getCoordinates() == null) {
            throw new IllegalArgumentException("Coordinates are required");
        }
        if (routeRequest.getCoordinates().getX() == null) {
            throw new IllegalArgumentException("Coordinates x is required");
        }
        if (routeRequest.getCoordinates().getX() <= -617) {
            throw new IllegalArgumentException("Coordinates x must be > -617");
        }
        if (routeRequest.getDistance() == null || routeRequest.getDistance() <= 1) {
            throw new IllegalArgumentException("Distance is required and must be > 1");
        }
        if (routeRequest.getTo() != null && routeRequest.getTo().getX() == null) {
            throw new IllegalArgumentException("LocationTo x cannot be null");
        }

        Route route = new Route();
        route.setName(routeRequest.getName());
        route.setCoordinates(routeRequest.getCoordinates());
        route.setFrom(routeRequest.getFrom());
        route.setTo(routeRequest.getTo());
        route.setDistance(routeRequest.getDistance());
        return ResponseEntity.ok(routeService.addRoute(route));
    }

    @GetMapping("/routes/{id}")
    public ResponseEntity<?> getRouteById(@PathVariable long id) {
        if (id < 1) {
            throw new IllegalArgumentException("ID must be greater than 0");
        }
        Optional<Route> route = routeService.getRouteById(id);
        return route.<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(new ErrorResponse("NotFound", "Route not found with id: " + id)));
    }

    @PutMapping("/routes/{id}")
    public ResponseEntity<?> updateRoute(@PathVariable long id, @RequestBody RouteRequest routeRequest) {
        if (id < 1) {
            throw new IllegalArgumentException("ID must be greater than 0");
        }
        if (routeRequest == null) {
            throw new IllegalArgumentException("Request body is required");
        }

        Optional<Route> existingRouteOpt = routeService.getRouteById(id);
        if (!existingRouteOpt.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse("NotFound", "Route not found with id: " + id));
        }

        Route existingRoute = existingRouteOpt.get();
        if (routeRequest.getName() != null && routeRequest.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Route name cannot be empty");
        }
        if (routeRequest.getCoordinates() != null) {
            if (routeRequest.getCoordinates().getX() == null) {
                throw new IllegalArgumentException("Coordinates x is required");
            }
            if (routeRequest.getCoordinates().getX() <= -617) {
                throw new IllegalArgumentException("Coordinates x must be > -617");
            }
        }
        if (routeRequest.getDistance() != null && routeRequest.getDistance() <= 1) {
            throw new IllegalArgumentException("Distance must be > 1");
        }
        if (routeRequest.getTo() != null && routeRequest.getTo().getX() == null) {
            throw new IllegalArgumentException("LocationTo x cannot be null");
        }

        if (routeRequest.getName() != null) {
            existingRoute.setName(routeRequest.getName());
        }
        if (routeRequest.getCoordinates() != null) {
            existingRoute.setCoordinates(routeRequest.getCoordinates());
        }
        if (routeRequest.getFrom() != null) {
            existingRoute.setFrom(routeRequest.getFrom());
        }
        if (routeRequest.getTo() != null) {
            existingRoute.setTo(routeRequest.getTo());
        }
        if (routeRequest.getDistance() != null) {
            existingRoute.setDistance(routeRequest.getDistance());
        }

        Optional<Route> updatedRoute = routeService.updateRoute(id, existingRoute);
        return updatedRoute.<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(new ErrorResponse("NotFound", "Route not found with id: " + id)));
    }

    @DeleteMapping("/routes/{id}")
    public ResponseEntity<ErrorResponse> deleteRoute(@PathVariable long id) {
        if (id < 1) {
            throw new IllegalArgumentException("ID must be greater than 0");
        }
        if (routeService.deleteRoute(id)) {
            return ResponseEntity.ok(new ErrorResponse("Success", "Route deleted successfully"));
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse("NotFound", "Route not found with id: " + id));
    }

    @GetMapping("/route/minimum-name")
    public ResponseEntity<?> getRouteWithMinimumName() {
        Optional<Route> route = routeService.getRouteWithMinimumName();
        return route.<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(new ErrorResponse("NotFound", "No routes found")));
    }

    @GetMapping("/routes/equal-distance/{distance}")
    public ResponseEntity<RouteResponse> getRoutesWithEqualDistance(@PathVariable String distance) {
        long parsedDistance = parseDistance(distance);
        if (parsedDistance <= 1) {
            throw new IllegalArgumentException("Distance must be > 1");
        }

        RouteResponse response = new RouteResponse();
        response.setRoutes(routeService.getRoutesWithEqualDistance(parsedDistance));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/routes/less-distance/{distance}")
    public ResponseEntity<RouteResponse> getRoutesWithLessDistance(@PathVariable String distance) {
        long parsedDistance = parseDistance(distance);
        if (parsedDistance <= 1) {
            throw new IllegalArgumentException("Distance must be > 1");
        }

        RouteResponse response = new RouteResponse();
        response.setRoutes(routeService.getRoutesWithLessDistance(parsedDistance));
        return ResponseEntity.ok(response);
    }

    private long parseDistance(String distance) {
        try {
            return Long.parseLong(distance);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Distance must be a valid number");
        }
    }
}
