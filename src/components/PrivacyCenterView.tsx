import React, { useState } from 'react';
import {
  Bell,
  BellOff,
  CheckCircle2,
  KeyRound,
  RotateCcw,
  Settings,
  Trash2,
} from 'lucide-react';
import { CallMonitoringStatusKey, PhoneStatePermissionState } from '../data/homeData';
import { PRIVACY_DISCLOSURE_BULLETS } from '../data/privacyCenterData';
import { FamilySafeWordMetadata } from '../data/safetyData';
import { NotificationPermissionState } from '../navigation/destinations';
import {
  SignalAlertDialog,
  SignalButton,
  SignalCard,
  SignalInAppAlertBanner,
  SignalKeyValueRow,
  SignalSectionHeader,
} from './SignalPrimitives';

interface PrivacyCenterViewProps {
  notificationPermission: NotificationPermissionState;
  phoneStatePermission: PhoneStatePermissionState;
  callMonitoringStatus: CallMonitoringStatusKey;
  historyCount: number;
  safeWordMetadata: FamilySafeWordMetadata;
  dataActionFeedback: string | null;
  dataActionError: string | null;
  onRequestNotificationPrompt: () => void;
  onOpenAndroidSettingsPrompt: () => void;
  onDeleteAnalysisHistory: () => void;
  onDeleteSafeWord: () => void;
  onDeleteAllLocalData: () => void;
  onClearDataFeedback: () => void;
  onReplayOnboarding: () => void;
}

