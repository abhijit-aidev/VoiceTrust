import assert from 'node:assert/strict';
import test from 'node:test';
import {
  PRIVACY_DISCLOSURE_BULLETS,
  executeDeleteAllLocalData,
} from '../privacyCenterData';
import {
  CORE_SAFETY_DISCLAIMER,
  FamilySafeWordController,
  KeyValueStorageAdapter,
} from '../safetyData';

function createMemoryStorage(): KeyValueStorageAdapter {
  const map = new Map<string, string>();
  return {
    getItem: (key) => map.get(key) ?? null,
    setItem: (key, value) => {
      map.set(key, value);
    },
    removeItem: (key) => {
      map.delete(key);
    },
  };
}

test('Privacy disclosures never include prohibited exaggerated security claims', () => {
  const combinedCopy = [
    ...PRIVACY_DISCLOSURE_BULLETS.map((b) => b.text),
    CORE_SAFETY_DISCLAIMER,
  ].join(' ');

  assert.equal(/100%\s*private/i.test(combinedCopy), false);
  assert.equal(/completely\s*secure/i.test(combinedCopy), false);
  assert.equal(/zero\s*data\s*collection/i.test(combinedCopy), false);
  assert.equal(/audio\s*never\s*leaves\s*your\s*phone/i.test(combinedCopy), false);
  // Verifies honest Play Services Downloadable Fonts and model asset disclosures are present
  assert.match(combinedCopy, /Downloadable Fonts/i);
  assert.match(combinedCopy, /aasist\.onnx/i);
});

test('executeDeleteAllLocalData clears history, safe word, and preferences cleanly', () => {
  const safeWordController = new FamilySafeWordController(createMemoryStorage());
  assert.equal(safeWordController.savePhrase('Morning lantern').ok, true);

  let historyCleared = false;
  let prefsReset = false;

  const outcome = executeDeleteAllLocalData({
    clearHistory: () => {
      historyCleared = true;
    },
    eraseSafeWord: () => safeWordController.disableAndErase(),
    resetOptionalPreferences: () => {
      prefsReset = true;
    },
  });

  assert.equal(outcome.ok, true);
  assert.equal(outcome.failedSteps.length, 0);
  assert.equal(historyCleared, true);
  assert.equal(prefsReset, true);
  assert.equal(safeWordController.getMetadata().isEnabled, false);
});

test('executeDeleteAllLocalData isolates and reports partial storage failures without crashing', () => {
  let prefsReset = false;

  const outcome = executeDeleteAllLocalData({
    clearHistory: () => {
      throw new Error('SQLiteDiskIOException');
    },
    eraseSafeWord: () => ({ ok: false, error: 'Keystore unavailable' }),
    resetOptionalPreferences: () => {
      prefsReset = true;
    },
  });

  assert.equal(outcome.ok, false);
  assert.equal(prefsReset, true);
  assert.deepEqual(outcome.failedSteps, ['analysis history', 'Family Safe Word']);
  assert.match(outcome.message, /analysis history/i);
  assert.match(outcome.message, /Family Safe Word/i);
});
