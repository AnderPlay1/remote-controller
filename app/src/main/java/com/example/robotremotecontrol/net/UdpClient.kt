package com.example.robotremotecontrol.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class UdpClient(
    private val host: String,
    private val port: Int
) {
    private val addr: InetAddress = InetAddress.getByName(host)

    fun sendUtf8(json: String) {
        val data = json.toByteArray(Charsets.UTF_8)
        DatagramSocket().use { sock ->
            val pkt = DatagramPacket(data, data.size, addr, port)
            sock.send(pkt)
        }
    }
}
