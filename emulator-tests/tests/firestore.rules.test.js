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
const profile = (name='User') => ({displayName:name,photoUrl:'',bio:'',createdAt:serverTimestamp(),updatedAt:serverTimestamp()});
async function seedProfile(uid) { await env.withSecurityRulesDisabled(async c => setDoc(doc(c.firestore(),`profiles/${uid}`),{displayName:uid,photoUrl:'',bio:'',createdAt:new Date(),updatedAt:new Date()})); }
async function acceptedConversation() {
  await seedProfile('alice'); await seedProfile('bob');
  const a=env.authenticatedContext('alice').firestore(), b=env.authenticatedContext('bob').firestore();
  const r=await addDoc(collection(a,'chatRequests'),{senderUid:'alice',recipientUid:'bob',status:'pending',createdAt:serverTimestamp(),updatedAt:serverTimestamp()});
  await assertSucceeds(updateDoc(doc(b,'chatRequests',r.id),{status:'accepted',updatedAt:serverTimestamp()}));
  await assertSucceeds(setDoc(doc(a,`conversations/${r.id}`),{members:['alice','bob'],createdBy:'alice',requestId:r.id,createdAt:serverTimestamp()}));
  return r.id;
}

test('messaging: request acceptance gates conversation; participants read, append-only messages; outsiders blocked',async()=>{
 const id=await acceptedConversation(), a=env.authenticatedContext('alice').firestore(),b=env.authenticatedContext('bob').firestore(),x=env.authenticatedContext('mallory').firestore();
 const msg=await assertSucceeds(addDoc(collection(a,`conversations/${id}/messages`),{senderUid:'alice',text:'Hi',createdAt:serverTimestamp()}));
 await assertSucceeds(getDoc(doc(b,`conversations/${id}/messages/${msg.id}`)));
 await assertFails(getDoc(doc(x,`conversations/${id}`)));
 await assertFails(addDoc(collection(x,`conversations/${id}/messages`),{senderUid:'mallory',text:'intrude',createdAt:serverTimestamp()}));
 await assertFails(addDoc(collection(a,`conversations/${id}/messages`),{senderUid:'bob',text:'spoof',createdAt:serverTimestamp()}));
 await assertFails(addDoc(collection(a,`conversations/${id}/messages`),{senderUid:'alice',text:'x'.repeat(2001),createdAt:serverTimestamp()}));
 await assertFails(updateDoc(doc(a,`conversations/${id}/messages/${msg.id}`),{text:'edited'}));
 await assertFails(deleteDoc(doc(a,`conversations/${id}/messages/${msg.id}`)));
 await assertFails(getDocs(collection(b,`conversations/${id}/messages`)));
 await assertSucceeds(getDocs(query(collection(b,`conversations/${id}/messages`),limit(100))));
});

test('messaging: rejects unauthenticated requests, unauthorized status change and private profile/request fields',async()=>{
 const signed=env.authenticatedContext('a').firestore(), anon=env.unauthenticatedContext().firestore();
 await seedProfile('b');
 await assertFails(addDoc(collection(anon,'chatRequests'),{senderUid:'a',recipientUid:'b',status:'pending',createdAt:serverTimestamp(),updatedAt:serverTimestamp()}));
 const r=await addDoc(collection(signed,'chatRequests'),{senderUid:'a',recipientUid:'b',status:'pending',createdAt:serverTimestamp(),updatedAt:serverTimestamp()});
 await assertFails(updateDoc(doc(env.authenticatedContext('b').firestore(),`chatRequests/${r.id}`),{senderUid:'b',status:'accepted',updatedAt:serverTimestamp()}));
 await assertFails(setDoc(doc(signed,'profiles/a'),{...profile('A'),email:'private@example.test'}));
 await assertFails(addDoc(collection(signed,'chatRequests'),{senderUid:'a',recipientUid:'b',status:'pending',createdAt:serverTimestamp(),updatedAt:serverTimestamp(),email:'private@example.test'}));
});

async function createPost(db,uid,id,body='Public timeline') { const batch=writeBatch(db); batch.set(doc(db,`timelinePosts/${id}`),{body,createdAt:serverTimestamp()}); batch.set(doc(db,`timelinePostOwners/${id}`),{ownerUid:uid,createdAt:serverTimestamp()}); await batch.commit(); }
test('timeline: atomic post/owner pair, bounded public reads, private owner record, author-only paired deletion',async()=>{
 const a=env.authenticatedContext('alice').firestore(),b=env.authenticatedContext('bob').firestore();
 await assertSucceeds(createPost(a,'alice','p1'));
 await assertSucceeds(getDoc(doc(b,'timelinePosts/p1')));
 await assertSucceeds(getDocs(query(collection(b,'timelinePosts'),limit(50))));
 await assertFails(getDocs(collection(b,'timelinePosts')));
 await assertFails(getDoc(doc(b,'timelinePostOwners/p1')));
 await assertFails(deleteDoc(doc(b,'timelinePosts/p1')));
 const del=writeBatch(a); del.delete(doc(a,'timelinePosts/p1')); del.delete(doc(a,'timelinePostOwners/p1')); await assertSucceeds(del.commit());
});
test('timeline: rejects incomplete/forged/oversize/private writes, anonymous reads and edits',async()=>{
 const a=env.authenticatedContext('alice').firestore(),anon=env.unauthenticatedContext().firestore();
 await assertFails(getDocs(query(collection(anon,'timelinePosts'),limit(10))));
 await assertFails(setDoc(doc(a,'timelinePosts/orphan'),{body:'orphan',createdAt:serverTimestamp()}));
 await assertFails(createPost(a,'alice','forged','x'.repeat(501)));
 const b=writeBatch(a); b.set(doc(a,'timelinePosts/bad'),{body:'hello',createdAt:serverTimestamp()}); b.set(doc(a,'timelinePostOwners/bad'),{ownerUid:'mallory',createdAt:serverTimestamp()}); await assertFails(b.commit());
 await assertSucceeds(createPost(a,'alice','ok'));
 await assertFails(updateDoc(doc(a,'timelinePosts/ok'),{body:'changed'}));
});


test('legacy profiles with private fields and profile enumeration remain blocked',async()=>{
 const a=env.authenticatedContext('alice').firestore(), reader=env.authenticatedContext('reader').firestore();
 await seedProfile('alice');
 await env.withSecurityRulesDisabled(async c=>setDoc(doc(c.firestore(),'profiles/legacy'),{displayName:'Legacy',photoUrl:'',bio:'',createdAt:new Date(),updatedAt:new Date(),email:'sensitive@example.test'}));
 await assertSucceeds(getDoc(doc(reader,'profiles/alice')));
 await assertFails(getDoc(doc(reader,'profiles/legacy')));
 await assertFails(getDocs(query(collection(reader,'profiles'),limit(10))));
});
