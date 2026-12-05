package com.voicetrust.ai.data.local

/**
 * Practical scam awareness scenario tailored for everyday and elderly users.
 */
data class ScamAwarenessScenario(
    val id: String,
    val title: String,
    val shortExplanation: String,
    val warningSigns: List<String>,
    val whatToDo: List<String>,
    val whatNeverToDo: List<String>
)

/**
 * Interactive 5-step emergency action checklist when a call or voice message feels suspicious.
 */
data class EmergencyChecklistStep(
    val stepNumber: Int,
    val id: String,
    val title: String,
    val guidance: String
)

object SafetyGuidanceCatalog {

    const val CORE_SAFETY_DISCLAIMER =
        "VoiceTrust AI cannot prevent every scam. AI voice detection is only one signal, results can be wrong, and human verification remains essential. Never make money, banking, or password decisions based solely on an AI score."

    const val SAFE_WORD_SECURITY_CLARIFICATION =
        "A Family Safe Word is an extra human verification check, not cryptographic proof of identity. It does not guarantee a caller is genuine if the phrase was guessed, overheard, or leaked."

    const val SAFE_WORD_SETUP_INSTRUCTIONS =
        "Agree on a short, memorable phrase in person or through a trusted channel—never during a suspicious call. If you suspect anyone outside your family heard the phrase, change it right away in person or via a verified callback."

    val emergencyChecklist: List<EmergencyChecklistStep> = listOf(
        EmergencyChecklistStep(
            stepNumber = 1,
            id = "pause_before_responding",
            title = "Pause before responding",
            guidance = "Take a slow breath. Do not panic or make decisions under pressure, even if the voice sounds urgent or upset."
        ),
        EmergencyChecklistStep(
            stepNumber = 2,
            id = "do_not_transfer_money",
            title = "Do not transfer money immediately",
            guidance = "Never send money, gift cards, or crypto simply because a caller sounds familiar or claims there is no time."
        ),
        EmergencyChecklistStep(
            stepNumber = 3,
            id = "contact_person_independently",
            title = "Contact the person independently",
            guidance = "Hang up and call them back using a saved phone number you already trust, or reach them through another trusted channel."
        ),
        EmergencyChecklistStep(
            stepNumber = 4,
            id = "ask_verification_question",
            title = "Ask a verification question",
            guidance = "Ask a personal question only the real person can answer, or use your agreed Family Safe Word."
        ),
        EmergencyChecklistStep(
            stepNumber = 5,
            id = "contact_bank_or_authority",
            title = "Contact your bank or relevant authority",
            guidance = "If money, OTP codes, passwords, or banking details may be compromised, contact your bank immediately using the number on your card and report the incident to local authorities."
        )
    )

