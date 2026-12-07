// Firestore security rules tests. Run: npm --prefix firebase test
// (starts the Firestore emulator via `firebase emulators:exec`; needs Java 21+).
import { after, before, beforeEach, describe, test } from 'node:test';
import { readFileSync } from 'node:fs';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  arrayRemove,
  arrayUnion,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';

const PROJECT_ID = 'demo-thirtydayreset';
const CODE = 'ABC234';

/** @type {import('@firebase/rules-unit-testing').RulesTestEnvironment} */
let env;

const member = (overrides = {}) => ({
  displayName: 'Sam',
  startDate: '2027-01-02',
  currentDay: 3,
  streak: 3,
  lastCheckIn: null,
  ...overrides,
});

const db = (uid) => env.authenticatedContext(uid).firestore();

/** Seeds a group with the given members, bypassing rules. */
async function seedGroup(memberIds, code = CODE) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await setDoc(doc(admin, 'groups', code), {
      name: 'Morning crew',
      inviteCode: code,
      createdAt: new Date(),
      memberIds,
    });
    for (const uid of memberIds) {
      await setDoc(doc(admin, 'groups', code, 'members', uid), member({ displayName: uid }));
    }
  });
}

/** What the app does to join: add self to memberIds + create own member doc, atomically. */
function joinBatch(uid, code = CODE) {
  const f = db(uid);
  const batch = writeBatch(f);
  batch.update(doc(f, 'groups', code), { memberIds: arrayUnion(uid) });
  batch.set(doc(f, 'groups', code, 'members', uid), member({ displayName: uid }));
  return batch.commit();
}

before(async () => {
  env = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
});

beforeEach(async () => {
  await env.clearFirestore();
});

after(async () => {
  await env.cleanup();
});

describe('reading groups', () => {
  test('a member can read their group', async () => {
    await seedGroup(['alice', 'bob']);
    await assertSucceeds(getDoc(doc(db('alice'), 'groups', CODE)));
  });

  test('a non-member cannot read the group', async () => {
    await seedGroup(['alice']);
    await assertFails(getDoc(doc(db('mallory'), 'groups', CODE)));
  });

  test('signed-out users cannot read anything', async () => {
    await seedGroup(['alice']);
    const anon = env.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(anon, 'groups', CODE)));
  });

  test('listing my groups works only with a memberIds filter', async () => {
    await seedGroup(['alice']);
    const f = db('alice');
    await assertSucceeds(getDocs(query(collection(f, 'groups'), where('memberIds', 'array-contains', 'alice'))));
    await assertFails(getDocs(collection(f, 'groups')));
  });

  test('a non-member cannot read member docs', async () => {
    await seedGroup(['alice']);
    await assertFails(getDocs(collection(db('mallory'), 'groups', CODE, 'members')));
    await assertSucceeds(getDocs(collection(db('alice'), 'groups', CODE, 'members')));
  });
});

describe('creating a group', () => {
  test('creator can create a group with only themselves and their member doc', async () => {
    const f = db('alice');
    const batch = writeBatch(f);
    batch.set(doc(f, 'groups', CODE), {
      name: 'Morning crew',
      inviteCode: CODE,
      createdAt: serverTimestamp(),
      memberIds: ['alice'],
    });
    batch.set(doc(f, 'groups', CODE, 'members', 'alice'), member());
    await assertSucceeds(batch.commit());
  });

  test('group id must be a valid invite code equal to inviteCode', async () => {
    const f = db('alice');
    await assertFails(
      setDoc(doc(f, 'groups', 'abc10o'), {
        name: 'x', inviteCode: 'abc10o', createdAt: serverTimestamp(), memberIds: ['alice'],
      }),
    );
    await assertFails(
      setDoc(doc(f, 'groups', CODE), {
        name: 'x', inviteCode: 'ZZZ999', createdAt: serverTimestamp(), memberIds: ['alice'],
      }),
    );
    // L is excluded from the alphabet (reads like 1).
    await assertFails(
      setDoc(doc(f, 'groups', 'ABCL23'), {
        name: 'x', inviteCode: 'ABCL23', createdAt: serverTimestamp(), memberIds: ['alice'],
      }),
    );
  });

  test('creator cannot add other people or extra fields', async () => {
    const f = db('alice');
    await assertFails(
      setDoc(doc(f, 'groups', CODE), {
        name: 'x', inviteCode: CODE, createdAt: serverTimestamp(), memberIds: ['alice', 'bob'],
      }),
    );
    await assertFails(
      setDoc(doc(f, 'groups', CODE), {
        name: 'x', inviteCode: CODE, createdAt: serverTimestamp(), memberIds: ['alice'], owner: 'alice',
      }),
    );
  });

  test('cannot take over an existing group by overwriting it (code collision)', async () => {
    await seedGroup(['bob']);
    await assertFails(
      setDoc(doc(db('alice'), 'groups', CODE), {
        name: 'mine now', inviteCode: CODE, createdAt: serverTimestamp(), memberIds: ['alice'],
      }),
    );
  });
});

