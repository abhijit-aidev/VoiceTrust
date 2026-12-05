import assert from 'node:assert/strict';
import test from 'node:test';
import {
  CORE_SAFETY_DISCLAIMER,
  EMERGENCY_ACTION_CHECKLIST,
  FamilySafeWordController,
  KeyValueStorageAdapter,
  SAFE_WORD_SECURITY_CLARIFICATION,
  SCAM_AWARENESS_SCENARIOS,
  maskSafeWord,
  validateSafeWordPhrase,
} from '../safetyData';

function createMemoryStorage(failOnWrite = false, failOnRemove = false): KeyValueStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (key) => map.get(key) ?? null,
    setItem: (key, value) => {
      if (failOnWrite) throw new Error('QuotaExceededError');
      map.set(key, value);
    },
    removeItem: (key) => {
      if (failOnRemove) throw new Error('StorageLockedError');
      map.delete(key);
    },
  };
}

test('Safety catalog contains all 6 required scam scenarios with warning signs, do, and never-do lists', () => {
  assert.equal(SCAM_AWARENESS_SCENARIOS.length, 6);
  const expectedIds = [
    'urgent_money_requests',
    'family_emergency_scams',
    'otp_banking_requests',
    'secret_transactions',
    'suspicious_voice_notes',
    'unknown_apps_and_links',
  ];
  assert.deepEqual(
    SCAM_AWARENESS_SCENARIOS.map((s) => s.id),
    expectedIds,
  );
  for (const scenario of SCAM_AWARENESS_SCENARIOS) {
    assert.ok(scenario.shortExplanation.length > 20);
    assert.ok(scenario.warningSigns.length >= 2);
    assert.ok(scenario.whatToDo.length >= 2);
    assert.ok(scenario.whatNeverToDo.length >= 2);
  }
});

test('Emergency Action Checklist contains all 5 calm human-verification steps in order', () => {
  assert.equal(EMERGENCY_ACTION_CHECKLIST.length, 5);
  assert.deepEqual(
    EMERGENCY_ACTION_CHECKLIST.map((s) => s.stepNumber),
    [1, 2, 3, 4, 5],
  );
  assert.match(CORE_SAFETY_DISCLAIMER, /only one signal/i);
  assert.match(CORE_SAFETY_DISCLAIMER, /cannot prevent every scam/i);
  assert.match(SAFE_WORD_SECURITY_CLARIFICATION, /not cryptographic proof/i);
});

test('Safe Word validation rejects blank, too short, too long, and control characters', () => {
  assert.ok(validateSafeWordPhrase('   ') !== null);
  assert.ok(validateSafeWordPhrase('hi') !== null);
  assert.ok(validateSafeWordPhrase('x'.repeat(65)) !== null);
  assert.ok(validateSafeWordPhrase('line1\nline2') !== null);
  assert.equal(validateSafeWordPhrase('Blue teapot Sunday'), null);
});

test('FamilySafeWordController creates, masks by default, reveals on demand, updates, and erases', () => {
  const storage = createMemoryStorage();
  const controller = new FamilySafeWordController(storage);

  assert.equal(controller.getMetadata().isEnabled, false);
  assert.equal(controller.getMetadata().maskedPreview, 'Not set');

  const saved = controller.savePhrase('Blue teapot Sunday', 1_700_000_000_000);
  assert.equal(saved.ok, true);
  if (saved.ok) {
    assert.equal(saved.data.isEnabled, true);
    assert.equal(saved.data.maskedPreview, maskSafeWord('Blue teapot Sunday'.length));
    // Metadata must never leak plaintext phrase
    assert.equal(JSON.stringify(saved.data).includes('Blue teapot'), false);
  }

  const revealed = controller.revealPhrase();
  assert.equal(revealed.ok, true);
  if (revealed.ok) {
    assert.equal(revealed.data, 'Blue teapot Sunday');
  }

  const updated = controller.savePhrase('Copper kettle 42', 1_700_000_005_000);
  assert.equal(updated.ok, true);
  const revealedUpdated = controller.revealPhrase();
  assert.equal(revealedUpdated.ok, true);
  if (revealedUpdated.ok) {
    assert.equal(revealedUpdated.data, 'Copper kettle 42');
  }

  const erased = controller.disableAndErase();
  assert.equal(erased.ok, true);
  assert.equal(controller.getMetadata().isEnabled, false);
  assert.equal(controller.revealPhrase().ok, false);
});

test('FamilySafeWordController handles storage write and delete errors safely without throwing', () => {
  const writeFailController = new FamilySafeWordController(createMemoryStorage(true, false));
  const saveResult = writeFailController.savePhrase('Cedar bridge');
  assert.equal(saveResult.ok, false);

  const removeFailController = new FamilySafeWordController(createMemoryStorage(false, true));
  assert.equal(removeFailController.savePhrase('Cedar bridge').ok, true);
  const eraseResult = removeFailController.disableAndErase();
  assert.equal(eraseResult.ok, false);
});