    val scamScenarios: List<ScamAwarenessScenario> = listOf(
        ScamAwarenessScenario(
            id = "urgent_money_requests",
            title = "Urgent Money Requests",
            shortExplanation = "A caller using a familiar-sounding voice asks you to transfer money immediately for a sudden bill, travel problem, or payment deadline.",
            warningSigns = listOf(
                "Pressure to pay right now without time to check.",
                "Requests for instant bank transfer, wire, gift cards, or cryptocurrency.",
                "Calling from an unfamiliar number and blaming a lost or broken phone."
            ),
            whatToDo = listOf(
                "Hang up calmly and call the person back on the number you already have saved.",
                "Confirm the request with a second family member if you are unsure.",
                "Save any suspicious voice message to check later in Voice Lab as an extra signal."
            ),
            whatNeverToDo = listOf(
                "Never send money while still on the phone with an unexpected caller.",
                "Never buy gift cards or move funds to a \"safe account\" on someone else's instructions."
            )
        ),
        ScamAwarenessScenario(
            id = "family_emergency_scams",
            title = "Family Emergency Scams",
            shortExplanation = "Someone imitates a child, grandchild, or relative claiming they were in an accident, arrested, or stranded and need immediate cash or bail.",
            warningSigns = listOf(
                "Crying, shouting, or noisy background audio that makes the voice hard to hear clearly.",
                "A second person taking over the phone claiming to be a police officer, lawyer, or doctor.",
                "Emotional pressure saying \"please don't tell Mom or Dad\"."
            ),
            whatToDo = listOf(
                "Pause and hang up so you can think clearly.",
                "Call the family member directly on their real phone number or contact someone who is with them.",
                "Ask a personal verification question or your Family Safe Word."
            ),
            whatNeverToDo = listOf(
                "Never hand cash to a courier or send bail money without confirming the emergency directly.",
                "Never let fear or urgency stop you from calling another relative first."
            )
        ),
        ScamAwarenessScenario(
            id = "otp_banking_requests",
            title = "OTP and Banking Requests",
            shortExplanation = "A caller pretending to be your bank, mobile carrier, or support team asks you to read out a one-time passcode (OTP), PIN, or password to \"stop fraud\".",
            warningSigns = listOf(
                "Asking for an SMS verification code, banking PIN, or card CVV over the phone.",
                "Warning that your bank account will be locked in minutes unless you verify right now.",
                "Caller ID showing a number that looks like your bank (numbers can be spoofed)."
            ),
            whatToDo = listOf(
                "End the call immediately.",
                "Call your bank using the official phone number printed on the back of your bank card.",
                "Check your banking app directly if you think a suspicious login happened."
            ),
            whatNeverToDo = listOf(
                "Never share OTP codes, PINs, or full passwords with anyone—real banks never ask for them.",
                "Never approve a banking prompt on your phone because a caller told you to."
            )
        ),
        ScamAwarenessScenario(
            id = "secret_transactions",
            title = "Secret Transactions",
            shortExplanation = "A caller instructs you to keep a transfer, withdrawal, or investigation completely secret from family members or bank tellers.",
            warningSigns = listOf(
                "Telling you not to tell your spouse, children, or bank staff why you are moving money.",
                "Coaching you on what to say if the bank asks questions about a withdrawal.",
                "Claiming a government or police investigation requires secrecy."
            ),
            whatToDo = listOf(
                "Stop immediately—secrecy is one of the strongest signs of a scam.",
                "Talk openly with a trusted family member or your bank's fraud desk before moving any money."
            ),
            whatNeverToDo = listOf(
                "Never lie to bank staff or hide a financial request because a caller asked you to.",
                "Never stay on the line while visiting a bank branch or ATM."
            )
        ),
        ScamAwarenessScenario(
            id = "suspicious_voice_notes",
            title = "Suspicious Voice Notes",
            shortExplanation = "You receive a short voice note on WhatsApp, SMS, or another messaging app asking for money, codes, or favors from a friend or relative's account.",
            warningSigns = listOf(
                "Unusually brief or robotic phrasing that avoids answering specific questions.",
                "A familiar contact suddenly messaging from a new account or asking for an urgent transfer.",
                "Refusal to jump on a normal voice or video call to confirm."
            ),
            whatToDo = listOf(
                "Call the person directly using your saved contact number to confirm their account was not hijacked.",
                "You can export the voice note and run it in Voice Lab as one supporting signal—not final proof."
            ),
            whatNeverToDo = listOf(
                "Never trust a voice note alone to authorize a money transfer or share login codes.",
                "Never assume a Low Risk score in VoiceTrust AI proves a message is genuine."
            )
        ),
        ScamAwarenessScenario(
            id = "unknown_apps_and_links",
            title = "Unknown Applications and Links",
            shortExplanation = "A caller asks you to tap a link or install a remote-support or \"security\" app so they can \"protect your phone\" or \"process a refund\".",
            warningSigns = listOf(
                "Instructions to install screen-sharing or remote-control apps (e.g., AnyDesk, TeamViewer, QuickSupport).",
                "Links sent via SMS or messaging apps asking you to log into your bank or download an APK file.",
                "Claims that your device is hacked and only the caller can fix it."
            ),
            whatToDo = listOf(
                "Hang up and delete suspicious links without tapping them.",
                "Only install apps you intentionally choose from Google Play.",
                "If you already installed an unknown app, disconnect from the internet, uninstall it, and call your bank."
            ),
            whatNeverToDo = listOf(
                "Never install remote-access software or APK files on a stranger's or unexpected caller's instructions.",
                "Never enter bank passwords on a webpage opened from an unexpected SMS link."
            )
        )
    )
}
