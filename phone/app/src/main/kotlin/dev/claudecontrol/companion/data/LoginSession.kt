package dev.claudecontrol.companion.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException

/**
 * Inicio de sesión OAuth con PKCE:
 * 1. Reserva un puerto local en 127.0.0.1 y construye la URL de autorización.
 * 2. El navegador (Custom Tabs) redirige al callback local con el código.
 * 3. Canjea el código por tokens mediante [ClaudeApi].
 */
class LoginSession private constructor(
    private val socket: ServerSocket,
    private val api: ClaudeApi,
    val authorizeUrl: Uri,
    private val redirectUri: String,
    private val codeVerifier: String,
    private val state: String,
) {
    @Volatile
    private var cancelled = false

    fun cancel() {
        cancelled = true
        runCatching { socket.close() }
    }

    suspend fun awaitSession(): AuthSession = withContext(Dispatchers.IO) {
        try {
            socket.soTimeout = CALLBACK_TIMEOUT_MS
            val code = waitForCallback()
            api.exchangeAuthorizationCode(code, redirectUri, codeVerifier, state)
        } catch (e: ClaudeException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw ClaudeException("timeout", "La autorización tardó demasiado. Inténtalo de nuevo.")
        } catch (e: SocketException) {
            throw ClaudeException("cancelled", "Inicio de sesión cancelado.")
        } catch (e: Exception) {
            if (cancelled) throw ClaudeException("cancelled", "Inicio de sesión cancelado.")
            throw ClaudeException("login_failed", "No se pudo completar el inicio de sesión.")
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun waitForCallback(): String {
        while (true) {
            val client: Socket = socket.accept()
            client.use { connection ->
                connection.soTimeout = READ_TIMEOUT_MS
                val reader = connection.getInputStream().bufferedReader(Charsets.UTF_8)
                val requestLine = reader.readLine() ?: return@use
                while (true) {
                    val line = reader.readLine()
                    if (line.isNullOrEmpty()) break
                }
                val target = requestLine.split(" ").getOrNull(1) ?: "/"
                val uri = Uri.parse("http://localhost$target")
                if (uri.path != CALLBACK_PATH) {
                    writeResponse(
                        connection.getOutputStream(),
                        404,
                        "text/plain; charset=utf-8",
                        "Nada que ver aquí.",
                    )
                    return@use
                }

                val code = uri.getQueryParameter("code")
                val returnedState = uri.getQueryParameter("state")
                val error = uri.getQueryParameter("error")
                val errorDescription = uri.getQueryParameter("error_description")
                val accepted = error == null && !code.isNullOrEmpty() && returnedState == state
                writeResponse(
                    connection.getOutputStream(),
                    200,
                    "text/html; charset=utf-8",
                    callbackHtml(accepted),
                )
                if (!accepted) {
                    val message = when {
                        !errorDescription.isNullOrEmpty() -> errorDescription
                        !error.isNullOrEmpty() -> "Acceso denegado ($error)."
                        else -> "La respuesta de Claude no coincidió con la solicitud."
                    }
                    throw ClaudeException("denied", message)
                }
                return code!!
            }
        }
    }

    private fun writeResponse(output: OutputStream, status: Int, contentType: String, html: String) {
        val body = html.toByteArray(Charsets.UTF_8)
        val reason = if (status == 200) "OK" else "Not Found"
        val headers = "HTTP/1.1 $status $reason\r\n" +
            "Content-Type: $contentType\r\n" +
            "Cache-Control: no-store\r\n" +
            "Content-Length: ${body.size}\r\n" +
            "Connection: close\r\n\r\n"
        output.write(headers.toByteArray(Charsets.US_ASCII))
        output.write(body)
        output.flush()
    }

    private fun callbackHtml(ok: Boolean): String {
        val accent = if (ok) "#D97757" else "#E7A14A"
        val title = if (ok) "Sesión iniciada" else "No se pudo iniciar sesión"
        val body = if (ok) {
            "Vuelve a la app Uso Claude en tu teléfono. Ya puedes cerrar esta pestaña."
        } else {
            "Vuelve a la app Uso Claude e inténtalo de nuevo."
        }
        val mark = if (ok) "✓" else "!"
        return """<!doctype html>
<html lang="es"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Uso Claude</title></head>
<body style="margin:0;background:#050505;color:#F4EFE6;font-family:Roboto,sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;text-align:center">
<div style="padding:24px;max-width:300px">
<div style="width:64px;height:64px;border-radius:50%;border:7px solid $accent;margin:0 auto 18px;display:flex;align-items:center;justify-content:center;font-size:28px;color:$accent">$mark</div>
<h1 style="font-size:25px;margin:0 0 10px;font-family:Georgia,serif;font-weight:500">$title</h1>
<p style="font-size:15px;line-height:1.45;color:#A49C90;margin:0">$body</p>
</div></body></html>"""
    }

    companion object {
        private const val CALLBACK_PATH = "/callback"
        private const val CALLBACK_TIMEOUT_MS = 300_000
        private const val READ_TIMEOUT_MS = 5_000
        private val CANDIDATE_PORTS = listOf(54545, 54546, 54547, 0)

        suspend fun open(api: ClaudeApi): LoginSession = withContext(Dispatchers.IO) {
            val socket = bindLoopbackSocket()
            val redirectUri = "http://localhost:${socket.localPort}$CALLBACK_PATH"
            val verifier = ClaudeApi.randomToken(48)
            val state = ClaudeApi.randomToken(32)
            val authorizeUrl = api.authorizeUrl(
                redirectUri = redirectUri,
                codeChallenge = ClaudeApi.pkceChallenge(verifier),
                state = state,
            )
            LoginSession(socket, api, authorizeUrl, redirectUri, verifier, state)
        }

        private fun bindLoopbackSocket(): ServerSocket {
            val loopback = InetAddress.getByName("127.0.0.1")
            for (port in CANDIDATE_PORTS) {
                try {
                    return ServerSocket().apply {
                        reuseAddress = true
                        bind(InetSocketAddress(loopback, port))
                    }
                } catch (_: Exception) {
                    // Puerto ocupado: prueba el siguiente.
                }
            }
            error("No hay puerto local disponible para el callback")
        }
    }
}
