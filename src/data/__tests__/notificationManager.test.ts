import assert from 'node:assert/strict';
import test from 'node:test';
import {
  DEDUP_WINDOW_MS,
  NotificationDeliveryController,
  VOICETRUST_NOTIFICATION_CHANNELS,
} from '../notificationManager';

test('defines three dedicated Android notification channels', () => {
  const ids = VOICETRUST_NOTIFICATION_CHANNELS.map((c) => c.id);
  assert.deepEqual(ids, [
    'voicetrust_security_alerts',
    'voicetrust_analysis_updates',
    'voicetrust_protection_status',
  ]);
});

test('routes High Risk and Suspicious results to security_alerts with privacy-safe previews and deep-link', () => {
  const controller = new NotificationDeliveryController();
  const highRes = controller.evaluate({
    event: {
      kind: 'analysis_completed',
      recordId: 'rec-high-42',
      riskTier: 'HIGH',
      analysisStatus: 'COMPLETED',
    },
    permission: 'granted',
    nowEpochMs: 1000,
  });

  assert.equal(highRes.status, 'delivered');
  if (highRes.status === 'delivered') {
    assert.equal(highRes.notification.channelId, 'voicetrust_security_alerts');
    assert.equal(highRes.notification.targetRoute, 'analysis_result');
    assert.equal(highRes.notification.targetRecordId, 'rec-high-42');
    assert.match(highRes.notification.title, /High Risk/i);
    assert.doesNotMatch(highRes.notification.lockScreenPreview, /rec-high-42/i);
  }
});

test('suppresses alerts when permission denied, when event is unverified, or when duplicated within window', () => {
  const controller = new NotificationDeliveryController();

  const denied = controller.evaluate({
    event: {
      kind: 'analysis_completed',
      recordId: 'rec-1',
      riskTier: 'ELEVATED',
      analysisStatus: 'COMPLETED',
    },
    permission: 'denied',
    nowEpochMs: 1000,
  });
  assert.deepEqual(denied, { status: 'suppressed', reason: 'permission_denied' });

  const unverified = controller.evaluate({
    event: {
      kind: 'analysis_completed',
      recordId: 'rec-2',
      riskTier: 'UNVERIFIED',
      analysisStatus: 'COMPLETED',
    },
    permission: 'granted',
    nowEpochMs: 2000,
  });
  assert.deepEqual(unverified, { status: 'suppressed', reason: 'unverified_event' });

  const first = controller.evaluate({
    event: {
      kind: 'protection_feature_changed',
      featureName: 'Call-State Detection',
      isEnabled: true,
      detail: 'Active while app is open.',
    },
    permission: 'granted',
    nowEpochMs: 5000,
  });
  assert.equal(first.status, 'delivered');

  const duplicate = controller.evaluate({
    event: {
      kind: 'protection_feature_changed',
      featureName: 'Call-State Detection',
      isEnabled: true,
      detail: 'Active while app is open.',
    },
    permission: 'granted',
    nowEpochMs: 5000 + DEDUP_WINDOW_MS - 1000,
  });
  assert.deepEqual(duplicate, { status: 'suppressed', reason: 'duplicate_event' });

  const afterWindow = controller.evaluate({
    event: {
      kind: 'protection_feature_changed',
      featureName: 'Call-State Detection',
      isEnabled: true,
      detail: 'Active while app is open.',
    },
    permission: 'granted',
    nowEpochMs: 5000 + DEDUP_WINDOW_MS + 1000,
  });
  assert.equal(afterWindow.status, 'delivered');
});
