package com.destify.network

import io.socket.client.IO
import io.socket.client.Socket
import io.socket.emitter.Emitter
import org.json.JSONObject

object SocketManager {
    private var socket: Socket? = null

    fun connect() {
        if (socket == null || socket?.connected() == false) {
            socket = IO.socket(ApiClient.BASE_URL)
        }
        socket?.connect()
    }

    fun disconnect() {
        socket?.disconnect()
        socket?.off()
        socket = null
    }

    fun joinRoom(sessionId: String, name: String) {
        socket?.emit("join-room", JSONObject().apply {
            put("sessionId", sessionId)
            put("name", name)
        })
    }

    fun sendLocation(sessionId: String, name: String, lat: Double, lng: Double) {
        socket?.emit("location-update", JSONObject().apply {
            put("sessionId", sessionId)
            put("name", name)
            put("lat", lat)
            put("lng", lng)
        })
    }

    fun sendAlert(sessionId: String, name: String, message: String) {
        socket?.emit("send-alert", JSONObject().apply {
            put("sessionId", sessionId)
            put("name", name)
            put("message", message)
        })
    }

    fun leaveRoom(sessionId: String, name: String) {
        socket?.emit("leave-room", JSONObject().apply {
            put("sessionId", sessionId)
            put("name", name)
        })
    }

    fun on(event: String, listener: Emitter.Listener) {
        socket?.on(event, listener)
    }

    fun off(event: String) {
        socket?.off(event)
    }
}
