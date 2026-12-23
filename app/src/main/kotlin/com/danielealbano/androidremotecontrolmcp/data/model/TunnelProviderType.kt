package com.danielealbano.androidremotecontrolmcp.data.model

/**
 * Available tunnel provider types for remote access.
 *
 * @property adbValue The value accepted by the `tunnel_provider` ADB / E2E extra.
 */
enum class TunnelProviderType(
    val adbValue: String,
) {
    /** Free end-to-end encrypted tunnel — no account, hardware-attested enrollment, device-held certificate. */
    ARC_TUNNEL("android-remote-control-mcp-tunneld"),

    /** Cloudflare Quick Tunnel — no account needed, random URL per session. */
    CLOUDFLARE("CLOUDFLARE"),

    /** ngrok tunnel — requires authtoken, supports stable domains. */
    NGROK("NGROK"),
    ;

    companion object {
        /** The providers this build can use: ARC_TUNNEL refuses builds other than its own, and ngrok is left out. */
        val AVAILABLE: List<TunnelProviderType> = listOf(CLOUDFLARE)

        /** Resolves an ADB value; null when unknown. */
        fun fromAdbValue(value: String): TunnelProviderType? = entries.firstOrNull { it.adbValue == value }
    }
}
