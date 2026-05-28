package com.example.robotremotecontrol.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class UdpClient(
    private val host: String,
    private val port: Int
) {
    private val addr: InetAddress = InetAddress.getByName(host)
    private val sock = DatagramSocket()

    @Synchronized
    fun sendUtf8(json: String) {
        val data = json.toByteArray(Charsets.UTF_8)
        val pkt = DatagramPacket(data, data.size, addr, port)
        sock.send(pkt)
    }

    fun close() {
        sock.close()
    }
}
