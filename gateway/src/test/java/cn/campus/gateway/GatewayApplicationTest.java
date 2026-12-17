package cn.campus.gateway;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.FilterDefinition;
import org.springframework.cloud.gateway.handler.predicate.PredicateDefinition;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(classes = App.class)
@ActiveProfiles("test")
public class GatewayApplicationTest {

    @Autowired
    private RouteDefinitionLocator routeDefinitionLocator;

    @Test
    public void routesLoadedTest() {
        List<RouteDefinition> routes =
                routeDefinitionLocator.getRouteDefinitions().collectList().block();
        assertNotNull(routes);
        Map<String, RouteDefinition> byId =
                routes.stream().collect(Collectors.toMap(RouteDefinition::getId, r -> r));

        assertEquals(8, routes.size());
        assertEquals("lb://user", byId.get("auth").getUri().toString());
        assertEquals("lb://user", byId.get("me").getUri().toString());
        assertEquals("lb://seat", byId.get("seats").getUri().toString());
        assertEquals("lb://reservation", byId.get("bookings").getUri().toString());
        assertEquals("lb://notification", byId.get("inbox").getUri().toString());
        assertEquals("lb://statistics", byId.get("admin-stats").getUri().toString());
    }

    @Test
    public void routePredicatesAndFiltersTest() {
        List<RouteDefinition> routes =
                routeDefinitionLocator.getRouteDefinitions().collectList().block();
        RouteDefinition seats = routes.stream()
                .filter(r -> "seats".equals(r.getId()))
                .findFirst()
                .orElseThrow();
        List<PredicateDefinition> predicates = seats.getPredicates();
        assertEquals(1, predicates.size());
        assertEquals("Path", predicates.get(0).getName());
        assertEquals("/api/seats", predicates.get(0).getArgs().get("_genkey_0"));

        List<FilterDefinition> filters = seats.getFilters();
        assertEquals(1, filters.size());
        assertEquals("StripPrefix", filters.get(0).getName());
        assertTrue(filters.get(0).getArgs().containsValue("1"));
    }
}
