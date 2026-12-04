import { readFile } from 'node:fs/promises';
import { before, after, beforeEach, test } from 'node:test';
import assert from 'node:assert/strict';
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { addDoc, collection, deleteDoc, doc, getDoc, getDocs, limit, query, serverTimestamp, setDoc, updateDoc, where, orderBy, startAt, endAt, writeBatch } from 'firebase/firestore';

const projectId = 'demo-chatconnect-combined-rules';
let env;
before(async () => { env = await initializeTestEnvironment({projectId, firestore:{rules:await readFile(new URL('../firestore.rules', import.meta.url),'utf8')}}); });
after(async () => { if (env) await env.cleanup(); });
beforeEach(async () => { await env.clearFirestore(); });
const aid='a'.repeat(40), bid='b'.repeat(40);
async function createDiscovery(uid,id,discoverable=true){ const db=env.authenticatedContext(uid).firestore(),batch=writeBatch(db),data={schemaVersion:3,displayName:uid,category:'Technology',discoverable,createdAt:serverTimestamp(),updatedAt:serverTimestamp()}; batch.set(doc(db,`users/${uid}/private/discoveryV3`),{profileId:id}); batch.set(doc(db,`discoveryPublicV3/${id}`),data); await batch.commit(); }
test('discovery: opaque atomic opt-in, bounded opted-in query, non-opt-in/private mappings hidden',async()=>{
 await assertSucceeds(createDiscovery('alice',aid)); await assertSucceeds(createDiscovery('bob',bid));
 await assertSucceeds(updateDoc(doc(env.authenticatedContext('bob').firestore(),`discoveryPublicV3/${bid}`),{discoverable:false,updatedAt:serverTimestamp()}));
 const reader=env.authenticatedContext('reader').firestore(),alice=env.authenticatedContext('alice').firestore(),bob=env.authenticatedContext('bob').firestore();
 const q=query(collection(reader,'discoveryPublicV3'),where('schemaVersion','==',3),where('discoverable','==',true),limit(25));
 let visible; try { visible=await assertSucceeds(getDocs(q)); } catch(e) { throw new Error(`bounded opted-in discovery query denied: ${e.message}`); }
 assert.equal(visible.size,1);
 await assertFails(getDoc(doc(reader,`discoveryPublicV3/${bid}`)));
 await assertFails(getDoc(doc(bob,`users/alice/private/discoveryV3`)));
 await assertFails(getDocs(query(collection(reader,'discoveryPublicV3'),limit(25))));
 await assertFails(getDocs(query(collection(reader,'discoveryPublicV3'),where('discoverable','==',true),limit(25))));
 await assertFails(getDocs(query(collection(reader,'discoveryPublicV3'),where('schemaVersion','==',3),limit(25))));
 await assertFails(getDocs(query(collection(env.unauthenticatedContext().firestore(),'discoveryPublicV3'),where('schemaVersion','==',3),where('discoverable','==',true),limit(25))));
 const filtered=query(collection(reader,'discoveryPublicV3'),where('schemaVersion','==',3),where('discoverable','==',true),where('category','==','Technology'),orderBy('displayName'),startAt('ali'),endAt('ali\uf8ff'),limit(25));
 assert.equal((await assertSucceeds(getDocs(filtered))).size,1);
 await assertFails(getDocs(query(collection(reader,'discoveryPublicV3'),where('schemaVersion','==',3),where('discoverable','==',true))));
 await assertFails(getDocs(query(collection(reader,'discoveryPublicV3'),where('schemaVersion','==',3),where('discoverable','==',true),limit(26))));
 await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(),`discoveryPublicV3/${aid}`)));
 await assertSucceeds(updateDoc(doc(alice,`discoveryPublicV3/${aid}`),{discoverable:false,updatedAt:serverTimestamp()}));
 await assertFails(getDoc(doc(reader,`discoveryPublicV3/${aid}`)));
});
test('discovery: rejects UID-keyed IDs, extra/private fields, invalid categories and unilateral owner writes',async()=>{
 const a=env.authenticatedContext('alice').firestore(),id='c'.repeat(40);
 await assertFails(setDoc(doc(a,'discoveryPublicV3/alice'),{schemaVersion:3,displayName:'Alice',category:'Technology',discoverable:true,createdAt:serverTimestamp(),updatedAt:serverTimestamp()}));
 await assertFails(setDoc(doc(a,`discoveryPublicV3/${id}`),{schemaVersion:3,displayName:'Alice',category:'Wallet',discoverable:true,createdAt:serverTimestamp(),updatedAt:serverTimestamp()}));
 await assertFails(setDoc(doc(a,`discoveryPublicV3/${id}`),{schemaVersion:3,displayName:'Alice',category:'Technology',discoverable:true,email:'private@example.test',createdAt:serverTimestamp(),updatedAt:serverTimestamp()}));
 await assertFails(setDoc(doc(a,`users/alice/private/discoveryV3`),{profileId:id}));
});
test('unlisted sensitive collections remain denied',async()=>{const a=env.authenticatedContext('alice').firestore(); await assertFails(setDoc(doc(a,'wallets/alice'),{balance:100})); await assertFails(getDoc(doc(a,'payments/secret')));});

