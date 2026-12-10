// Firestore security rules tests. Run: npm --prefix firebase test
// (starts the Firestore emulator via `firebase emulators:exec`; needs Java 21+).
// Model and reasoning: docs/data-model.md, ADR-0013.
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
const GID = 'abcdefghij0123456789'; // 20 chars, like a Firestore auto id
const GID2 = 'klmnopqrst0123456789';
const CODE = 'ABC234';
const CODE2 = 'XYZ789';

/** @type {import('@firebase/rules-unit-testing').RulesTestEnvironment} */
let env;

const inDays = (n) => new Date(Date.now() + n * 86_400_000);
const utcDay = (offset = 0) => inDays(offset).toISOString().slice(0, 10);

const member = (overrides = {}) => ({
  displayName: 'Sam',
  startDate: '2027-01-02',
  currentDay: 3,
  daysKept: 3,
  lastCheckIn: null,
  status: 'active',
  ...overrides,
});

const db = (uid) => env.authenticatedContext(uid).firestore();

/** Seeds a group, its invite, member docs and users docs, bypassing rules. */
async function seedGroup(memberIds, { gid = GID, code = CODE, expiresInDays = 7, otherGroups = 0 } = {}) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await setDoc(doc(admin, 'groups', gid), {
      name: 'Morning crew',
      inviteCode: code,
      createdAt: new Date(),
      memberIds,
    });
    await setDoc(doc(admin, 'invites', code), {
      groupId: gid,
      groupName: 'Morning crew',
      memberCount: memberIds.length,
      createdAt: new Date(),
      expiresAt: inDays(expiresInDays),
    });
    for (const uid of memberIds) {
      await setDoc(doc(admin, 'groups', gid, 'members', uid), member({ displayName: uid }));
      const extra = Array.from({ length: otherGroups }, (_, i) => `other${i}`);
      await setDoc(doc(admin, 'users', uid), { groupIds: [gid, ...extra] }, { merge: true });
    }
  });
}

/** What the app does to create a group: group + invite + own member doc + users doc, atomically. */
function createGroupBatch(uid, { gid = GID, code = CODE, name = 'Morning crew', groupExtra = {}, inviteExtra = {} } = {}) {
  const f = db(uid);
  const batch = writeBatch(f);
  batch.set(doc(f, 'groups', gid), {
    name,
    inviteCode: code,
    createdAt: serverTimestamp(),
    memberIds: [uid],
    ...groupExtra,
  });
  batch.set(doc(f, 'invites', code), {
    groupId: gid,
    groupName: name,
    memberCount: 1,
    createdAt: serverTimestamp(),
    expiresAt: inDays(7),
    ...inviteExtra,
  });
  batch.set(doc(f, 'groups', gid, 'members', uid), member({ displayName: uid }));
  batch.set(doc(f, 'users', uid), { groupIds: arrayUnion(gid) }, { merge: true });
  return batch;
}

/** Join: add self, own member doc, bump the invite's memberCount, add the group to users/{me}. */
function joinBatch(uid, { gid = GID, code = CODE, newCount, skip = [] } = {}) {
  const f = db(uid);
  const batch = writeBatch(f);
  batch.update(doc(f, 'groups', gid), { memberIds: arrayUnion(uid) });
  if (!skip.includes('member')) batch.set(doc(f, 'groups', gid, 'members', uid), member({ displayName: uid }));
  if (!skip.includes('invite')) batch.update(doc(f, 'invites', code), { memberCount: newCount });
  if (!skip.includes('users')) batch.set(doc(f, 'users', uid), { groupIds: arrayUnion(gid) }, { merge: true });
  return batch;
}

function leaveBatch(uid, { gid = GID, code = CODE, newCount, skip = [] } = {}) {
  const f = db(uid);
  const batch = writeBatch(f);
  batch.update(doc(f, 'groups', gid), { memberIds: arrayRemove(uid) });
  batch.delete(doc(f, 'groups', gid, 'members', uid));
  batch.update(doc(f, 'invites', code), { memberCount: newCount });
  if (!skip.includes('users')) batch.set(doc(f, 'users', uid), { groupIds: arrayRemove(gid) }, { merge: true });
  return batch;
}