export function PrivacyCenterView({
  notificationPermission,
  phoneStatePermission,
  callMonitoringStatus,
  historyCount,
  safeWordMetadata,
  dataActionFeedback,
  dataActionError,
  onRequestNotificationPrompt,
  onOpenAndroidSettingsPrompt,
  onDeleteAnalysisHistory,
  onDeleteSafeWord,
  onDeleteAllLocalData,
  onClearDataFeedback,
  onReplayOnboarding,
}: PrivacyCenterViewProps) {
  const [confirmClearHistory, setConfirmClearHistory] = useState(false);
  const [confirmClearSafeWord, setConfirmClearSafeWord] = useState(false);
  const [confirmDeleteAll, setConfirmDeleteAll] = useState(false);

  const phoneStateValue =
    callMonitoringStatus === 'unsupported_device'
      ? 'Unavailable (no telephony)'
      : phoneStatePermission === 'granted'
        ? 'Allowed (state only, no audio)'
        : phoneStatePermission === 'denied'
          ? 'Denied (enable in Settings)'
          : 'Optional (ask on Home opt-in)';

  return (
    <div className="space-y-5">
      <div className="space-y-1">
        <h2 className="text-xl font-bold text-[var(--ds-text-primary)]">Privacy Center</h2>
        <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
          Plain-language details on how VoiceTrust AI handles selected audio, local storage,
          Android permissions, and data deletion.
        </p>
      </div>

      {dataActionFeedback && (
        <SignalInAppAlertBanner
          title="Local Data Updated"
          message={dataActionFeedback}
          severity="safe"
          onDismiss={onClearDataFeedback}
        />
      )}

      {dataActionError && (
        <SignalInAppAlertBanner
          title="Storage Operation Issue"
          message={dataActionError}
          severity="high_risk"
          onDismiss={onClearDataFeedback}
        />
      )}

      {/* 1. Data Processing */}
      <SignalCard className="p-4 space-y-2.5">
        <SignalSectionHeader
          title="1. Data Processing"
          supportingText="What is processed when you select an audio file in Voice Lab."
        />
        <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
          Selected audio clips are decoded in memory, resampled to 16 kHz mono for the AASIST
          anti-spoofing model, and evaluated locally on-device with ONNX Runtime Mobile.
        </p>
        <div>
          <SignalKeyValueRow label="Audio Analysis Mode" value="On-device only (ONNX)" />
          <SignalKeyValueRow label="Cloud Audio Processing" value="Not implemented" />
          <SignalKeyValueRow label="Cellular Call Audio" value="Not accessed (OS blocked)" />
        </div>
      </SignalCard>

      {/* 2. Stored Information */}
      <SignalCard className="p-4 space-y-2">
        <SignalSectionHeader
          title="2. Stored Information"
          supportingText="Only the local records needed for app functionality are saved."
        />
        <div>
          <SignalKeyValueRow
            label="Analysis History"
            value={`${historyCount} metadata ${historyCount === 1 ? 'entry' : 'entries'} (Room)`}
          />
          <SignalKeyValueRow label="Raw Audio Files" value="Not stored by default" />
          <SignalKeyValueRow
            label="Family Safe Word"
            value={safeWordMetadata.isEnabled ? 'Enabled · Keystore AES-256-GCM' : 'Not configured'}
          />
          <SignalKeyValueRow label="App Preferences" value="DataStore (theme, opt-ins)" />
          <SignalKeyValueRow label="Cloud / Device Backup" value="Disabled (allowBackup=false)" />
        </div>
      </SignalCard>

      {/* 3. Audio Privacy */}
      <SignalCard className="p-4 space-y-2.5">
        <SignalSectionHeader
          title="3. Audio Privacy"
          supportingText="Temporary buffers are zeroed and released when analysis finishes or is cancelled."
        />
        <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">
          VoiceTrust AI never automatically uploads audio files. Temporary PCM and float tensor
          buffers are zeroed and released in a finally block after each run, error, or
          cancellation.
        </p>
        <div>
          <SignalKeyValueRow label="Automatic Uploads" value="None (no INTERNET perm)" />
          <SignalKeyValueRow label="Temporary RAM Buffers" value="Zeroed after run/cancel" />
          <SignalKeyValueRow label="Notification Previews" value="No filenames or audio info" />
        </div>
      </SignalCard>

      {/* 4. Permissions */}
      <SignalCard className="p-4 space-y-3">
        <SignalSectionHeader
          title="4. Permissions"
          supportingText="Only two optional permissions are declared in AndroidManifest.xml."
        />

        {notificationPermission === 'granted' && (
          <div className="inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg bg-[var(--ds-safe-bg)] text-[var(--ds-safe)] font-mono text-xs font-medium">
            <CheckCircle2 className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
            <span>Notifications Allowed (POST_NOTIFICATIONS)</span>
          </div>
        )}

        {notificationPermission === 'not_requested' && (
          <SignalButton
            variant="secondary"
            onClick={onRequestNotificationPrompt}
            className="w-full min-h-[44px] text-xs"
          >
            <Bell className="w-4 h-4" aria-hidden="true" />
            Allow Alert Notifications
          </SignalButton>
        )}

        {notificationPermission === 'denied' && (
          <div className="space-y-2">
            <div className="inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg bg-[var(--ds-warning-bg)] text-[var(--ds-warning)] font-mono text-xs font-medium">
              <BellOff className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
              <span>Notifications Denied · In-App Alerts Active</span>
            </div>
            <p className="text-[11px] text-[var(--ds-text-secondary)]">
              Enable or revoke permissions anytime through Android App Settings.
            </p>
          </div>
        )}

        <div>
          <SignalKeyValueRow label="POST_NOTIFICATIONS" value="Suspicious & completed alerts" />
          <SignalKeyValueRow label="READ_PHONE_STATE" value={phoneStateValue} />
          <SignalKeyValueRow label="INTERNET" value="Not declared" />
          <SignalKeyValueRow label="RECORD_AUDIO" value="Not declared (SAF import)" />
          <SignalKeyValueRow label="Contacts / Logs / Storage" value="Never requested" />
        </div>

        <SignalButton
          variant="ghost"
          onClick={onOpenAndroidSettingsPrompt}
          className="w-full min-h-[44px] text-xs"
        >
          <Settings className="w-4 h-4" aria-hidden="true" />
          Manage or Revoke Permissions in Settings
        </SignalButton>
      </SignalCard>

      {/* 5. Delete My Data */}
      <SignalCard className="p-4 space-y-3">
        <SignalSectionHeader
          title="5. Delete My Data"
          supportingText="Permanently clear saved analysis history, your Family Safe Word, or all local app data."
        />
        <div className="space-y-2">
          <SignalButton
            variant="ghost"
            disabled={historyCount === 0}
            onClick={() => setConfirmClearHistory(true)}
            className="w-full min-h-[44px] text-xs"
          >
            <Trash2 className="w-4 h-4" aria-hidden="true" />
            Delete Analysis History ({historyCount})
          </SignalButton>
          <SignalButton
            variant="ghost"
            disabled={!safeWordMetadata.isEnabled}
            onClick={() => setConfirmClearSafeWord(true)}
            className="w-full min-h-[44px] text-xs"
          >
            <KeyRound className="w-4 h-4" aria-hidden="true" />
            Erase Family Safe Word
          </SignalButton>
          <SignalButton
            variant="danger"
            onClick={() => setConfirmDeleteAll(true)}
            className="w-full min-h-[44px] text-xs"
          >
            <Trash2 className="w-4 h-4" aria-hidden="true" />
            Delete All Local App Data
          </SignalButton>
        </div>
      </SignalCard>

      {/* 6. Privacy Information */}
      <SignalCard className="p-4 space-y-3">
        <SignalSectionHeader
          title="6. Privacy Information"
          supportingText="Truthful disclosure of what is implemented in this build."
        />
        <ul className="space-y-2 text-xs leading-relaxed text-[var(--ds-text-secondary)] list-disc pl-4">
          {PRIVACY_DISCLOSURE_BULLETS.map((bullet) => (
            <li key={bullet.id}>{bullet.text}</li>
          ))}
        </ul>
        <SignalButton
          variant="ghost"
          onClick={onReplayOnboarding}
          className="w-full min-h-[44px] text-xs"
        >
          <RotateCcw className="w-4 h-4" aria-hidden="true" />
          Replay Onboarding &amp; Privacy Guide
        </SignalButton>
      </SignalCard>

      <SignalAlertDialog
        isOpen={confirmClearHistory}
        title="Delete All Analysis History?"
        message={`This permanently removes all ${historyCount} saved analysis reports from local storage.`}
        confirmLabel="Delete History"
        dismissLabel="Cancel"
        isHighRisk
        onConfirm={() => {
          setConfirmClearHistory(false);
          onDeleteAnalysisHistory();
        }}
        onDismiss={() => setConfirmClearHistory(false)}
      />

      <SignalAlertDialog
        isOpen={confirmClearSafeWord}
        title="Erase Family Safe Word?"
        message="This permanently removes your stored Family Safe Word and deletes its encryption key on Android."
        confirmLabel="Erase Safe Word"
        dismissLabel="Cancel"
        isHighRisk
        onConfirm={() => {
          setConfirmClearSafeWord(false);
          onDeleteSafeWord();
        }}
        onDismiss={() => setConfirmClearSafeWord(false)}
      />

      <SignalAlertDialog
        isOpen={confirmDeleteAll}
        title="Delete All Local App Data?"
        message="This permanently deletes all analysis reports, erases your Family Safe Word, and resets optional call-state and upkeep preferences."
        confirmLabel="Delete All Data"
        dismissLabel="Cancel"
        isHighRisk
        onConfirm={() => {
          setConfirmDeleteAll(false);
          onDeleteAllLocalData();
        }}
        onDismiss={() => setConfirmDeleteAll(false)}
      />
    </div>
  );
}
