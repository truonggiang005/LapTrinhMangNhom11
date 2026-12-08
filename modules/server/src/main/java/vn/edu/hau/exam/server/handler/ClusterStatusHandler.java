package vn.edu.hau.exam.server.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.hau.exam.common.config.Config;
import vn.edu.hau.exam.common.dto.AuthToken;
import vn.edu.hau.exam.common.dto.Message;
import vn.edu.hau.exam.common.enums.ErrorCode;
import vn.edu.hau.exam.common.enums.MessageType;
import vn.edu.hau.exam.common.enums.UserRole;
import vn.edu.hau.exam.common.util.HmacUtil;
import vn.edu.hau.exam.common.util.JsonUtil;
import vn.edu.hau.exam.server.loadbalancer.LoadBalancer;
import vn.edu.hau.exam.server.network.SocketContext;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Handles ADMIN_STATUS and ADMIN_SET_ALGO when an admin client connects directly
 * to one of the 4 backend server ports (9001-9004) instead of Load Balancer port 9000.
 */
public class ClusterStatusHandler implements MessageHandler {

    private static final Logger log = LoggerFactory.getLogger(ClusterStatusHandler.class);
    private static final int PROBE_TIMEOUT_MS = 450;

    private final int localServerIndex;
    private final IntSupplier activeConnectionsSupplier;
    private final Supplier<LoadBalancer> loadBalancerSupplier;
    private final String hmacSecretKey;

    public ClusterStatusHandler(int localServerIndex,
                                IntSupplier activeConnectionsSupplier,
                                Supplier<LoadBalancer> loadBalancerSupplier) {
        this.localServerIndex = localServerIndex;
        this.activeConnectionsSupplier = activeConnectionsSupplier;
        this.loadBalancerSupplier = loadBalancerSupplier;
        this.hmacSecretKey = Config.getInstance().getHmacSecretKey();
    }

    @Override
    public Message handle(Message request, SocketContext ctx) {
        MessageType type = MessageType.valueOf(request.getType().toUpperCase());

        String tokenStr = request.getToken();
        AuthToken token = HmacUtil.parseAndVerifyToken(tokenStr, hmacSecretKey);
        if (token == null) {
            return Message.error(type, request.getRequestId(), ErrorCode.UNAUTHENTICATED,
                    "Phiên đăng nhập không hợp lệ hoặc đã hết hạn");
        }
        if (token.getRole() != UserRole.ADMIN) {
            return Message.error(type, request.getRequestId(), ErrorCode.FORBIDDEN,
                    "Chỉ quản trị viên mới có quyền thao tác quản trị cụm máy chủ");
        }

        LoadBalancer localLb = loadBalancerSupplier != null ? loadBalancerSupplier.get() : null;
        if (localLb != null) {
            return handleViaLoadBalancer(type, request, localLb);
        }

        // Direct connection to Server 2-4: forward to Load Balancer if alive; otherwise probe ports 9001-9004 directly.
        Config config = Config.getInstance();
        Message lbResponse = queryRemoteEndpoint(config.getLbHost(), config.getLbPort(), request);
        if (lbResponse != null) {
            lbResponse.setRequestId(request.getRequestId());
            return lbResponse;
        }

        if (type == MessageType.ADMIN_SET_ALGO) {
            return Message.error(MessageType.ADMIN_SET_ALGO, request.getRequestId(), ErrorCode.NO_SERVER_AVAILABLE,
                    "Không kết nối được Load Balancer (cổng " + config.getLbPort() + ") để thay đổi thuật toán");
        }

        return Message.ok(MessageType.ADMIN_STATUS, request.getRequestId(), buildDirectProbePayload(config));
    }

    private Message handleViaLoadBalancer(MessageType type, Message request, LoadBalancer lb) {
        if (type == MessageType.ADMIN_STATUS) {
            return Message.ok(MessageType.ADMIN_STATUS, request.getRequestId(), lb.buildStatusPayload());
        }
        try {
            String algo = lb.applyAdminConfig(request.getPayload());
            return Message.ok(MessageType.ADMIN_SET_ALGO, request.getRequestId(), Map.of("algorithm", algo));
        } catch (Exception e) {
            return Message.error(MessageType.ADMIN_SET_ALGO, request.getRequestId(), ErrorCode.BAD_REQUEST, e.getMessage());
        }
    }

    private Map<String, Object> buildDirectProbePayload(Config config) {
        List<CompletableFuture<Map<String, Object>>> probeFutures = new ArrayList<>(4);
        for (int i = 1; i <= 4; i++) {
            final int idx = i;
            probeFutures.add(CompletableFuture.supplyAsync(() -> probeServerNode(config, idx)));
        }

        List<Map<String, Object>> serversList = new ArrayList<>(4);
        List<String> downServers = new ArrayList<>();
        for (CompletableFuture<Map<String, Object>> f : probeFutures) {
            Map<String, Object> row = f.join();
            serversList.add(row);
            if (!"UP".equalsIgnoreCase(String.valueOf(row.get("status")))) {
                downServers.add("server-" + row.get("serverId"));
            }
        }

        int localConns = activeConnectionsSupplier != null ? activeConnectionsSupplier.getAsInt() : 0;
        Map<String, Object> payload = new HashMap<>();
        payload.put("algorithm", "WEIGHTED_LEAST_CONNECTIONS");
        payload.put("totalConnections", localConns);
        payload.put("activeSessions", localConns);
        payload.put("failoverCount", 0);
        payload.put("downServers", downServers);
        payload.put("servers", serversList);
        return payload;
    }

    private Map<String, Object> probeServerNode(Config config, int serverIdx) {
        String host = config.getServerHost(serverIdx);
        int port = config.getServerPort(serverIdx);
        int weight = config.getServerWeight(serverIdx);

        long start = System.currentTimeMillis();
        boolean up = false;
        long rtt = 0;

        if (serverIdx == localServerIndex) {
            up = true;
        } else {
            Message ping = Message.request(MessageType.PING, "DIRECT-PROBE-" + serverIdx + "-" + UUID.randomUUID());
            Message pong = queryRemoteEndpoint(host, port, ping);
            if (pong != null && pong.isOk()) {
                up = true;
                rtt = Math.max(1L, System.currentTimeMillis() - start);
            }
        }

        Map<String, Object> node = new HashMap<>();
        node.put("serverId", serverIdx);
        node.put("host", host);
        node.put("port", port);
        node.put("status", up ? "UP" : "DOWN");
        node.put("activeConnections", serverIdx == localServerIndex && activeConnectionsSupplier != null
                ? activeConnectionsSupplier.getAsInt() : 0);
        node.put("baseWeight", weight);
        node.put("effectiveWeight", up ? (double) weight : 0.0);
        node.put("clockSkewMs", 0L);
        node.put("avgResponseTimeMs", (double) rtt);
        node.put("lastPongTime", up ? System.currentTimeMillis() : 0L);
        return node;
    }

    private Message queryRemoteEndpoint(String host, int port, Message req) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), PROBE_TIMEOUT_MS);
            socket.setSoTimeout(PROBE_TIMEOUT_MS);
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            writer.write(JsonUtil.toJson(req) + "\n");
            writer.flush();
            String line = reader.readLine();
            if (line == null || line.isBlank()) {
                return null;
            }
            return JsonUtil.fromJson(line.trim(), Message.class);
        } catch (Exception e) {
            log.debug("Remote probe {}:{} unreachable: {}", host, port, e.getMessage());
            return null;
        }
    }
}