const cheer = (from, to, overrides = {}) => ({ from, to, presetId: 1, sentAt: serverTimestamp(), ...overrides });
const cheerRef = (f, id, gid = GID) => doc(f, 'groups', gid, 'cheers', id);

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
    await assertSucceeds(getDoc(doc(db('alice'), 'groups', GID)));
  });

  test('a non-member cannot read the group', async () => {
    await seedGroup(['alice']);
    await assertFails(getDoc(doc(db('mallory'), 'groups', GID)));
  });

  test('signed-out users cannot read anything', async () => {
    await seedGroup(['alice']);
    const anon = env.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(anon, 'groups', GID)));
    await assertFails(getDoc(doc(anon, 'invites', CODE)));
  });

  test('listing my groups works only with a memberIds filter', async () => {
    await seedGroup(['alice']);
    const f = db('alice');
    await assertSucceeds(getDocs(query(collection(f, 'groups'), where('memberIds', 'array-contains', 'alice'))));
    await assertFails(getDocs(collection(f, 'groups')));
  });

  test('a non-member cannot read member docs, a member can', async () => {
    await seedGroup(['alice', 'bob']);
    await assertFails(getDocs(collection(db('mallory'), 'groups', GID, 'members')));
    await assertSucceeds(getDoc(doc(db('alice'), 'groups', GID, 'members', 'bob')));
  });
});

describe('invite lookup', () => {
  test('a signed-in non-member can get an invite by code (the join preview)', async () => {
    await seedGroup(['alice', 'bob']);
    const snap = await assertSucceeds(getDoc(doc(db('mallory'), 'invites', CODE)));
    if (snap.data().groupName !== 'Morning crew' || snap.data().memberCount !== 2) throw new Error('preview fields');
  });

  test('invites cannot be listed', async () => {
    await seedGroup(['alice']);
    await assertFails(getDocs(collection(db('mallory'), 'invites')));
  });

  test('a malformed code cannot be looked up', async () => {
    await assertFails(getDoc(doc(db('mallory'), 'invites', 'abc123')));
  });
});

describe('creating a group', () => {
  test('creator creates group, invite, own member doc and users doc in one batch', async () => {
    await assertSucceeds(createGroupBatch('alice').commit());
  });

  test('group id must not look like an invite code', async () => {
    await assertFails(createGroupBatch('alice', { gid: CODE }).commit());
  });

  test('no extra fields on the group', async () => {
    await assertFails(createGroupBatch('alice', { groupExtra: { owner: 'alice' } }).commit());
  });

  test('cannot start with other members', async () => {
    await assertFails(createGroupBatch('alice', { groupExtra: { memberIds: ['alice', 'bob'] } }).commit());
  });

  test('group name is 1 to 30 characters', async () => {
    await assertSucceeds(createGroupBatch('alice', { name: 'x'.repeat(30) }).commit());
    await assertFails(createGroupBatch('bob', { name: 'x'.repeat(31), gid: GID2, code: CODE2 }).commit());
    await assertFails(createGroupBatch('carol', { name: '' }).commit());
  });

  test('createdAt must be the server time', async () => {
    await assertFails(createGroupBatch('alice', { groupExtra: { createdAt: new Date('2020-01-01') } }).commit());
  });

  test('the users doc must gain the group in the same batch', async () => {
    const f = db('alice');
    const batch = writeBatch(f);
    batch.set(doc(f, 'groups', GID), { name: 'Crew', inviteCode: CODE, createdAt: serverTimestamp(), memberIds: ['alice'] });
    batch.set(doc(f, 'invites', CODE), {
      groupId: GID, groupName: 'Crew', memberCount: 1, createdAt: serverTimestamp(), expiresAt: inDays(7),
    });
    await assertFails(batch.commit());
  });

  test('the invite must be created in the same batch and point at the group', async () => {
    await assertFails(createGroupBatch('alice', { inviteExtra: { groupId: GID2 } }).commit());
  });

  test('invite expiry must be about 7 days out', async () => {
    await assertFails(createGroupBatch('alice', { inviteExtra: { expiresAt: inDays(30) } }).commit());
    await assertFails(createGroupBatch('bob', { inviteExtra: { expiresAt: inDays(1) }, gid: GID2, code: CODE2 }).commit());
  });

  test('invite memberCount and name must match the group', async () => {
    await assertFails(createGroupBatch('alice', { inviteExtra: { memberCount: 3 } }).commit());
    await assertFails(createGroupBatch('bob', { inviteExtra: { groupName: 'Other' }, gid: GID2, code: CODE2 }).commit());
  });

  test('a fourth group is refused (users.groupIds max 3)', async () => {
    const f = db('alice');
    await assertFails(setDoc(doc(f, 'users', 'alice'), { groupIds: ['a', 'b', 'c', 'd'] }));
  });
});

