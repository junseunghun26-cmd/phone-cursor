package com.danielealbano.androidremotecontrolmcp.services.accessibility

/**
 * Apps an MCP client may neither see nor touch: banks, payment, investing and password managers. A list of names can
 * never be complete, so package names are also matched by the words such apps use.
 */
object SensitiveApps {
    private val PACKAGES =
        setOf(
            "viva.republica.toss",
            "com.kakaopay.app",
            "com.nhnent.payapp",
            "com.samsung.android.spay",
            "com.samsung.android.spaylite",
            "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.nbu.paisa.user",
            "com.dunamu.exchange",
            "com.btckorea.bithumb",
            "com.x8bit.bitwarden",
            "com.agilebits.onepassword",
            "com.onepassword.android",
            "com.lastpass.lpandroid",
            "com.azure.authenticator",
            "com.google.android.apps.authenticator2",
            "com.samsung.android.samsungpass",
            "com.shcard.smartpay",
            "com.kbcard.cxh.appcard",
            "com.hyundaicard.appcard",
            "com.lcacapp",
            "kr.co.samsungcard.mpocket",
        )

    private val WORDS =
        listOf(
            "bank",
            "wallet",
            "securities",
            "appcard",
            "creditcard",
            "smartpay",
            "paypal",
            "venmo",
            "crypto",
            "bitcoin",
            "coinbase",
            "binance",
            "authenticator",
            "keepass",
            "stockplus",
        )

    fun isSensitive(packageName: String): Boolean {
        val name = packageName.lowercase()
        return name in PACKAGES || WORDS.any { it in name }
    }
}

/** Decides, before a tool runs, whether it may. */
object PhoneGuard {
    /** What still works in front of a sensitive app: leaving it. */
    private val WAYS_OUT = setOf("press_home", "lock_screen")
    private const val OPEN_APP = "open_app"

    /** Why [toolName] may not run now, or null when it may. [openedPackage] is the app an `open_app` call opens. */
    fun refusal(
        toolName: String,
        openedPackage: String?,
        halted: Boolean,
        visiblePackages: () -> Collection<String>,
    ): String? =
        when {
            halted -> {
                PhoneControl.HALTED_MESSAGE
            }

            toolName == OPEN_APP -> {
                BLOCKED_OPEN.takeIf { openedPackage != null && SensitiveApps.isSensitive(openedPackage) }
            }

            toolName in WAYS_OUT -> {
                null
            }

            else -> {
                BLOCKED_SCREEN.takeIf { visiblePackages().any(SensitiveApps::isSensitive) }
            }
        }

    private const val BLOCKED_OPEN =
        "Blocked for safety: banking, payment, investing and password apps are off limits. Ask the user to do it."
    private const val BLOCKED_SCREEN =
        "Blocked for safety: a banking, payment, investing or password app is on the screen. " +
            "Only press_home, lock_screen and open_app work now. Ask the user to continue there."
}
