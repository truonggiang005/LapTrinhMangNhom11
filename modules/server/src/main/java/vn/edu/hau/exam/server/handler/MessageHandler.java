package vn.edu.hau.exam.server.handler;

import vn.edu.hau.exam.common.dto.Message;
import vn.edu.hau.exam.server.network.SocketContext;

/**
 * Strategy interface for handling specific Message types.
 */
public interface MessageHandler {

    /**
     * Handles an incoming message and returns the response message.
     */
    Message handle(Message request, SocketContext ctx) throws Exception;
}