describe('joining a group', () => {
  test('someone with a valid code joins with the full batch', async () => {
    await seedGroup(['alice']);
    await assertSucceeds(joinBatch('bob', { newCount: 2 }).commit());
  });

  test('an expired invite cannot be used', async () => {
    await seedGroup(['alice'], { expiresInDays: -1 });
    await assertFails(joinBatch('bob', { newCount: 2 }).commit());
  });

  test('a sixth member is refused', async () => {
    await seedGroup(['a', 'b', 'c', 'd', 'e']);
    await assertFails(joinBatch('f', { newCount: 6 }).commit());
  });

  test('cannot add someone else or remove others while joining', async () => {
    await seedGroup(['alice', 'bob']);
    const f = db('mallory');
    await assertFails(updateDoc(doc(f, 'groups', GID), { memberIds: ['alice', 'mallory', 'zed'] }));
    await assertFails(updateDoc(doc(f, 'groups', GID), { memberIds: ['mallory'] }));
  });

  test('joining without the users doc update is refused', async () => {
    await seedGroup(['alice']);
    await assertFails(joinBatch('bob', { newCount: 2, skip: ['users'] }).commit());
  });

  test('joining without the member doc is refused', async () => {
    await seedGroup(['alice']);
    await assertFails(joinBatch('bob', { newCount: 2, skip: ['member'] }).commit());
  });

  test('the invite memberCount must match the new size', async () => {
    await seedGroup(['alice']);
    await assertFails(joinBatch('bob', { newCount: 5 }).commit());
  });

  test('a person already in 3 groups cannot join a fourth', async () => {
    await seedGroup(['alice']);
    await env.withSecurityRulesDisabled((ctx) =>
      setDoc(doc(ctx.firestore(), 'users', 'bob'), { groupIds: ['x', 'y', 'z'] }),
    );
    await assertFails(joinBatch('bob', { newCount: 2 }).commit());
  });
});

describe('leaving, renaming, new code, deleting', () => {
  test('a member leaves with the full batch', async () => {
    await seedGroup(['alice', 'bob']);
    await assertSucceeds(leaveBatch('bob', { newCount: 1 }).commit());
  });

  test('cannot remove someone else', async () => {
    await seedGroup(['alice', 'bob']);
    await assertFails(updateDoc(doc(db('alice'), 'groups', GID), { memberIds: arrayRemove('bob') }));
  });

  test('leaving without dropping the group from users/{me} is refused', async () => {
    await seedGroup(['alice', 'bob']);
    await assertFails(leaveBatch('bob', { newCount: 1, skip: ['users'] }).commit());
  });

  test('the last member deletes the group, its invite and own docs', async () => {
    await seedGroup(['alice']);
    const f = db('alice');
    const batch = writeBatch(f);
    batch.delete(doc(f, 'invites', CODE));
    batch.delete(doc(f, 'groups', GID, 'members', 'alice'));
    batch.delete(doc(f, 'groups', GID));
    batch.set(doc(f, 'users', 'alice'), { groupIds: [] });
    await assertSucceeds(batch.commit());
  });

  test('with other members present the group cannot be deleted', async () => {
    await seedGroup(['alice', 'bob']);
    await assertFails(deleteDoc(doc(db('alice'), 'groups', GID)));
  });

  test('a member can rename, within 1 to 30 characters', async () => {
    await seedGroup(['alice']);
    const ref = doc(db('alice'), 'groups', GID);
    await assertSucceeds(updateDoc(ref, { name: 'New name' }));
    await assertFails(updateDoc(ref, { name: 'x'.repeat(31) }));
    await assertFails(updateDoc(ref, { name: '' }));
  });

  test('a non-member cannot rename', async () => {
    await seedGroup(['alice']);
    await assertFails(updateDoc(doc(db('mallory'), 'groups', GID), { name: 'Mine now' }));
  });

  test('any member can make a new code: new invite, group.inviteCode, delete the old invite', async () => {
    await seedGroup(['alice', 'bob']);
    const f = db('bob');
    const batch = writeBatch(f);
    batch.set(doc(f, 'invites', CODE2), {
      groupId: GID, groupName: 'Morning crew', memberCount: 2, createdAt: serverTimestamp(), expiresAt: inDays(7),
    });
    batch.update(doc(f, 'groups', GID), { inviteCode: CODE2 });
    batch.delete(doc(f, 'invites', CODE));
    await assertSucceeds(batch.commit());
  });

  test('a non-member cannot make a new code or delete an invite', async () => {
    await seedGroup(['alice']);
    const f = db('mallory');
    const batch = writeBatch(f);
    batch.set(doc(f, 'invites', CODE2), {
      groupId: GID, groupName: 'Morning crew', memberCount: 1, createdAt: serverTimestamp(), expiresAt: inDays(7),
    });
    batch.update(doc(f, 'groups', GID), { inviteCode: CODE2 });
    await assertFails(batch.commit());
    await assertFails(deleteDoc(doc(f, 'invites', CODE)));
  });

  test('changing inviteCode without creating the matching invite is refused', async () => {
    await seedGroup(['alice']);
    await assertFails(updateDoc(doc(db('alice'), 'groups', GID), { inviteCode: CODE2 }));
  });
});

