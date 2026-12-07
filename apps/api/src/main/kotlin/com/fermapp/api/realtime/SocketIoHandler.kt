package com.fermapp.api.realtime

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fermapp.api.common.error.ApiException
import com.fermapp.api.persistence.repository.FarmMembershipRepository
import com.fermapp.api.realtime.TelemetryIngestor.DeviceIdentity
import com.fermapp.api.security.AuthContext
import com.fermapp.api.security.JwtService
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator
import org.springframework.web.socket.handler.TextWebSocketHandler

/**
 * A socket.io v4 server (Engine.IO protocol 4, Socket.IO protocol 5) over the WebSocket
 * transport, on the same port as the API, so the app's `socket.io-client` connects
 * unchanged with `transports: ['websocket']`.
 *
 * - Namespace `/`: the CONNECT packet carries `{ token }`; a valid access token joins
 *   the farm and user rooms, otherwise the client gets `connect_error` "UNAUTHORIZED".
 * - Namespace `/iot`: sensors authenticate with `{ deviceKey }` and send
 *   `telemetry` events; the acknowledgement is `{ ok, accepted }` or `{ ok: false, error }`.
 */
@Component
class SocketIoHandler(
    private val mapper: ObjectMapper,
    private val jwtService: JwtService,
    private val hub: RealtimeHub,
    private val telemetry: TelemetryIngestor,
    private val memberships: FarmMembershipRepository,
) : TextWebSocketHandler() {

    private class Connection(
        val session: WebSocketSession,
        val sid: String,
        val namespaces: MutableMap<String, Any>,
        val heartbeat: ScheduledFuture<*>,
    ) {
        val openedAt: Long = System.currentTimeMillis()
        val failedConnects = AtomicInteger()

        @Volatile
        var lastPong: Long = System.currentTimeMillis()

        /** The access token the default namespace joined with; re-checked on every heartbeat. */
        @Volatile
        var token: String? = null
    }

    /** A parsed Socket.IO packet: type, namespace, optional acknowledgement id and JSON data. */
    private class Packet(val type: Char, val namespace: String, val ackId: Long?, val data: JsonNode?)

    private val connections = ConcurrentHashMap<String, Connection>()
    private val scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofVirtual().factory())

    override fun afterConnectionEstablished(raw: WebSocketSession) {
        val session = ConcurrentWebSocketSessionDecorator(raw, 10_000, 512 * 1024)
        val sid = newSid()
        val heartbeat = scheduler.scheduleAtFixedRate({ ping(raw.id) }, PING_INTERVAL_MS, PING_INTERVAL_MS, TimeUnit.MILLISECONDS)
        connections[raw.id] = Connection(session, sid, ConcurrentHashMap(), heartbeat)
        val open = mapper.writeValueAsString(
            mapOf(
                "sid" to sid,
                "upgrades" to emptyArray<String>(),
                "pingInterval" to PING_INTERVAL_MS,
                "pingTimeout" to PING_TIMEOUT_MS,
                "maxPayload" to MAX_PAYLOAD,
            ),
        )
        session.sendMessage(TextMessage("0$open"))
    }

    private fun ping(id: String) {
        val connection = connections[id] ?: return
        try {
            val now = System.currentTimeMillis()
            if (now - connection.lastPong > PING_INTERVAL_MS + PING_TIMEOUT_MS) {
                connection.session.close(CloseStatus.GOING_AWAY)
                return
            }
            // A socket that never joins a namespace holds a connection for nothing.
            if (connection.namespaces.isEmpty() && now - connection.openedAt > CONNECT_TIMEOUT_MS) {
                connection.session.close(CloseStatus.POLICY_VIOLATION)
                return
            }
            if (connection.namespaces["/"] != null) {
                // The database check runs off the shared heartbeat thread.
                Thread.ofVirtual().start { revalidate(connection) }
            }
            connection.session.sendMessage(TextMessage("2"))
        } catch (error: IOException) {
            log.debug("Ping failed: {}", error.message)
        } catch (error: IllegalStateException) {
            log.debug("Ping failed: {}", error.message)
        }
    }

    /**
     * Closes an app socket whose token has expired, or whose user was removed from the farm or
     * given another role, so farm events stop reaching them; the client reconnects with a fresh token.
     */
    private fun revalidate(connection: Connection) {
        val joined = connection.namespaces["/"] as? AuthContext ?: return
        val stillValid = try {
            val context = jwtService.verify(connection.token ?: "")
            context == joined && isCurrentMember(context)
        } catch (error: ApiException) {
            false
        } catch (error: RuntimeException) {
            log.debug("Socket revalidation failed: {}", error.message)
            return
        }
        if (!stillValid) {
            hub.leaveAll(connection.session)
            connection.namespaces.remove("/")
            try {
                connection.session.close(CloseStatus.POLICY_VIOLATION)
            } catch (error: IOException) {
                log.debug("Socket close failed: {}", error.message)
            }
        }
    }

    private fun isCurrentMember(context: AuthContext): Boolean =
        memberships.findByFarmIdAndUserId(context.farmId, context.userId).map { it.role == context.role }.orElse(false)

    override fun handleTextMessage(raw: WebSocketSession, message: TextMessage) {
        val connection = connections[raw.id]
        val text = message.payload
        if (connection == null || text.isEmpty()) {
            return
        }
        when (text[0]) {
            '3' -> connection.lastPong = System.currentTimeMillis()
            '1' -> raw.close(CloseStatus.NORMAL)
            '4' -> handleSocketPacket(connection, text.substring(1))
            else -> {
                // Engine.IO upgrade and noop packets need no answer on a pure WebSocket transport.
            }
        }
    }

    private fun parse(text: String): Packet {
        val type = text[0]
        var index = 1
        var namespace = "/"
        if (index < text.length && text[index] == '/') {
            val comma = text.indexOf(',', index)
            namespace = if (comma < 0) text.substring(index) else text.substring(index, comma)
            index = if (comma < 0) text.length else comma + 1
        }
        val ackStart = index
        while (index < text.length && Character.isDigit(text[index])) {
            index++
        }
        val ackId = if (index > ackStart) text.substring(ackStart, index).toLong() else null
        val data = if (index < text.length) mapper.readTree(text.substring(index)) else null
        return Packet(type, namespace, ackId, data)
    }

    private fun prefix(namespace: String): String = if (namespace == "/") "" else "$namespace,"

    private fun send(connection: Connection, packet: String) {
        try {
            connection.session.sendMessage(TextMessage(packet))
        } catch (error: IOException) {
            log.debug("Socket send failed: {}", error.message)
        } catch (error: IllegalStateException) {
            log.debug("Socket send failed: {}", error.message)
        }
    }

    private fun connectError(connection: Connection, namespace: String, reason: String) {
        send(connection, "44" + prefix(namespace) + mapper.writeValueAsString(mapOf("message" to reason)))
        // Each failed CONNECT costs a token check or a database lookup: stop guessing early.
        if (connection.failedConnects.incrementAndGet() >= MAX_FAILED_CONNECTS) {
            try {
                connection.session.close(CloseStatus.POLICY_VIOLATION)
            } catch (error: IOException) {
                log.debug("Socket close failed: {}", error.message)
            }
        }
    }

    private fun handleSocketPacket(connection: Connection, text: String) {
        if (text.isEmpty()) {
            return
        }
        val packet = parse(text)
        when (packet.type) {
            '0' -> connect(connection, packet)
            '1' -> connection.namespaces.remove(packet.namespace)
            '2' -> event(connection, packet)
            else -> {
                // Acknowledgements from the client and binary packets are not used by the app.
            }
        }
    }

    private fun connect(connection: Connection, packet: Packet) {
        val auth = packet.data ?: mapper.createObjectNode()
        when (packet.namespace) {
            "/" -> {
                try {
                    val token = auth.path("token").asText("")
                    val context = jwtService.verify(token)
                    // A token issued before a removal or role change is refused, so the
                    // client renews it and joins with its current role.
                    if (!isCurrentMember(context)) {
                        connectError(connection, "/", "UNAUTHORIZED")
                        return
                    }
                    connection.token = token
                    hub.join(connection.session, RealtimeHub.farmRoom(context.farmId))
                    hub.join(connection.session, RealtimeHub.userRoom(context.userId))
                    connection.namespaces["/"] = context
                } catch (error: ApiException) {
                    connectError(connection, "/", "UNAUTHORIZED")
                    return
                }
            }
            IOT -> {
                val device = try {
                    telemetry.authenticate(auth.path("deviceKey").asText(""))
                } catch (error: RuntimeException) {
                    null
                }
                if (device == null) {
                    connectError(connection, IOT, "UNAUTHORIZED")
                    return
                }
                connection.namespaces[IOT] = device
            }
            else -> {
                connectError(connection, packet.namespace, "Invalid namespace")
                return
            }
        }
        send(connection, "40" + prefix(packet.namespace) + mapper.writeValueAsString(mapOf("sid" to newSid())))
    }

    private fun event(connection: Connection, packet: Packet) {
        if (packet.namespace != IOT) {
            return
        }
        val device = connection.namespaces[IOT] as? DeviceIdentity ?: return
        val data = packet.data
        if (data == null || !data.isArray || data.path(0).asText() != "telemetry") {
            return
        }
        val payload = if (data.size() > 1) data.get(1) else null
        val result: Map<String, Any> = try {
            if (!telemetry.allowStream(device)) {
                mapOf("ok" to false, "error" to "RATE_LIMITED")
            } else {
                ingestPayload(device, payload)
            }
        } catch (error: RuntimeException) {
            log.error("WebSocket telemetry failed", error)
            mapOf("ok" to false, "error" to "INGEST_FAILED")
        }
        if (packet.ackId != null) {
            val args = mapper.createArrayNode()
            args.add(mapper.valueToTree<JsonNode>(result))
            send(connection, "43" + prefix(IOT) + packet.ackId + mapper.writeValueAsString(args))
        }
    }

    private fun ingestPayload(device: DeviceIdentity, payload: JsonNode?): Map<String, Any> {
        val accepted = telemetry.ingest(device, payload)
        return if (accepted.isPresent) {
            mapOf("ok" to true, "accepted" to accepted.asInt)
        } else {
            mapOf("ok" to false, "error" to "INVALID_PAYLOAD")
        }
    }

    override fun afterConnectionClosed(raw: WebSocketSession, status: CloseStatus) {
        val connection = connections.remove(raw.id) ?: return
        connection.heartbeat.cancel(false)
        hub.leaveAll(connection.session)
    }

    override fun handleTransportError(raw: WebSocketSession, exception: Throwable) {
        log.debug("Socket transport error: {}", exception.message)
    }

    fun shutdown() {
        scheduler.shutdownNow()
        hub.shutdown()
    }

    private companion object {
        val log = LoggerFactory.getLogger(SocketIoHandler::class.java)
        const val PING_INTERVAL_MS = 25_000L
        const val PING_TIMEOUT_MS = 20_000L
        const val MAX_PAYLOAD = 1_000_000
        const val IOT = "/iot"
        const val CONNECT_TIMEOUT_MS = 30_000L
        const val MAX_FAILED_CONNECTS = 5

        fun newSid(): String = UUID.randomUUID().toString().replace("-", "")
    }
}