test('discovery: only owner can delete profile and mapping atomically',async()=>{
 await createDiscovery('alice',aid);
 const alice=env.authenticatedContext('alice').firestore(), mallory=env.authenticatedContext('mallory').firestore();
 await assertFails(deleteDoc(doc(mallory,`discoveryPublicV3/${aid}`)));
 await assertFails(deleteDoc(doc(alice,`discoveryPublicV3/${aid}`)));
 await assertFails(deleteDoc(doc(alice,'users/alice/private/discoveryV3')));
 const batch=writeBatch(alice); batch.delete(doc(alice,`discoveryPublicV3/${aid}`)); batch.delete(doc(alice,'users/alice/private/discoveryV3')); await assertSucceeds(batch.commit());
});


test('discovery: an existing profile cannot be claimed, edited or deleted through a forged mapping',async()=>{
 await createDiscovery('alice',aid);
 const mallory=env.authenticatedContext('mallory').firestore(), alice=env.authenticatedContext('alice').firestore();
 await assertFails(setDoc(doc(mallory,'users/mallory/private/discoveryV3'),{profileId:aid}));
 const batch=writeBatch(mallory);
 batch.set(doc(mallory,'users/mallory/private/discoveryV3'),{profileId:aid});
 batch.update(doc(mallory,`discoveryPublicV3/${aid}`),{displayName:'Forged',updatedAt:serverTimestamp()});
 await assertFails(batch.commit());
 await assertFails(deleteDoc(doc(mallory,`discoveryPublicV3/${aid}`)));
 assert.equal((await assertSucceeds(getDoc(doc(alice,`discoveryPublicV3/${aid}`)))).data().displayName,'alice');
 assert.equal((await assertSucceeds(getDoc(doc(alice,'users/alice/private/discoveryV3')))).data().profileId,aid);
});

test('discovery: atomic writes with extra private fields or invalid category cannot enter clean projection collection',async()=>{
 const a=env.authenticatedContext('alice').firestore(), map=doc(a,'users/alice/private/discoveryV3'), p=doc(a,`discoveryPublicV3/${aid}`);
 for (const changes of [{email:'private@example.test'},{category:'Wallet'},{schemaVersion:2}]) {
  const batch=writeBatch(a); batch.set(map,{profileId:aid}); batch.set(p,{schemaVersion:3,displayName:'Alice',category:'Technology',discoverable:true,createdAt:serverTimestamp(),updatedAt:serverTimestamp(),...changes});
  await assertFails(batch.commit());
 }
});

test('discovery: legacy collection and mapping are inaccessible, even to owner',async()=>{
 await env.withSecurityRulesDisabled(async c=>{await setDoc(doc(c.firestore(),'discoveryProfiles/legacy'),{schemaVersion:2,discoverable:true,email:'private@example.test'}); await setDoc(doc(c.firestore(),'users/alice/private/discovery'),{profileId:'legacy'});});
 const alice=env.authenticatedContext('alice').firestore();
 await assertFails(getDoc(doc(alice,'discoveryProfiles/legacy')));
 await assertFails(getDocs(query(collection(alice,'discoveryProfiles'),where('discoverable','==',true),limit(25))));
 await assertFails(getDoc(doc(alice,'users/alice/private/discovery')));
});

test('discovery: privileged-write hazard is observable and requires a predeployment clean-collection audit',async()=>{
 // Admin SDK bypasses client rules. This documents why no privileged writer may
 // insert extra fields and why a fresh audited collection is a release gate.
 await env.withSecurityRulesDisabled(async c=>setDoc(doc(c.firestore(),`discoveryPublicV3/${aid}`),{schemaVersion:3,discoverable:true,email:'private@example.test'}));
 const db=env.authenticatedContext('reader').firestore();
 const q=query(collection(db,'discoveryPublicV3'),where('schemaVersion','==',3),where('discoverable','==',true),limit(25));
 const visible=await assertSucceeds(getDocs(q));
 assert.equal(visible.docs[0].data().email,'private@example.test');
 await assertFails(getDoc(doc(db,`discoveryPublicV3/${aid}`)));
});
