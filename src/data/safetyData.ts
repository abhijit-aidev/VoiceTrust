export interface ScamAwarenessScenario {
  id:
    | 'urgent_money_requests'
    | 'family_emergency_scams'
    | 'otp_banking_requests'
    | 'secret_transactions'
    | 'suspicious_voice_notes'
    | 'unknown_apps_and_links';
  title: string;
  shortExplanation: string;
  warningSigns: string[];
  whatToDo: string[];
  whatNeverToDo: string[];
}

export interface EmergencyChecklistStep {
  stepNumber: number;
  id: string;
  title: string;
  guidance: string;
}

export interface FamilySafeWordMetadata {
  isEnabled: boolean;
  characterLength: number;
  updatedAtEpochMs: number | null;
  maskedPreview: string;
  protectionSummary: string;
}

export type SafeWordActionResult<T> =
  | { ok: true; data: T }
  | { ok: false; error: string };

export const CORE_SAFETY_DISCLAIMER =
  'VoiceTrust AI cannot prevent every scam. AI voice detection is only one signal, results can be wrong, and human verification remains essential. Never make money, banking, or password decisions based solely on an AI score.';

export const SAFE_WORD_SECURITY_CLARIFICATION =
  'A Family Safe Word is an extra human verification check, not cryptographic proof of identity. It does not guarantee a caller is genuine if the phrase was guessed, overheard, or leaked.';

export const SAFE_WORD_SETUP_INSTRUCTIONS =
  'Agree on a short, memorable phrase in person or through a trusted channel—never during a suspicious call. If you suspect anyone outside your family heard the phrase, change it right away in person or via a verified callback.';

export const EMERGENCY_ACTION_CHECKLIST: EmergencyChecklistStep[] = [
  {
    stepNumber: 1,
    id: 'pause_before_responding',
    title: 'Pause before responding',
    guidance:
      'Take a slow breath. Do not panic or make decisions under pressure, even if the voice sounds urgent or upset.',
  },
  {
    stepNumber: 2,
    id: 'do_not_transfer_money',
    title: 'Do not transfer money immediately',
    guidance:
      'Never send money, gift cards, or crypto simply because a caller sounds familiar or claims there is no time.',
  },
  {
    stepNumber: 3,
    id: 'contact_person_independently',
    title: 'Contact the person independently',
    guidance:
      'Hang up and call them back using a saved phone number you already trust, or reach them through another trusted channel.',
  },
  {
    stepNumber: 4,
    id: 'ask_verification_question',
    title: 'Ask a verification question',
    guidance:
      'Ask a personal question only the real person can answer, or use your agreed Family Safe Word.',
  },
  {
    stepNumber: 5,
    id: 'contact_bank_or_authority',
    title: 'Contact your bank or relevant authority',
    guidance:
      'If money, OTP codes, passwords, or banking details may be compromised, contact your bank immediately using the number on your card and report the incident to local authorities.',
  },
];

