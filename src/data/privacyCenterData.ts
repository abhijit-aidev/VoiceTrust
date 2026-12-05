export interface PrivacyAuditItem {
  label: string;
  value: string;
}

export interface PrivacyDisclosureBullet {
  id: string;
  text: string;
}

export const PRIVACY_DISCLOSURE_BULLETS: PrivacyDisclosureBullet[] = [
  {
    id: 'no_trackers',
    text: 'VoiceTrust AI does not include analytics SDKs, ad trackers, user accounts, or remote audio upload servers in this build.',
  },
  {
    id: 'fonts_provider',
    text: 'On Android, typography uses Google Play Services Downloadable Fonts (com.google.android.gms.fonts), which may fetch cached font files through Play Services even though VoiceTrust AI declares no INTERNET permission.',
  },
  {
    id: 'model_asset',
    text: 'On-device voice-clone scoring uses the bundled AASIST ONNX model (assets/models/aasist.onnx, MIT License) trained on ASVspoof 2019 LA; raw scores are uncalibrated and can be wrong.',
  },
  {
    id: 'honest_limits',
    text: 'No mobile app can guarantee complete protection against scams or compromised devices. Always verify urgent financial requests independently.',
  },
];

export interface LocalDataDeletionTarget {
  clearHistory: () => void;
  eraseSafeWord: () => { ok: boolean; error?: string };
  resetOptionalPreferences: () => void;
}

export interface LocalDataDeletionOutcome {
  ok: boolean;
  message: string;
  failedSteps: string[];
}

/**
 * Coordinates safe local data deletion with resilient per-step error handling
 * so partial storage failures are reported clearly to the user instead of crashing.
 */
export function executeDeleteAllLocalData(
  target: LocalDataDeletionTarget,
): LocalDataDeletionOutcome {
  const failedSteps: string[] = [];

  try {
    target.clearHistory();
  } catch {
    failedSteps.push('analysis history');
  }

  try {
    const safeWordOutcome = target.eraseSafeWord();
    if (!safeWordOutcome.ok) {
      failedSteps.push('Family Safe Word');
    }
  } catch {
    failedSteps.push('Family Safe Word');
  }

  try {
    target.resetOptionalPreferences();
  } catch {
    failedSteps.push('optional preferences');
  }

  if (failedSteps.length === 0) {
    return {
      ok: true,
      message:
        'All local analysis history, encrypted Family Safe Word, and optional monitoring preferences were erased.',
      failedSteps: [],
    };
  }

  return {
    ok: false,
    message: `Could not erase: ${failedSteps.join(', ')}. Please retry.`,
    failedSteps,
  };
}
