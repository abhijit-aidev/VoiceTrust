package com.voicetrust.ai.data.local

import com.voicetrust.ai.domain.model.SafetyTip

/**
 * Curated anti-scam tips surfaced on Home and Safety screens.
 */
object SafetyTipsCatalog {
    val tips: List<SafetyTip> = listOf(
        SafetyTip(
            id = "callback",
            title = "Hang Up and Call Back",
            body = "If someone claiming to be a relative or bank demands urgent money, hang up and dial their saved number directly."
        ),
        SafetyTip(
            id = "safeword",
            title = "Use a Family Safe Word",
            body = "Agree on a private question or phrase with loved ones that an AI voice clone trained on public audio cannot guess."
        ),
        SafetyTip(
            id = "otp",
            title = "Never Share One-Time Codes",
            body = "Real banks and support teams never ask you to read back an SMS verification code or approve an unexpected transfer."
        ),
        SafetyTip(
            id = "pause",
            title = "Slow Down Urgent Requests",
            body = "Voice-cloning scams rely on panic. Taking 30 seconds to verify via a second channel breaks almost every scam script."
        )
    )
}