describe('member docs', () => {
  test('a member writes only their own doc', async () => {
    await seedGroup(['alice', 'bob']);
    await assertSucceeds(setDoc(doc(db('alice'), 'groups', GID, 'members', 'alice'), member({ currentDay: 4, daysKept: 4 })));
    await assertFails(setDoc(doc(db('alice'), 'groups', GID, 'members', 'bob'), member()));
  });

  test('values are bounded', async () => {
    await seedGroup(['alice']);
    const ref = doc(db('alice'), 'groups', GID, 'members', 'alice');
    await assertFails(setDoc(ref, member({ currentDay: 3, daysKept: 10 })));
    await assertFails(setDoc(ref, member({ currentDay: 401, daysKept: 0 })));
    await assertFails(setDoc(ref, member({ status: 'missed' })));
    await assertFails(setDoc(ref, member({ startDate: 'tomorrow' })));
    await assertSucceeds(setDoc(ref, member({ displayName: 'x'.repeat(20), status: 'paused', lastCheckIn: serverTimestamp() })));
    await assertFails(setDoc(ref, member({ displayName: 'x'.repeat(21) })));
    await assertFails(setDoc(ref, member({ displayName: '' })));
  });

  test('no extra fields: letters, app lists and sticker ids cannot be stored', async () => {
    await seedGroup(['alice']);
    const ref = doc(db('alice'), 'groups', GID, 'members', 'alice');
    for (const field of ['letter', 'apps', 'stickerId', 'streak', 'unlockCount']) {
      await assertFails(setDoc(ref, { ...member(), [field]: 'x' }));
    }
  });

  test('a non-member cannot create a member doc', async () => {
    await seedGroup(['alice']);
    await assertFails(setDoc(doc(db('mallory'), 'groups', GID, 'members', 'mallory'), member()));
  });

  test('a person can delete their own member doc after leaving', async () => {
    await seedGroup(['alice']);
    await env.withSecurityRulesDisabled((ctx) =>
      setDoc(doc(ctx.firestore(), 'groups', GID, 'members', 'ghost'), member()),
    );
    await assertSucceeds(deleteDoc(doc(db('ghost'), 'groups', GID, 'members', 'ghost')));
    await assertFails(deleteDoc(doc(db('mallory'), 'groups', GID, 'members', 'alice')));
  });
});