export const SCAM_AWARENESS_SCENARIOS: ScamAwarenessScenario[] = [
  {
    id: 'urgent_money_requests',
    title: 'Urgent Money Requests',
    shortExplanation:
      'A caller using a familiar-sounding voice asks you to transfer money immediately for a sudden bill, travel problem, or payment deadline.',
    warningSigns: [
      'Pressure to pay right now without time to check.',
      'Requests for instant bank transfer, wire, gift cards, or cryptocurrency.',
      'Calling from an unfamiliar number and blaming a lost or broken phone.',
    ],
    whatToDo: [
      'Hang up calmly and call the person back on the number you already have saved.',
      'Confirm the request with a second family member if you are unsure.',
      'Save any suspicious voice message to check later in Voice Lab as an extra signal.',
    ],
    whatNeverToDo: [
      'Never send money while still on the phone with an unexpected caller.',
      'Never buy gift cards or move funds to a "safe account" on someone else\'s instructions.',
    ],
  },
  {
    id: 'family_emergency_scams',
    title: 'Family Emergency Scams',
    shortExplanation:
      'Someone imitates a child, grandchild, or relative claiming they were in an accident, arrested, or stranded and need immediate cash or bail.',
    warningSigns: [
      'Crying, shouting, or noisy background audio that makes the voice hard to hear clearly.',
      'A second person taking over the phone claiming to be a police officer, lawyer, or doctor.',
      'Emotional pressure saying "please don\'t tell Mom or Dad".',
    ],
    whatToDo: [
      'Pause and hang up so you can think clearly.',
      'Call the family member directly on their real phone number or contact someone who is with them.',
      'Ask a personal verification question or your Family Safe Word.',
    ],
    whatNeverToDo: [
      'Never hand cash to a courier or send bail money without confirming the emergency directly.',
      'Never let fear or urgency stop you from calling another relative first.',
    ],
  },
  {
    id: 'otp_banking_requests',
    title: 'OTP and Banking Requests',
    shortExplanation:
      'A caller pretending to be your bank, mobile carrier, or support team asks you to read out a one-time passcode (OTP), PIN, or password to "stop fraud".',
    warningSigns: [
      'Asking for an SMS verification code, banking PIN, or card CVV over the phone.',
      'Warning that your bank account will be locked in minutes unless you verify right now.',
      'Caller ID showing a number that looks like your bank (numbers can be spoofed).',
    ],
    whatToDo: [
      'End the call immediately.',
      'Call your bank using the official phone number printed on the back of your bank card.',
      'Check your banking app directly if you think a suspicious login happened.',
    ],
    whatNeverToDo: [
      'Never share OTP codes, PINs, or full passwords with anyone—real banks never ask for them.',
      'Never approve a banking prompt on your phone because a caller told you to.',
    ],
  },
  {
    id: 'secret_transactions',
    title: 'Secret Transactions',
    shortExplanation:
      'A caller instructs you to keep a transfer, withdrawal, or investigation completely secret from family members or bank tellers.',
    warningSigns: [
      'Telling you not to tell your spouse, children, or bank staff why you are moving money.',
      'Coaching you on what to say if the bank asks questions about a withdrawal.',
      'Claiming a government or police investigation requires secrecy.',
    ],
    whatToDo: [
      'Stop immediately—secrecy is one of the strongest signs of a scam.',
      'Talk openly with a trusted family member or your bank\'s fraud desk before moving any money.',
    ],
    whatNeverToDo: [
      'Never lie to bank staff or hide a financial request because a caller asked you to.',
      'Never stay on the line while visiting a bank branch or ATM.',
    ],
  },
  {
    id: 'suspicious_voice_notes',
    title: 'Suspicious Voice Notes',
    shortExplanation:
      'You receive a short voice note on WhatsApp, SMS, or another messaging app asking for money, codes, or favors from a friend or relative\'s account.',
    warningSigns: [
      'Unusually brief or robotic phrasing that avoids answering specific questions.',
      'A familiar contact suddenly messaging from a new account or asking for an urgent transfer.',
      'Refusal to jump on a normal voice or video call to confirm.',
    ],
    whatToDo: [
      'Call the person directly using your saved contact number to confirm their account was not hijacked.',
      'Export the voice note and run it in Voice Lab as one supporting signal—not final proof.',
    ],
    whatNeverToDo: [
      'Never trust a voice note alone to authorize a money transfer or share login codes.',
      'Never assume a Low Risk score in VoiceTrust AI proves a message is genuine.',
    ],
  },
  {
    id: 'unknown_apps_and_links',
    title: 'Unknown Applications and Links',
    shortExplanation:
      'A caller asks you to tap a link or install a remote-support or "security" app so they can "protect your phone" or "process a refund".',
    warningSigns: [
      'Instructions to install screen-sharing or remote-control apps (AnyDesk, TeamViewer, QuickSupport).',
      'Links sent via SMS or messaging apps asking you to log into your bank or download an APK file.',
      'Claims that your device is hacked and only the caller can fix it.',
    ],
    whatToDo: [
      'Hang up and delete suspicious links without tapping them.',
      'Only install apps you intentionally choose from Google Play.',
      'If you already installed an unknown app, disconnect from the internet, uninstall it, and call your bank.',
    ],
    whatNeverToDo: [
      'Never install remote-access software or APK files on a stranger\'s or unexpected caller\'s instructions.',
      'Never enter bank passwords on a webpage opened from an unexpected SMS link.',
    ],
  },
];

export const SAFE_WORD_MIN_LENGTH = 3;
export const SAFE_WORD_MAX_LENGTH = 64;

export function validateSafeWordPhrase(rawInput: string): string | null {
  const trimmed = rawInput.trim();
  if (trimmed.length === 0) {
    return 'Enter a short word or phrase that your family agrees on in person or via a trusted chat.';
  }
  if (trimmed.length < SAFE_WORD_MIN_LENGTH) {
    return `Use at least ${SAFE_WORD_MIN_LENGTH} characters so the phrase is harder to guess.`;
  }
  if (trimmed.length > SAFE_WORD_MAX_LENGTH) {
    return `Keep your safe phrase under ${SAFE_WORD_MAX_LENGTH} characters so everyone can remember it easily.`;
  }
  // Reject ASCII control characters
  for (let i = 0; i < trimmed.length; i += 1) {
    const code = trimmed.charCodeAt(i);
    if (code < 32 || code === 127) {
      return 'Use standard letters, numbers, spaces, or punctuation without line breaks.';
    }
  }
  return null;
}

export function maskSafeWord(length: number): string {
  if (length <= 0) return 'Not set';
  const clamped = Math.max(6, Math.min(14, length));
  return '•'.repeat(clamped);
}

export interface KeyValueStorageAdapter {
  getItem(key: string): string | null;
  setItem(key: string, value: string): void;
  removeItem(key: string): void;
}

interface StoredSafeWordRecord {
  encoded: string;
  charLength: number;
  updatedAtEpochMs: number;
}

const SAFE_WORD_STORAGE_KEY = 'voicetrust_phase13_safe_word';

