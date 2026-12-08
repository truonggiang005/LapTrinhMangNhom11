package vn.edu.hau.exam.server.loadbalancer;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LoadBalancerStatusTest {

    @Test
    void initialClusterStatusReportsAllFourPortsNonUpWhenServersNotStarted() {
        LoadBalancer lb = new LoadBalancer(19000);
        Map<String, Object> payload = lb.buildStatusPayload();

        assertEquals(0, payload.get("activeSessions"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> servers = (List<Map<String, Object>>) payload.get("servers");
        assertEquals(4, servers.size());

        for (int i = 0; i < 4; i++) {
            Map<String, Object> row = servers.get(i);
            assertEquals(i + 1, row.get("serverId"));
            assertEquals(9001 + i, row.get("port"));
            assertEquals(ServerStatus.UNKNOWN.name(), row.get("status"));
        }

        // Simulate 3 failed heartbeats on server 2 -> DOWN
        BackendServerInfo s2 = lb.getBackendServer(2);
        assertNotNull(s2);
        s2.recordFailure();
        s2.recordFailure();
        s2.recordFailure();
        assertEquals(ServerStatus.DOWN, s2.getStatus());
        assertTrue(lb.getDownServerIds().contains("server-2"));
    }
}