describe('encouragement (cheers)', () => {
  const id = (from, to, offset = 0) => `${utcDay(offset)}_${from}_${to}`;

  test('a member sends a preset to another member', async () => {
    await seedGroup(['alice', 'bob']);
    await assertSucceeds(setDoc(cheerRef(db('alice'), id('alice', 'bob')), cheer('alice', 'bob')));
  });

  test('yesterday and tomorrow in UTC are accepted (time zones), five days ago is not', async () => {
    await seedGroup(['alice', 'bob']);
    const f = db('alice');
    await assertSucceeds(setDoc(cheerRef(f, id('alice', 'bob', -1)), cheer('alice', 'bob')));
    await assertSucceeds(setDoc(cheerRef(f, id('alice', 'bob', 1)), cheer('alice', 'bob')));
    await assertFails(setDoc(cheerRef(f, id('alice', 'bob', -5)), cheer('alice', 'bob')));
  });

  test('a second one the same day fails (the doc already exists)', async () => {
    await seedGroup(['alice', 'bob']);
    const ref = cheerRef(db('alice'), id('alice', 'bob'));
    await assertSucceeds(setDoc(ref, cheer('alice', 'bob')));
    await assertFails(setDoc(ref, cheer('alice', 'bob', { presetId: 2 })));
  });

  test('only presets 0 to 3, and no free text', async () => {
    await seedGroup(['alice', 'bob']);
    const f = db('alice');
    await assertFails(setDoc(cheerRef(f, id('alice', 'bob')), cheer('alice', 'bob', { presetId: 4 })));
    await assertFails(setDoc(cheerRef(f, id('alice', 'bob')), cheer('alice', 'bob', { text: 'you got this' })));
  });

  test('cannot send as someone else, to yourself, or to a non-member', async () => {
    await seedGroup(['alice', 'bob']);
    const f = db('alice');
    await assertFails(setDoc(cheerRef(f, id('bob', 'alice')), cheer('bob', 'alice')));
    await assertFails(setDoc(cheerRef(f, id('alice', 'alice')), cheer('alice', 'alice')));
    await assertFails(setDoc(cheerRef(f, id('alice', 'mallory')), cheer('alice', 'mallory')));
  });

  test('a non-member cannot send', async () => {
    await seedGroup(['alice', 'bob']);
    await assertFails(setDoc(cheerRef(db('mallory'), id('mallory', 'bob')), cheer('mallory', 'bob')));
  });

  test('the doc id must match from and to', async () => {
    await seedGroup(['alice', 'bob', 'carol']);
    await assertFails(setDoc(cheerRef(db('alice'), id('alice', 'carol')), cheer('alice', 'bob')));
  });

  test('only the recipient can read or delete it; nobody can edit it', async () => {
    await seedGroup(['alice', 'bob', 'carol']);
    await assertSucceeds(setDoc(cheerRef(db('alice'), id('alice', 'bob')), cheer('alice', 'bob')));
    const ref = (uid) => cheerRef(db(uid), id('alice', 'bob'));
    await assertSucceeds(getDoc(ref('bob')));
    await assertFails(getDoc(ref('alice')));
    await assertFails(getDoc(ref('carol')));
    await assertFails(updateDoc(ref('bob'), { presetId: 2 }));
    await assertSucceeds(deleteDoc(ref('bob')));
  });
});

describe('users/{uid}', () => {
  test('owner can read and write their own doc', async () => {
    const f = db('alice');
    await assertSucceeds(setDoc(doc(f, 'users', 'alice'), { groupIds: [GID] }));
    await assertSucceeds(getDoc(doc(f, 'users', 'alice')));
  });

  test('nobody else can read or write it', async () => {
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'users', 'alice'), { groupIds: [] }));
    await assertFails(getDoc(doc(db('bob'), 'users', 'alice')));
    await assertFails(setDoc(doc(db('bob'), 'users', 'alice'), { groupIds: [GID] }));
  });

  test('at most 3 group ids and no other fields', async () => {
    const f = db('alice');
    await assertSucceeds(setDoc(doc(f, 'users', 'alice'), { groupIds: ['a', 'b', 'c'] }));
    await assertFails(setDoc(doc(f, 'users', 'alice'), { groupIds: ['a', 'b', 'c', 'd'] }));
    await assertFails(setDoc(doc(f, 'users', 'alice'), { groupIds: [], email: 'x@y.z' }));
  });
});

describe('everything else', () => {
  test('unknown collections are denied', async () => {
    await assertFails(setDoc(doc(db('alice'), 'letters', 'one'), { body: 'hi' }));
    await assertFails(getDoc(doc(db('alice'), 'profiles', 'alice')));
  });
});