describe('joining', () => {
  test('anyone with the code can join a group that has room', async () => {
    await seedGroup(['alice', 'bob']);
    await assertSucceeds(joinBatch('carol'));
  });

  test('a group refuses a 6th member', async () => {
    await seedGroup(['u1', 'u2', 'u3', 'u4', 'u5']);
    await assertFails(joinBatch('u6'));
  });

  test('a 5th member is still allowed', async () => {
    await seedGroup(['u1', 'u2', 'u3', 'u4']);
    await assertSucceeds(joinBatch('u5'));
  });

  test('a joiner cannot add someone else or remove existing members', async () => {
    await seedGroup(['alice', 'bob']);
    const f = db('mallory');
    await assertFails(updateDoc(doc(f, 'groups', CODE), { memberIds: arrayUnion('eve') }));
    await assertFails(updateDoc(doc(f, 'groups', CODE), { memberIds: ['alice', 'mallory'] }));
  });

  test('a member doc cannot be created without being in memberIds', async () => {
    await seedGroup(['alice']);
    await assertFails(setDoc(doc(db('mallory'), 'groups', CODE, 'members', 'mallory'), member()));
  });

  test('joining a group that does not exist fails', async () => {
    await assertFails(joinBatch('carol', 'ZZZ999'));
  });
});

describe('member docs', () => {
  test('a user can update their own member doc', async () => {
    await seedGroup(['alice', 'bob']);
    await assertSucceeds(
      setDoc(doc(db('alice'), 'groups', CODE, 'members', 'alice'), member({ currentDay: 4, streak: 4, lastCheckIn: serverTimestamp() })),
    );
  });

  test("a user cannot write another member's doc", async () => {
    await seedGroup(['alice', 'bob']);
    await assertFails(setDoc(doc(db('alice'), 'groups', CODE, 'members', 'bob'), member({ streak: 0, currentDay: 0 })));
    await assertFails(deleteDoc(doc(db('alice'), 'groups', CODE, 'members', 'bob')));
  });

  test('extra fields are rejected (letters and app lists never go to the server)', async () => {
    await seedGroup(['alice']);
    const ref = doc(db('alice'), 'groups', CODE, 'members', 'alice');
    await assertFails(setDoc(ref, member({ letter: 'Dear future me...' })));
    await assertFails(setDoc(ref, member({ blockedApps: ['com.instagram.android'] })));
  });

  test('invalid values are rejected', async () => {
    await seedGroup(['alice']);
    const ref = doc(db('alice'), 'groups', CODE, 'members', 'alice');
    await assertFails(setDoc(ref, member({ streak: 10, currentDay: 3 })));
    await assertFails(setDoc(ref, member({ displayName: '' })));
    await assertFails(setDoc(ref, member({ startDate: 'Jan 2' })));
  });
});

describe('leaving and deleting', () => {
  test('a member can leave and delete their member doc', async () => {
    await seedGroup(['alice', 'bob']);
    const f = db('bob');
    const batch = writeBatch(f);
    batch.update(doc(f, 'groups', CODE), { memberIds: arrayRemove('bob') });
    batch.delete(doc(f, 'groups', CODE, 'members', 'bob'));
    await assertSucceeds(batch.commit());
  });

  test('a member cannot remove someone else', async () => {
    await seedGroup(['alice', 'bob']);
    await assertFails(updateDoc(doc(db('alice'), 'groups', CODE), { memberIds: arrayRemove('bob') }));
  });

  test('only the last member can delete the group', async () => {
    await seedGroup(['alice', 'bob']);
    await assertFails(deleteDoc(doc(db('alice'), 'groups', CODE)));

    await seedGroup(['alice']);
    await assertSucceeds(deleteDoc(doc(db('alice'), 'groups', CODE)));
  });
});
