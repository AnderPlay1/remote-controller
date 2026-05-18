package com.example.robotremotecontrol.network

import android.util.Log
import okhttp3.*
import okio.ByteString

class WebSocketClient {

    private val client = OkHttpClient()
    private var webSocket: WebSocket? = null

    // Подключение к WebSocket серверу
    fun connect(ip: String, port: Int = 8765) {
        val request = Request.Builder()
            .url("ws://$ip:$port")
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {

            override fun onOpen(ws: WebSocket, response: Response) {
                Log.d("WS", "Connected")
            }

            override fun onMessage(ws: WebSocket, text: String) {
                Log.d("WS", "Received: $text")
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                Log.d("WS", "Received bytes")
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                ws.close(1000, null)
                Log.d("WS", "Closing: $reason")
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                Log.e("WS", "Error: ${t.message}")
            }
        })
    }

    // Отправка сообщения
    fun send(message: String) {
        webSocket?.send(message)
    }

    // Закрытие WebSocket
    fun close() {
        webSocket?.close(1000, "Closed by client")
    }
}
