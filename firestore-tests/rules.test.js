// Security lives in ../firestore.rules, so these tests are what proves it.
// Run: cd firestore-tests && npm install && npm test   (needs Java for the Firestore emulator)
import { after, before, beforeEach, test } from 'node:test';
import { readFileSync } from 'node:fs';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { Bytes, doc, getDoc, serverTimestamp, setDoc, updateDoc, writeBatch, collection } from 'firebase/firestore';

let env;
const alice = () => env.authenticatedContext('alice').firestore();
const bob = () => env.authenticatedContext('bob').firestore();
const admin = () => env.authenticatedContext('admin').firestore();
const jpeg = (kb) => Bytes.fromUint8Array(new Uint8Array(kb * 1024));
const contribution = (uid, photos = ['front']) => ({
  uid, barcode: '8992753720014', name: 'Wafer', brand: 'Merek', ingredients: 'tepung terigu, gula',
  note: '', photos, status: 'PENDING', createdAt: serverTimestamp(),
});

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-gizipedia',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
});
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'users/admin'), { role: 'ADMIN' });
    await setDoc(doc(ctx.firestore(), 'users/alice'), { role: 'USER' });
    await setDoc(doc(ctx.firestore(), 'products/8992753720014'), { name: 'Wafer' });
  });
});
after(() => env.cleanup());

test('a user cannot make themselves admin', async () => {
  await assertFails(setDoc(doc(bob(), 'users/bob'), { role: 'ADMIN', createdAt: serverTimestamp() }));
  await assertSucceeds(setDoc(doc(bob(), 'users/bob'), { role: 'USER', createdAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(alice(), 'users/alice'), { role: 'ADMIN' }));
});

test('anyone reads products, only admins write them', async () => {
  await assertSucceeds(getDoc(doc(env.unauthenticatedContext().firestore(), 'products/8992753720014')));
  await assertFails(setDoc(doc(alice(), 'products/8992753720014'), { name: 'X' }));
  await assertSucceeds(setDoc(doc(admin(), 'products/8992753720014'), { name: 'X' }));
});

test('a contribution and its photos are sent together by their owner', async () => {
  const db = alice();
  const ref = doc(collection(db, 'contributions'));
  const batch = writeBatch(db);
  batch.set(ref, contribution('alice'));
  batch.set(doc(ref, 'photos/front'), { uid: 'alice', data: jpeg(250) });
  await assertSucceeds(batch.commit());
});

test('photos cannot be attached to someone else\'s or a missing contribution', async () => {
  await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'contributions/c1'), contribution('alice')));
  await assertFails(setDoc(doc(bob(), 'contributions/c1/photos/front'), { uid: 'bob', data: jpeg(10) }));
  await assertFails(setDoc(doc(bob(), 'contributions/nothing/photos/front'), { uid: 'bob', data: jpeg(10) }));
});

test('photos over 300 KB or of an undeclared kind are refused', async () => {
  const db = alice();
  const big = writeBatch(db);
  const a = doc(collection(db, 'contributions'));
  big.set(a, contribution('alice'));
  big.set(doc(a, 'photos/front'), { uid: 'alice', data: jpeg(301) });
  await assertFails(big.commit());
  const extra = writeBatch(db);
  const b = doc(collection(db, 'contributions'));
  extra.set(b, contribution('alice', ['front']));
  extra.set(doc(b, 'photos/nutrition'), { uid: 'alice', data: jpeg(10) });
  await assertFails(extra.commit());
});

test('a contribution cannot be faked as approved or for another user', async () => {
  await assertFails(setDoc(doc(alice(), 'contributions/x'), { ...contribution('alice'), status: 'APPROVED' }));
  await assertFails(setDoc(doc(alice(), 'contributions/y'), contribution('bob')));
});

test('users read only their own contributions; admins close them', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'contributions/c1'), contribution('alice'));
    await setDoc(doc(ctx.firestore(), 'contributions/c1/photos/front'), { uid: 'alice', data: jpeg(10) });
  });
  await assertSucceeds(getDoc(doc(alice(), 'contributions/c1')));
  await assertFails(getDoc(doc(bob(), 'contributions/c1')));
  await assertFails(getDoc(doc(bob(), 'contributions/c1/photos/front')));
  await assertFails(updateDoc(doc(alice(), 'contributions/c1'), { status: 'APPROVED' }));
  const db = admin();
  const batch = writeBatch(db);
  batch.update(doc(db, 'contributions/c1'), { status: 'APPROVED' });
  batch.delete(doc(db, 'contributions/c1/photos/front'));
  await assertSucceeds(batch.commit());
});

test('reports need a real note and the reporter\'s own id', async () => {
  const report = { uid: 'alice', barcode: '8992753720014', reason: 'composition', note: 'Komposisi beda dengan kemasan', status: 'OPEN', createdAt: serverTimestamp() };
  await assertSucceeds(setDoc(doc(alice(), 'reports/r1'), report));
  await assertFails(setDoc(doc(alice(), 'reports/r2'), { ...report, note: 'pendek' }));
  await assertFails(setDoc(doc(bob(), 'reports/r3'), report));
});