function createDefaultStorageAdapter(): KeyValueStorageAdapter {
  if (typeof window !== 'undefined' && window.localStorage) {
    return window.localStorage;
  }
  const memory = new Map<string, string>();
  return {
    getItem: (key) => memory.get(key) ?? null,
    setItem: (key, value) => {
      memory.set(key, value);
    },
    removeItem: (key) => {
      memory.delete(key);
    },
  };
}

/**
 * Companion preview controller mirroring DataStoreFamilySafeWordStore.
 * Explicitly discloses that native Android encrypts via Android Keystore (AES-256-GCM),
 * while this browser preview stores an encoded preview entry in localStorage.
 */
export class FamilySafeWordController {
  private readonly storage: KeyValueStorageAdapter;
  private readonly protectionSummary: string;

  constructor(
    storage: KeyValueStorageAdapter = createDefaultStorageAdapter(),
    protectionSummary = 'Android uses Keystore AES-256-GCM (browser preview uses local storage)',
  ) {
    this.storage = storage;
    this.protectionSummary = protectionSummary;
  }

  getMetadata(): FamilySafeWordMetadata {
    try {
      const raw = this.storage.getItem(SAFE_WORD_STORAGE_KEY);
      if (!raw) {
        return {
          isEnabled: false,
          characterLength: 0,
          updatedAtEpochMs: null,
          maskedPreview: 'Not set',
          protectionSummary: 'Not configured',
        };
      }
      const parsed = JSON.parse(raw) as Partial<StoredSafeWordRecord>;
      if (typeof parsed.encoded !== 'string' || parsed.encoded.length === 0) {
        return {
          isEnabled: false,
          characterLength: 0,
          updatedAtEpochMs: null,
          maskedPreview: 'Not set',
          protectionSummary: 'Not configured',
        };
      }
      const charLength = typeof parsed.charLength === 'number' ? parsed.charLength : 8;
      return {
        isEnabled: true,
        characterLength: charLength,
        updatedAtEpochMs:
          typeof parsed.updatedAtEpochMs === 'number' ? parsed.updatedAtEpochMs : null,
        maskedPreview: maskSafeWord(charLength),
        protectionSummary: this.protectionSummary,
      };
    } catch {
      return {
        isEnabled: false,
        characterLength: 0,
        updatedAtEpochMs: null,
        maskedPreview: 'Not set',
        protectionSummary: 'Not configured',
      };
    }
  }

  savePhrase(rawPhrase: string, nowEpochMs = Date.now()): SafeWordActionResult<FamilySafeWordMetadata> {
    const validationError = validateSafeWordPhrase(rawPhrase);
    if (validationError) {
      return { ok: false, error: validationError };
    }
    const normalized = rawPhrase.trim();
    try {
      // UTF-8 safe base64 encoding for browser preview storage (Android uses real Android Keystore AES-256-GCM)
      const bytes = new TextEncoder().encode(normalized);
      let binary = '';
      for (let i = 0; i < bytes.length; i += 1) {
        binary += String.fromCharCode(bytes[i]);
      }
      const encoded =
        typeof btoa === 'function'
          ? btoa(binary)
          : Buffer.from(normalized, 'utf8').toString('base64');

      const record: StoredSafeWordRecord = {
        encoded,
        charLength: normalized.length,
        updatedAtEpochMs: nowEpochMs,
      };
      this.storage.setItem(SAFE_WORD_STORAGE_KEY, JSON.stringify(record));
      return { ok: true, data: this.getMetadata() };
    } catch {
      return {
        ok: false,
        error: 'Could not save the Family Safe Word in local storage. Please retry.',
      };
    }
  }

  revealPhrase(): SafeWordActionResult<string> {
    try {
      const raw = this.storage.getItem(SAFE_WORD_STORAGE_KEY);
      if (!raw) {
        return { ok: false, error: 'No Family Safe Word is currently enabled.' };
      }
      const parsed = JSON.parse(raw) as Partial<StoredSafeWordRecord>;
      if (typeof parsed.encoded !== 'string' || parsed.encoded.length === 0) {
        return { ok: false, error: 'Stored Family Safe Word record is incomplete.' };
      }
      const decoded =
        typeof atob === 'function'
          ? new TextDecoder().decode(
              Uint8Array.from(atob(parsed.encoded), (c) => c.charCodeAt(0)),
            )
          : Buffer.from(parsed.encoded, 'base64').toString('utf8');
      return { ok: true, data: decoded };
    } catch {
      return {
        ok: false,
        error: 'Unable to read the saved Family Safe Word. You can disable and set a new phrase.',
      };
    }
  }

  disableAndErase(): SafeWordActionResult<FamilySafeWordMetadata> {
    try {
      this.storage.removeItem(SAFE_WORD_STORAGE_KEY);
      return { ok: true, data: this.getMetadata() };
    } catch {
      return {
        ok: false,
        error: 'Could not erase the saved Family Safe Word cleanly. Please retry.',
      };
    }
  }
}
