import { RiskTier } from '../theme/tokens';
import { AnalysisOutcomeStatus } from './homeData';
import { NotificationPermissionState } from '../navigation/destinations';

export type NotificationChannelId =
  | 'voicetrust_security_alerts'
  | 'voicetrust_analysis_updates'
  | 'voicetrust_protection_status';

export interface NotificationChannelSpec {
  id: NotificationChannelId;
  name: string;
  importance: 'HIGH' | 'DEFAULT' | 'LOW';
  description: string;
}

export const VOICETRUST_NOTIFICATION_CHANNELS: NotificationChannelSpec[] = [
  {
    id: 'voicetrust_security_alerts',
    name: 'Security Alerts',
    importance: 'HIGH',
    description:
      'Alerts when a completed voice analysis shows Suspicious or High Risk synthetic-speech indicators.',
  },
  {
    id: 'voicetrust_analysis_updates',
    name: 'Analysis Updates',
    importance: 'DEFAULT',
    description: 'Completion notices for Low Risk, Inconclusive, or interrupted Voice Lab checks.',
  },
  {
    id: 'voicetrust_protection_status',
    name: 'Protection Status & Background Tasks',
    importance: 'LOW',
    description:
      'Updates when supported protection features change state or scheduled upkeep completes.',
  },
];

export type VoiceTrustNotificationEvent =
  | {
      kind: 'analysis_completed';
      recordId: string;
      riskTier: RiskTier;
      analysisStatus: AnalysisOutcomeStatus;
    }
  | {
      kind: 'background_task_completed';
      taskName: string;
      summary: string;
    }
  | {
      kind: 'protection_feature_changed';
      featureName: string;
      isEnabled: boolean;
      detail: string;
    };

export interface DeliveredNotificationItem {
  id: string;
  channelId: NotificationChannelId;
  title: string;
  body: string;
  lockScreenPreview: string;
  riskTier: RiskTier | null;
  targetRoute: 'analysis_result' | 'settings' | 'home';
  targetRecordId?: string;
  actionLabel: string;
  dedupKey: string;
  deliveredAtEpochMs: number;
}

export type NotificationDeliveryResult =
  | { status: 'delivered'; notification: DeliveredNotificationItem }
  | {
      status: 'suppressed';
      reason: 'permission_denied' | 'duplicate_event' | 'unverified_event';
    };

export const DEDUP_WINDOW_MS = 30_000;

/**
 * Pure notification delivery policy mirroring Android `NotificationDeliveryPolicy`.
 * Enforces privacy-safe previews (zero raw audio or personal info), deduplication,
 * permission denial respect, and suppression of unverified/fabricated alerts.
 */
export class NotificationDeliveryController {
  private lastDeliveredByKey = new Map<string, number>();

  evaluate(params: {
    event: VoiceTrustNotificationEvent;
    permission: NotificationPermissionState;
    nowEpochMs?: number;
  }): NotificationDeliveryResult {
    const now = params.nowEpochMs ?? Date.now();
    if (params.permission !== 'granted') {
      return { status: 'suppressed', reason: 'permission_denied' };
    }

    const built = this.buildPayload(params.event, now);
    if (!built) {
      return { status: 'suppressed', reason: 'unverified_event' };
    }

    const lastSent = this.lastDeliveredByKey.get(built.dedupKey);
    if (lastSent !== undefined && now - lastSent < DEDUP_WINDOW_MS) {
      return { status: 'suppressed', reason: 'duplicate_event' };
    }

    this.lastDeliveredByKey.set(built.dedupKey, now);
    return { status: 'delivered', notification: built };
  }

  resetDeduplication(): void {
    this.lastDeliveredByKey.clear();
  }

