package com.danielealbano.androidremotecontrolmcp.services.tunnel

import com.danielealbano.androidremotecontrolmcp.data.model.ServerConfig
import com.danielealbano.androidremotecontrolmcp.data.model.TunnelStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** ngrok is not part of this build, whose native library needs a Rust toolchain: starting it only reports that. */
class NgrokTunnelProvider
    @Inject
    constructor() : TunnelProvider {
        private val _status = MutableStateFlow<TunnelStatus>(TunnelStatus.Disconnected)
        override val status: StateFlow<TunnelStatus> = _status.asStateFlow()

        override suspend fun start(
            localPort: Int,
            config: ServerConfig,
        ) {
            _status.value = TunnelStatus.Error("ngrok is not included in this app. Use Cloudflare instead.")
        }

        override suspend fun stop() {
            _status.value = TunnelStatus.Disconnected
        }
    }
