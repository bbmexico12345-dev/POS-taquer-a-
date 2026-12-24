package com.taqueria.pos

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.OutputStream
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestBluetoothPermissions()

        webView = WebView(this)
        setContentView(webView)

        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true

        webView.webViewClient = WebViewClient()
        webView.addJavascriptInterface(PrinterBridge(), "AndroidPrinter")
        webView.loadUrl("file:///android_asset/POS_Taqueria_El_Muneco.html")
    }

    private fun requestBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needed = mutableListOf<String>()
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (needed.isNotEmpty()) {
                ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1001)
            }
        }
    }

    inner class PrinterBridge {
        @JavascriptInterface
        fun printBase64(base64Payload: String, preferredName: String = "MobilePrinter") {
            Thread {
                var socket: BluetoothSocket? = null
                try {
                    val manager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
                    val adapter: BluetoothAdapter? = manager.adapter
                    if (adapter == null || !adapter.isEnabled) {
                        showToast("Activa el Bluetooth en el teléfono")
                        return@Thread
                    }

                    val bonded: Set<BluetoothDevice> = adapter.bondedDevices ?: emptySet()
                    val device = bonded.firstOrNull {
                        it.name?.contains(preferredName, ignoreCase = true) == true
                    } ?: bonded.firstOrNull()

                    if (device == null) {
                        showToast("Vincula la impresora en Ajustes > Bluetooth")
                        return@Thread
                    }

                    socket = device.createRfcommSocketToServiceRecord(sppUuid)
                    adapter.cancelDiscovery()
                    socket.connect()

                    val bytes = Base64.decode(base64Payload, Base64.DEFAULT)
                    val out: OutputStream = socket.outputStream
                    out.write(bytes)
                    out.flush()
                    Thread.sleep(400)
                    showToast("Ticket enviado a ${device.name ?: "impresora"}")
                } catch (e: Exception) {
                    showToast("Error BT: ${e.message ?: "no se pudo imprimir"}")
                } finally {
                    try { socket?.close() } catch (_: Exception) {}
                }
            }.start()
        }
    }

    private fun showToast(msg: String) {
        runOnUiThread {
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        }
    }
}