  private buildPayload(
    event: VoiceTrustNotificationEvent,
    nowEpochMs: number,
  ): DeliveredNotificationItem | null {
    if (event.kind === 'analysis_completed') {
      if (event.analysisStatus === 'FAILED') {
        return {
          id: `notif-failed-${event.recordId}`,
          channelId: 'voicetrust_analysis_updates',
          title: 'VoiceTrust AI · Analysis Interrupted',
          body: 'An audio check could not complete. Open VoiceTrust AI to review details.',
          lockScreenPreview: 'VoiceTrust AI: Analysis update available.',
          riskTier: 'UNVERIFIED',
          targetRoute: 'analysis_result',
          targetRecordId: event.recordId,
          actionLabel: 'Open Details',
          dedupKey: `analysis:${event.recordId}:failed`,
          deliveredAtEpochMs: nowEpochMs,
        };
      }

      if (event.riskTier === 'UNVERIFIED') {
        return null;
      }

      if (event.riskTier === 'HIGH') {
        return {
          id: `notif-high-${event.recordId}`,
          channelId: 'voicetrust_security_alerts',
          title: 'VoiceTrust AI · High Risk Result',
          body: 'Signals associated with synthetic speech were detected. Open to review and verify independently.',
          lockScreenPreview: 'VoiceTrust AI: Security alert available.',
          riskTier: 'HIGH',
          targetRoute: 'analysis_result',
          targetRecordId: event.recordId,
          actionLabel: 'Open Result',
          dedupKey: `analysis:${event.recordId}:high`,
          deliveredAtEpochMs: nowEpochMs,
        };
      }

      if (event.riskTier === 'ELEVATED') {
        return {
          id: `notif-suspicious-${event.recordId}`,
          channelId: 'voicetrust_security_alerts',
          title: 'VoiceTrust AI · Suspicious Result',
          body: 'Further verification is recommended for a recent audio check. Tap to review.',
          lockScreenPreview: 'VoiceTrust AI: Verification result ready.',
          riskTier: 'ELEVATED',
          targetRoute: 'analysis_result',
          targetRecordId: event.recordId,
          actionLabel: 'Open Result',
          dedupKey: `analysis:${event.recordId}:elevated`,
          deliveredAtEpochMs: nowEpochMs,
        };
      }

      if (event.riskTier === 'LOW') {
        return {
          id: `notif-low-${event.recordId}`,
          channelId: 'voicetrust_analysis_updates',
          title: 'VoiceTrust AI · Analysis Complete (Low Risk)',
          body: 'No strong synthetic signal detected. Remember: Low Risk does not prove authenticity.',
          lockScreenPreview: 'VoiceTrust AI: Analysis complete.',
          riskTier: 'LOW',
          targetRoute: 'analysis_result',
          targetRecordId: event.recordId,
          actionLabel: 'View Result',
          dedupKey: `analysis:${event.recordId}:low`,
          deliveredAtEpochMs: nowEpochMs,
        };
      }

      return {
        id: `notif-inc-${event.recordId}`,
        channelId: 'voicetrust_analysis_updates',
        title: 'VoiceTrust AI · Inconclusive Result',
        body: 'The model could not confidently classify this audio check. Open to view guidance.',
        lockScreenPreview: 'VoiceTrust AI: Analysis update available.',
        riskTier: 'INCONCLUSIVE',
        targetRoute: 'analysis_result',
        targetRecordId: event.recordId,
        actionLabel: 'Open Result',
        dedupKey: `analysis:${event.recordId}:inconclusive`,
        deliveredAtEpochMs: nowEpochMs,
      };
    }

    if (event.kind === 'background_task_completed') {
      return {
        id: `notif-bg-${nowEpochMs}`,
        channelId: 'voicetrust_protection_status',
        title: `VoiceTrust AI · ${event.taskName} Complete`,
        body: event.summary,
        lockScreenPreview: 'VoiceTrust AI: Background check finished.',
        riskTier: null,
        targetRoute: 'settings',
        actionLabel: 'Open Settings',
        dedupKey: `bg:${event.taskName}`,
        deliveredAtEpochMs: nowEpochMs,
      };
    }

    const stateWord = event.isEnabled ? 'Enabled' : 'Paused';
    return {
      id: `notif-prot-${nowEpochMs}`,
      channelId: 'voicetrust_protection_status',
      title: `VoiceTrust AI · ${event.featureName} ${stateWord}`,
      body: event.detail,
      lockScreenPreview: 'VoiceTrust AI: Protection status updated.',
      riskTier: null,
      targetRoute: 'home',
      actionLabel: 'Open Home',
      dedupKey: `protection:${event.featureName}:${event.isEnabled}`,
      deliveredAtEpochMs: nowEpochMs,
    };
  }
}
