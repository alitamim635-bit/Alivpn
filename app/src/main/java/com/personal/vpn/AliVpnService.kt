package com.personal.vpn

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel

class AliVpnService : VpnService() {

    companion object {
        const val ACTION_CONNECT = "com.personal.vpn.action.CONNECT"
        const val ACTION_DISCONNECT = "com.personal.vpn.action.DISCONNECT"
    }

    private var vpnInterface: ParcelFileDescriptor? = null
    private var relayJob: Job? = null
    private val serviceScope = CoroutineScope(Dispatchers.IO)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                stopVpnTunnel()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CONNECT, null -> {
                startVpnTunnel()
                return START_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun startVpnTunnel() {
        if (vpnInterface != null) return

        val builder = Builder()
            .setSession("Alivpn")
            .addAddress("10.66.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("1.1.1.1")
            .setMtu(1400)

        vpnInterface = builder.establish() ?: return

        val pfd = vpnInterface ?: return
        relayJob = serviceScope.launch {
            runRelayLoop(pfd)
        }
    }

    private fun runRelayLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val packet = ByteArray(32767)

        DatagramChannel.open().use { channel ->
            protect(channel.socket())
            channel.configureBlocking(false)

            while (vpnInterface != null) {
                val length = try {
                    input.read(packet)
                } catch (_: Exception) {
                    break
                }
                if (length <= 0) continue

                // اینجا در نسخه‌های بعدی می‌توانید بسته‌ها را به هسته/پروکسی مقصد (مثل Xray/WireGuard/SOCKS) هدایت کنید.
                val buffer = ByteBuffer.wrap(packet, 0, length)
                try {
                    val dest = InetSocketAddress("1.1.1.1", 53)
                    channel.send(buffer, dest)
                } catch (_: Exception) {
                    // نادیده گرفتن خطاهای موقت شبکه در حلقه آزمایشی
                }
                try {
                    output.write(packet, 0, 0)
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    private fun stopVpnTunnel() {
        relayJob?.cancel()
        relayJob = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
    }

    override fun onDestroy() {
        stopVpnTunnel()
        super.onDestroy()
    }
}
