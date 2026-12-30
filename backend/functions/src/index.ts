import { initializeApp } from "firebase-admin/app";
import { FieldValue, Firestore, getFirestore, Transaction } from "firebase-admin/firestore";
import { onCall, onRequest, HttpsError, CallableRequest } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { getMessaging } from "firebase-admin/messaging";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { onDocumentCreated, onDocumentUpdated, onDocumentWritten } from "firebase-functions/v2/firestore";
import { getStorage } from "firebase-admin/storage";
import { getAuth } from "firebase-admin/auth";
import { v2 } from "@google-cloud/translate";
import sharp from "sharp";
import { GoogleAuth } from "google-auth-library";
import { randomUUID } from "crypto";
import * as rules from "./rules";
import { R, DAY } from "./rules";

initializeApp();
const db: Firestore = getFirestore();
const REGION = "europe-west1";
const opts = { region: REGION };

const uidOf = (req: CallableRequest): string => {
  if (!req.auth) throw new HttpsError("unauthenticated", "Sign in first");
  return req.auth.uid;
};
const str = (v: unknown, name: string, max = 200): string => {
  if (typeof v !== "string" || v.length === 0 || v.length > max) throw new HttpsError("invalid-argument", `Invalid ${name}`);
  return v;
};
const requireModerator = (req: CallableRequest) => {
  if (!req.auth?.token.moderator) throw new HttpsError("permission-denied", "Moderators only");
};

type Stats = { rating: number; ratedBattles: number; flagged: boolean; votesCast: number; showdownsStarted: number; points: number; followerCount: number; followingCount: number };
const defaultStats = (): Stats => ({ rating: R.START_RATING, ratedBattles: 0, flagged: false, votesCast: 0, showdownsStarted: 0, points: 0, followerCount: 0, followingCount: 0 });

async function related(a: string, b: string, tx?: Transaction): Promise<boolean> {
  const refs = [`follows/${a}_${b}`, `follows/${b}_${a}`, `blocks/${a}_${b}`, `blocks/${b}_${a}`].map((p) => db.doc(p));
  const snaps = tx ? await tx.getAll(...refs) : await db.getAll(...refs);
  return snaps.some((s) => s.exists);
}

/* ---------- Translation ---------- */

const translator = new v2.Translate();
export const translateText = onCall(opts, async (req) => {
  uidOf(req);
  const text = str(req.data?.text, "text", 1000);
  const target = str(req.data?.target, "target", 8);
  try {
    const [out, meta] = await translator.translate(text, target);
    const src = (meta as any)?.data?.translations?.[0]?.detectedSourceLanguage ?? "";
    return { text: out, source: src };
  } catch (e) {
    console.error("translate failed", e);
    throw new HttpsError("unavailable", "Translation unavailable");
  }
});

/* ---------- Profile ---------- */

const TERMS_VERSION = "2026-12";

export const createProfile = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const handle = str(req.data?.handle, "handle", 20).toLowerCase();
  const displayName = str(req.data?.displayName, "displayName", 40);
  if (!/^[a-z0-9_.]{3,20}$/.test(handle)) throw new HttpsError("invalid-argument", "Handle must be 3-20 letters, digits, _ or .");
  if (req.data?.confirmedAge16 !== true) throw new HttpsError("failed-precondition", `DRIP is for ${R.MIN_AGE}+`);
  const bio = typeof req.data?.bio === "string" ? req.data.bio.slice(0, 160) : "";
  const interests = Array.isArray(req.data?.interests) ? req.data.interests.filter((x: unknown) => typeof x === "string").slice(0, 8) : [];

  await db.runTransaction(async (tx) => {
    const userRef = db.doc(`users/${uid}`);
    const handleRef = db.doc(`handles/${handle}`);
    const [u, h] = await Promise.all([tx.get(userRef), tx.get(handleRef)]);
    if (u.exists) throw new HttpsError("already-exists", "Profile already exists");
    if (h.exists) throw new HttpsError("already-exists", "Handle taken");
    tx.set(handleRef, { uid });
    tx.set(userRef, { handle, displayName, bio, interests, city: "Porto", joinedAt: Date.now(), consent: { termsVersion: TERMS_VERSION, minAge: R.MIN_AGE, acceptedAt: Date.now() } });
    tx.set(db.doc(`userStats/${uid}`), defaultStats());
  });
  return { ok: true };
});

/* ---------- Account deletion ---------- */

export const deleteAccount = onCall({ ...opts, timeoutSeconds: 300 }, async (req) => {
  const uid = uidOf(req);
  const byField = async (col: string, field: string) => {
    const snap = await db.collection(col).where(field, "==", uid).get();
    await Promise.all(snap.docs.map((d) => db.recursiveDelete(d.ref)));
  };
  try {
    await Promise.all([
      byField("outfits", "authorId"),
      byField("stories", "authorId"),
      byField("follows", "followerId"),
      byField("follows", "followedId"),
      byField("blocks", "blockerId"),
      byField("reports", "reporterId"),
      byField("handles", "uid"),
      byField("pointEvents", "userId"),
    ]);
    await Promise.all([
      db.recursiveDelete(db.doc(`users/${uid}`)),
      db.doc(`userStats/${uid}`).delete(),
      db.doc(`presence/${uid}`).delete(),
    ]);
    const bucket = getStorage().bucket();
    for (const prefix of [`users/${uid}/`, `outfits/${uid}/`, `stickers/${uid}/`]) {
      await bucket.deleteFiles({ prefix, force: true });
    }
    await getAuth().deleteUser(uid);
  } catch (e) {
    console.error("deleteAccount failed", e);
    throw new HttpsError("internal", "Could not delete the account");
  }
  return { ok: true };
});

/* ---------- Points / rating ---------- */

async function award(userId: string, points: number, reason: string, now: number) {
  const dayStart = Math.floor(now / DAY) * DAY;
  const snap = await db.collection("pointEvents").where("userId", "==", userId).where("at", ">=", dayStart).get();
  const used = snap.docs.reduce((n, d) => n + (d.get("points") as number), 0);
  const granted = rules.grantedPoints(points, used);
  if (granted <= 0) return;
  await db.collection("pointEvents").add({ userId, points: granted, reason, at: now });
  await db.doc(`userStats/${userId}`).set({ points: FieldValue.increment(granted) }, { merge: true });
}

async function rate(a: string, b: string, scoreA: number) {
  const [sa, sb] = await Promise.all([db.doc(`userStats/${a}`).get(), db.doc(`userStats/${b}`).get()]);
  const ra = (sa.get("rating") as number) ?? R.START_RATING;
  const rb = (sb.get("rating") as number) ?? R.START_RATING;
  await db.doc(`userStats/${a}`).set({ rating: ra + rules.eloDelta(ra, rb, scoreA), ratedBattles: FieldValue.increment(1) }, { merge: true });
  await db.doc(`userStats/${b}`).set({ rating: rb + rules.eloDelta(rb, ra, 1 - scoreA), ratedBattles: FieldValue.increment(1) }, { merge: true });
}

/* ---------- Showdowns ---------- */

export const startBattle = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const outfitId = str(req.data?.outfitId, "outfitId");
  const now = Date.now();
  const outfit = await db.doc(`outfits/${outfitId}`).get();
  if (!outfit.exists || outfit.get("authorId") !== uid || outfit.get("hidden") === true)
    throw new HttpsError("failed-precondition", "Outfit not available");

  const asB = await db.collection("battles").where("outfitBId", "==", outfitId).limit(1).get();
  if (!asB.empty) throw new HttpsError("already-exists", "This outfit already had a showdown");
  const battleRef = db.doc(`battles/${outfitId}`); // one showdown per outfit
  await db.runTransaction(async (tx) => {
    const statsRef = db.doc(`userStats/${uid}`);
    const [existing, stats, recent] = await Promise.all([
      tx.get(battleRef),
      tx.get(statsRef),
      tx.get(db.collection("battles").where("creatorId", "==", uid).where("createdAt", ">=", now - DAY)),
    ]);
    if (existing.exists) throw new HttpsError("already-exists", "This outfit already had a showdown");
    const s = { ...defaultStats(), ...(stats.data() ?? {}) } as Stats;
    if (recent.size >= R.MAX_BATTLES_PER_DAY) throw new HttpsError("resource-exhausted", "Daily showdown limit reached");
    tx.set(battleRef, {
      creatorId: uid, outfitAId: outfitId, outfitBId: null, participants: [uid],
      sameCategory: req.data?.sameCategory === true, category: (outfit.get("category") as string) ?? null,
      status: "WAITING", createdAt: now, matchedAt: null, endsAt: null, extended: false,
      winnerOutfitId: null, draw: false, votesA: null, votesB: null,
    });
    tx.set(statsRef, { showdownsStarted: FieldValue.increment(1) }, { merge: true });
    tx.update(db.doc(`outfits/${outfitId}`), { photoLocked: true });
  });
  await settle(Date.now());
  return { battleId: outfitId };
});

/* ---------- Direct duels ---------- */

const DUEL_TTL = 48 * 3600 * 1000;
const MAX_DUELS_PER_DAY = 5;

// An outfit stays locked only while it is in a showdown or has a pending duel request.
async function releaseLockIfFree(outfitId: string): Promise<void> {
  if (await outfitInBattle(outfitId)) return;
  const [asFrom, asTo] = await Promise.all([
    db.collection("duelRequests").where("fromOutfitId", "==", outfitId).where("status", "==", "PENDING").limit(1).get(),
    db.collection("duelRequests").where("toOutfitId", "==", outfitId).where("status", "==", "PENDING").limit(1).get(),
  ]);
  if (!asFrom.empty || !asTo.empty) return;
  await db.doc(`outfits/${outfitId}`).update({ photoLocked: false }).catch(() => undefined);
}

async function outfitInBattle(outfitId: string): Promise<boolean> {
  const [a, b] = await Promise.all([
    db.doc(`battles/${outfitId}`).get(),
    db.collection("battles").where("outfitBId", "==", outfitId).limit(1).get(),
  ]);
  return a.exists || !b.empty;
}

export const recordProfileView = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const target = str(req.data?.userId, "userId");
  if (target === uid) return { ok: true };
  const ref = db.doc(`users/${target}/profileViews/${uid}`);
  const prev = await ref.get();
  const now = Date.now();
  const fresh = !prev.exists || now - (prev.get("at") as number) > 6 * 3600 * 1000;
  if (!fresh) return { ok: true };
  await ref.set({ viewerId: uid, at: now });
  if (!prev.exists) await db.doc(`userStats/${target}`).set({ profileViewCount: FieldValue.increment(1) }, { merge: true });
  return { ok: true };
});

export const sendDuel = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const fromOutfitId = str(req.data?.fromOutfitId, "fromOutfitId");
  const toOutfitId = str(req.data?.toOutfitId, "toOutfitId");
  const now = Date.now();
  const [mine, theirs] = await Promise.all([db.doc(`outfits/${fromOutfitId}`).get(), db.doc(`outfits/${toOutfitId}`).get()]);
  if (!mine.exists || mine.get("authorId") !== uid || mine.get("hidden") === true)
    throw new HttpsError("failed-precondition", "Your outfit is not available");
  const toId = theirs.get("authorId") as string | undefined;
  if (!theirs.exists || !toId || toId === uid || theirs.get("hidden") === true)
    throw new HttpsError("failed-precondition", "That outfit is not available");
  const blocks = await db.getAll(db.doc(`blocks/${uid}_${toId}`), db.doc(`blocks/${toId}_${uid}`));
  if (blocks.some((b) => b.exists)) throw new HttpsError("permission-denied", "You can't challenge this user");
  if (await outfitInBattle(fromOutfitId) || await outfitInBattle(toOutfitId))
    throw new HttpsError("already-exists", "An outfit already had a showdown");
  const [pending, recent] = await Promise.all([
    db.collection("duelRequests").where("fromId", "==", uid).where("toId", "==", toId).where("status", "==", "PENDING").limit(1).get(),
    db.collection("duelRequests").where("fromId", "==", uid).where("createdAt", ">=", now - DAY).get(),
  ]);
  if (!pending.empty) throw new HttpsError("already-exists", "You already have a pending duel with this user");
  if (recent.size >= MAX_DUELS_PER_DAY) throw new HttpsError("resource-exhausted", "Daily duel limit reached");
  const ref = db.collection("duelRequests").doc();
  await ref.set({
    fromId: uid, toId, fromOutfitId, toOutfitId, participants: [uid, toId],
    status: "PENDING", createdAt: now, expiresAt: now + DUEL_TTL,
  });
  await Promise.all([mine.ref.update({ photoLocked: true }), theirs.ref.update({ photoLocked: true })]);
  await notify(toId, uid, `duel_${ref.id}`, { type: "DUEL", outfitId: toOutfitId });
  return { requestId: ref.id };
});

export const respondDuel = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const requestId = str(req.data?.requestId, "requestId");
  const accept = req.data?.accept === true;
  const now = Date.now();
  const ref = db.doc(`duelRequests/${requestId}`);
  const fromId = await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists || snap.get("toId") !== uid) throw new HttpsError("permission-denied", "Not your request");
    if (snap.get("status") !== "PENDING") throw new HttpsError("failed-precondition", "Request already handled");
    const from = snap.get("fromId") as string;
    if (now > (snap.get("expiresAt") as number)) return "EXPIRED:" + from;
    if (!accept) { tx.update(ref, { status: "DECLINED" }); return from; }
    const a = snap.get("fromOutfitId") as string;
    const b = snap.get("toOutfitId") as string;
    const battleRef = db.doc(`battles/${a}`);
    const [ba, bb, oa, ob] = await Promise.all([
      tx.get(battleRef),
      tx.get(db.collection("battles").where("outfitBId", "in", [a, b]).limit(1)),
      tx.get(db.doc(`outfits/${a}`)),
      tx.get(db.doc(`outfits/${b}`)),
    ]);
    const bAsA = await tx.get(db.doc(`battles/${b}`));
    if (ba.exists || bAsA.exists || !bb.empty) throw new HttpsError("already-exists", "An outfit already had a showdown");
    if (!oa.exists || !ob.exists || oa.get("hidden") === true || ob.get("hidden") === true)
      throw new HttpsError("failed-precondition", "An outfit is no longer available");
    tx.set(battleRef, {
      creatorId: from, outfitAId: a, outfitBId: b, participants: [from, uid],
      status: "VOTING", createdAt: now, matchedAt: now, endsAt: now + R.VOTING_WINDOW, extended: false,
      winnerOutfitId: null, draw: false, votesA: null, votesB: null, direct: true,
    });
    tx.update(ref, { status: "ACCEPTED" });
    tx.update(oa.ref, { photoLocked: true });
    tx.update(ob.ref, { photoLocked: true });
    return from;
  });
  const reqSnap = await ref.get();
  const outfitIds = [reqSnap.get("fromOutfitId"), reqSnap.get("toOutfitId")] as string[];
  if (fromId.startsWith("EXPIRED:")) {
    await ref.update({ status: "EXPIRED" });
    await Promise.all(outfitIds.map(releaseLockIfFree));
    throw new HttpsError("deadline-exceeded", "This request expired");
  }
  if (!accept) await Promise.all(outfitIds.map(releaseLockIfFree));
  await notify(fromId, uid, `duelr_${requestId}`, { type: accept ? "DUEL_ACCEPTED" : "DUEL_DECLINED" });
  return { ok: true };
});

export const castVote = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const battleId = str(req.data?.battleId, "battleId");
  const outfitId = str(req.data?.outfitId, "outfitId");
  const now = Date.now();
  await db.runTransaction(async (tx) => {
    const battleRef = db.doc(`battles/${battleId}`);
    const voteRef = battleRef.collection("votes").doc(uid);
    const [battle, vote, user, stats] = await Promise.all([
      tx.get(battleRef), tx.get(voteRef), tx.get(db.doc(`users/${uid}`)), tx.get(db.doc(`userStats/${uid}`)),
    ]);
    if (!battle.exists || !user.exists) throw new HttpsError("not-found", "Not found");
    if (outfitId !== battle.get("outfitAId") && outfitId !== battle.get("outfitBId")) throw new HttpsError("invalid-argument", "Invalid outfit");
    const participants: string[] = battle.get("participants");
    const rel = (await Promise.all(participants.filter((p) => p !== uid).map((p) => related(uid, p, tx)))).some(Boolean);
    const blocker = rules.voteBlocker({
      userId: uid, now, status: battle.get("status"), endsAt: battle.get("endsAt"), participants,
      alreadyVoted: vote.exists, flagged: stats.get("flagged") === true, joinedAt: user.get("joinedAt"), related: rel,
    });
    if (blocker) throw new HttpsError("failed-precondition", blocker);
    tx.set(voteRef, { voterId: uid, outfitId, at: now });
    tx.set(battleRef, { voteCount: FieldValue.increment(1) }, { merge: true });
    tx.set(db.doc(`userStats/${uid}`), { votesCast: FieldValue.increment(1) }, { merge: true });
  });
  await notifyBattleVote(battleId).catch((e) => console.error("battle vote notify failed", e));
  return { ok: true };
});

async function recentlyInteracted(a: string, b: string, now: number): Promise<boolean> {
  const since = now - R.INTERACTION_WINDOW;
  for (const [owner, commenter] of [[a, b], [b, a]]) {
    const q = await db.collectionGroup("comments")
      .where("outfitAuthorId", "==", owner).where("authorId", "==", commenter).where("at", ">", since).limit(1).get();
    if (!q.empty) return true;
  }
  return false;
}

async function battledRecently(a: string, b: string, now: number, ignore: Set<string>): Promise<boolean> {
  const q = await db.collection("battles").where("participants", "array-contains", a).where("createdAt", ">", now - R.REMATCH_COOLDOWN).get();
  return q.docs.some((d) => !ignore.has(d.id) && d.get("status") !== "VOID" && d.get("outfitBId") && (d.get("participants") as string[]).includes(b));
}

async function applyClosed(id: string, battle: FirebaseFirestore.DocumentData, out: Extract<rules.CloseOutcome, { kind: "closed" }>, now: number) {
  const [oa, ob] = await Promise.all([db.doc(`outfits/${battle.outfitAId}`).get(), db.doc(`outfits/${battle.outfitBId}`).get()]);
  const userA: string = oa.get("authorId");
  const userB: string = ob.get("authorId");
  const winnerOutfitId = out.winner === "A" ? battle.outfitAId : out.winner === "B" ? battle.outfitBId : null;
  await db.doc(`battles/${id}`).update({ status: "CLOSED", winnerOutfitId, draw: out.draw, votesA: out.votesA, votesB: out.votesB });
  if (out.draw) {
    await award(userA, R.DRAW_POINTS, "Showdown draw", now);
    await award(userB, R.DRAW_POINTS, "Showdown draw", now);
  } else {
    const [w, l] = out.winner === "A" ? [userA, userB] : [userB, userA];
    await award(w, R.WIN_POINTS, "Won a showdown", now);
    await award(l, R.LOSS_POINTS, "Played a showdown", now);
  }
  await rate(userA, userB, out.draw ? 0.5 : out.winner === "A" ? 1 : 0);
}

async function closeBattle(id: string, now: number, skipReview = false) {
  const ref = db.doc(`battles/${id}`);
  const battle = (await ref.get()).data();
  if (!battle) return;
  const votesSnap = await ref.collection("votes").get();
  const votes = votesSnap.docs.map((d) => d.data() as rules.Vote);
  const stats = await Promise.all(votes.map((v) => db.doc(`userStats/${v.voterId}`).get()));
  const flagged = new Set(votes.filter((_, i) => stats[i].get("flagged") === true).map((v) => v.voterId));
  const out = rules.decideClose({ votes, flaggedVoters: flagged, outfitAId: battle.outfitAId, extended: battle.extended, matchedAt: battle.matchedAt ?? battle.createdAt, now, skipReview });
  if (out.kind === "extend") await ref.update({ extended: true, endsAt: out.endsAt });
  else if (out.kind === "void") await ref.update({ status: "VOID" });
  else if (out.kind === "review") await ref.update({ status: "UNDER_REVIEW" });
  else await applyClosed(id, battle, out, now);
}

/** Expires unmatched battles, matches waiting ones, and closes ended voting windows. */
export async function settle(now: number) {
  const waitingSnap = await db.collection("battles").where("status", "==", "WAITING").get();
  let waiting = waitingSnap.docs.map((d) => ({ id: d.id, ...(d.data() as any) }));
  for (const w of waiting.filter((b) => now - b.createdAt >= R.MAX_WAIT_FOR_MATCH)) {
    await db.doc(`battles/${w.id}`).update({ status: "VOID" });
  }
  waiting = waiting.filter((b) => now - b.createdAt < R.MAX_WAIT_FOR_MATCH).sort((a, b) => a.createdAt - b.createdAt || a.id.localeCompare(b.id));

  const ratingOf = new Map<string, number>();
  const rating = async (uid: string) => {
    if (!ratingOf.has(uid)) ratingOf.set(uid, ((await db.doc(`userStats/${uid}`).get()).get("rating") as number) ?? R.START_RATING);
    return ratingOf.get(uid)!;
  };

  const consumed = new Set<string>();
  for (const a of waiting) {
    if (consumed.has(a.id)) continue;
    let best: { b: any; diff: number } | null = null;
    for (const b of waiting) {
      if (b.id === a.id || consumed.has(b.id)) continue;
      const ctx: rules.MatchContext = {
        now,
        related: await related(a.creatorId, b.creatorId),
        recentlyInteracted: await recentlyInteracted(a.creatorId, b.creatorId, now),
        battledRecently: await battledRecently(a.creatorId, b.creatorId, now, new Set([a.id, b.id])),
      };
      const ra = await rating(a.creatorId);
      const rb = await rating(b.creatorId);
      const sideA = { userId: a.creatorId, rating: ra, createdAt: a.createdAt, category: a.category, sameCategory: a.sameCategory === true };
      const sideB = { userId: b.creatorId, rating: rb, createdAt: b.createdAt, category: b.category, sameCategory: b.sameCategory === true };
      if (!rules.canMatch(sideA, sideB, ctx)) continue;
      const diff = Math.abs(ra - rb);
      if (!best || diff < best.diff || (diff === best.diff && b.createdAt < best.b.createdAt)) best = { b, diff };
    }
    if (!best) continue;
    consumed.add(a.id);
    consumed.add(best.b.id);
    await db.runTransaction(async (tx) => {
      tx.update(db.doc(`battles/${a.id}`), {
        outfitBId: best!.b.outfitAId, participants: [a.creatorId, best!.b.creatorId],
        status: "VOTING", matchedAt: now, endsAt: now + R.VOTING_WINDOW,
      });
      tx.delete(db.doc(`battles/${best!.b.id}`));
    });
  }

  const ended = await db.collection("battles").where("status", "==", "VOTING").where("endsAt", "<=", now).get();
  for (const d of ended.docs) await closeBattle(d.id, now);
}

export const settleBattles = onSchedule({ ...opts, schedule: "every 5 minutes" }, async () => {
  await settle(Date.now());
});

// Expires stale duel requests and releases photo locks that nothing holds any more (also backfills old data).
export const releaseStaleLocks = onSchedule({ ...opts, schedule: "every 6 hours" }, async () => {
  const now = Date.now();
  const stale = await db.collection("duelRequests").where("status", "==", "PENDING").where("expiresAt", "<", now).get();
  for (const d of stale.docs) await d.ref.update({ status: "EXPIRED" });
  const locked = await db.collection("outfits").where("photoLocked", "==", true).get();
  for (const o of locked.docs) await releaseLockIfFree(o.id);
});

export const resolveBattleReview = onCall(opts, async (req) => {
  requireModerator(req);
  const battleId = str(req.data?.battleId, "battleId");
  const ref = db.doc(`battles/${battleId}`);
  const snap = await ref.get();
  if (snap.get("status") !== "UNDER_REVIEW") throw new HttpsError("failed-precondition", "Not under review");
  if (req.data?.approve === true) await closeBattle(battleId, Date.now(), true);
  else await ref.update({ status: "VOID" });
  return { ok: true };
});

/* ---------- Challenges ---------- */

export const castChallengeVote = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const challengeId = str(req.data?.challengeId, "challengeId");
  const winnerId = str(req.data?.winnerId, "winnerId");
  const loserId = str(req.data?.loserId, "loserId");
  const now = Date.now();
  await db.runTransaction(async (tx) => {
    const pair = [winnerId, loserId].sort().join("_");
    const pub = await tx.get(db.doc(`challenges/${challengeId}`));
    const priv = pub.exists ? null : await tx.get(db.doc(`privateChallenges/${challengeId}`));
    const challenge = pub.exists ? pub : priv!;
    const col = pub.exists ? "challenges" : "privateChallenges";
    if (priv?.exists && !((priv.get("members") as string[]) ?? []).includes(uid)) throw new HttpsError("permission-denied", "Not a member");
    const entries = pub.exists ? "outfits" : "privateEntries";
    const voteRef = db.doc(`${col}/${challengeId}/votes/${uid}_${pair}`);
    const [vote, user, stats, w, l, mine] = await Promise.all([
      tx.get(voteRef), tx.get(db.doc(`users/${uid}`)), tx.get(db.doc(`userStats/${uid}`)),
      tx.get(db.doc(`${entries}/${winnerId}`)), tx.get(db.doc(`${entries}/${loserId}`)),
      tx.get(db.collection(entries).where("challengeId", "==", challengeId).where("authorId", "==", uid).limit(1)),
    ]);
    if (!challenge.exists || !user.exists) throw new HttpsError("not-found", "Not found");
    const side = async (o: FirebaseFirestore.DocumentSnapshot) => {
      if (!o.exists) return null;
      const author: string = o.get("authorId");
      return { challengeId: (o.get("challengeId") as string) ?? null, hidden: o.get("hidden") === true, blockedForVoter: author === uid || (await related(uid, author, tx)) };
    };
    const blocker = rules.challengeVoteBlocker({
      now, closed: challenge.get("closed") === true || ((challenge.get("endsAt") as number | undefined) ?? Infinity) <= now, flagged: stats.get("flagged") === true, joinedAt: user.get("joinedAt"),
      winnerId, loserId, winner: await side(w), loser: await side(l), challengeId, alreadyJudged: vote.exists, voterEntered: !mine.empty,
    });
    if (blocker) throw new HttpsError("failed-precondition", blocker);
    tx.set(voteRef, { voterId: uid, winnerId, loserId, at: now });
    const es = (id: string) => db.doc(`${col}/${challengeId}/entryStats/${id}`);
    tx.set(es(winnerId), { wins: FieldValue.increment(1), appearances: FieldValue.increment(1) }, { merge: true });
    tx.set(es(loserId), { appearances: FieldValue.increment(1) }, { merge: true });
    tx.set(db.doc(`userStats/${uid}`), { votesCast: FieldValue.increment(1) }, { merge: true });
  });
  return { ok: true };
});

const toMs = (v: unknown): number =>
  typeof v === "number" ? v : (v as { toMillis?: () => number })?.toMillis?.() ?? 0;

// Private challenges live in privateChallenges and are mirrored to each member's users/{uid}/privateChallenges.
async function closePrivate(id: string, c: FirebaseFirestore.DocumentSnapshot, patch: Record<string, unknown>) {
  await c.ref.update(patch);
  for (const m of (c.get("members") as string[]) ?? []) await db.doc(`users/${m}/privateChallenges/${id}`).set(patch, { merge: true });
}

async function settleChallenge(id: string, now: number, col = "challenges"): Promise<boolean> {
  const ref = db.doc(`${col}/${id}`);
  const c = await ref.get();
  if (!c.exists || c.get("closed") === true) return false;
  const isPrivate = col === "privateChallenges";
  const finish = (patch: Record<string, unknown>) => (isPrivate ? closePrivate(id, c, patch) : ref.update(patch));
  const [entries, votes] = await Promise.all([
    db.collection(isPrivate ? "privateEntries" : "outfits").where("challengeId", "==", id).where("hidden", "==", false).get(),
    ref.collection("votes").get(),
  ]);
  // Too few entries to rank: close without paying points.
  if (entries.size < R.MIN_CHALLENGE_ENTRIES) {
    await finish({ closed: true, podium: [], void: true });
    return true;
  }
  const ranked = rules.standings(
    entries.docs.map((d) => ({ id: d.id, createdAt: toMs(d.get("createdAt")) })),
    votes.docs.map((d) => d.data() as rules.CVote),
  );
  const authors = new Map(entries.docs.map((d) => [d.id, d.get("authorId") as string]));
  // Private challenges are friendly: no points, so they can't be farmed.
  if (!isPrivate) for (const [i, s] of ranked.entries()) {
    const pts = i < R.PODIUM_POINTS.length ? R.PODIUM_POINTS[i] : R.CHALLENGE_ENTRY_POINTS;
    await award(authors.get(s.outfitId)!, pts, i < R.PODIUM_POINTS.length ? "Challenge podium" : "Challenge entry", now);
  }
  await finish({ closed: true, podium: ranked.slice(0, 3).map((s) => s.outfitId) });
  return true;
}

// Every challenge runs for 24 hours; the clock starts the first time we see it without an endsAt.
export const settleChallenges = onSchedule({ ...opts, schedule: "every 15 minutes" }, async () => {
  const now = Date.now();
  const open = await db.collection("challenges").where("closed", "==", false).get();
  for (const d of open.docs) {
    const endsAt = d.get("endsAt") as number | undefined;
    if (!endsAt) await d.ref.update({ endsAt: now + R.CHALLENGE_WINDOW });
    else if (endsAt <= now) await settleChallenge(d.id, now);
  }
  const priv = await db.collection("privateChallenges").where("closed", "==", false).get();
  for (const d of priv.docs) {
    const endsAt = d.get("endsAt") as number | undefined;
    if (endsAt && endsAt <= now) await settleChallenge(d.id, now, "privateChallenges");
  }
});

/* ---------- Private challenges: join by code ---------- */

const CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const MAX_PRIVATE_MEMBERS = 50;
const MAX_OPEN_PRIVATE = 3;

const newCode = () => Array.from({ length: 6 }, () => CODE_ALPHABET[Math.floor(Math.random() * CODE_ALPHABET.length)]).join("");

export const createPrivateChallenge = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const title = str(req.data?.title, "title").trim();
  const description = String(req.data?.description ?? "").trim();
  const rulesText = String(req.data?.rules ?? "").trim();
  if (title.length < 1 || title.length > 60 || description.length > 200 || rulesText.length > 200) throw new HttpsError("invalid-argument", "Invalid challenge text");
  const mine = await db.collection("privateChallenges").where("ownerId", "==", uid).where("closed", "==", false).get();
  if (mine.size >= MAX_OPEN_PRIVATE) throw new HttpsError("failed-precondition", "Too many open private challenges");
  let code = newCode();
  while (!(await db.collection("privateChallenges").where("code", "==", code).where("closed", "==", false).limit(1).get()).empty) code = newCode();
  const now = Date.now();
  const doc = { title, description, rules: rulesText, category: null, sponsor: null, constraint: "OPEN", closed: false, createdAt: now, endsAt: now + R.CHALLENGE_WINDOW, ownerId: uid, code, members: [uid] };
  const ref = await db.collection("privateChallenges").add(doc);
  const { members, ...mirror } = doc;
  await db.doc(`users/${uid}/privateChallenges/${ref.id}`).set({ ...mirror, memberCount: members.length, memberIds: members });
  const raw: unknown[] = Array.isArray(req.data?.invitees) ? req.data.invitees : [];
  const wanted = [...new Set(raw.filter((x): x is string => typeof x === "string" && x !== uid))].slice(0, MAX_PRIVATE_MEMBERS - 1);
  if (wanted.length) {
    const snaps = await db.getAll(...wanted.map((i) => db.doc(`users/${i}`)));
    const invited = snaps.filter((s) => s.exists).map((s) => s.id);
    if (invited.length) {
      const all = [uid, ...invited];
      await ref.update({ members: all });
      const { code: _c, ...pub } = doc as any;
      const { members: _m, ...pubMirror } = pub;
      await Promise.all(invited.map((i) => db.doc(`users/${i}/privateChallenges/${ref.id}`).set({ ...pubMirror, memberCount: all.length, memberIds: all })));
      await syncMembers(ref.id, all);
      await Promise.all(invited.map((i) => notify(i, uid, `pinv_${ref.id}`, { type: "PRIVATE_INVITE", challengeId: ref.id, text: title })));
    }
  }
  return { id: ref.id, code };
});

export const joinPrivateChallenge = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const code = str(req.data?.code, "code").trim().toUpperCase();
  const found = await db.collection("privateChallenges").where("code", "==", code).where("closed", "==", false).limit(1).get();
  if (found.empty) throw new HttpsError("not-found", "Challenge not found");
  const ref = found.docs[0].ref;
  const mirror = await db.runTransaction(async (tx) => {
    const c = await tx.get(ref);
    const members = (c.get("members") as string[]) ?? [];
    if (!members.includes(uid)) {
      if (members.length >= MAX_PRIVATE_MEMBERS) throw new HttpsError("failed-precondition", "Challenge is full");
      tx.update(ref, { members: FieldValue.arrayUnion(uid) });
    }
    const { members: _m, code: _code, ...rest } = c.data()!;
    const all = members.includes(uid) ? members : [...members, uid];
    return { ...rest, memberCount: all.length, memberIds: all };
  });
  await db.doc(`users/${uid}/privateChallenges/${ref.id}`).set(mirror);
  await syncMembers(ref.id, mirror.memberIds);
  return { id: ref.id };
});

export const addPrivateMembers = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const id = str(req.data?.challengeId, "challengeId");
  const ref = db.doc(`privateChallenges/${id}`);
  const c = await ref.get();
  if (!c.exists) throw new HttpsError("not-found", "Challenge not found");
  if (c.get("ownerId") !== uid) throw new HttpsError("permission-denied", "Only the owner can add people");
  if (c.get("closed")) throw new HttpsError("failed-precondition", "Challenge is closed");
  const members = (c.get("members") as string[]) ?? [];
  const raw: unknown[] = Array.isArray(req.data?.invitees) ? req.data.invitees : [];
  const wanted = [...new Set(raw.filter((x): x is string => typeof x === "string" && !members.includes(x)))];
  if (!wanted.length) return {};
  if (members.length + wanted.length > MAX_PRIVATE_MEMBERS) throw new HttpsError("failed-precondition", "Challenge is full");
  const snaps = await db.getAll(...wanted.map((i) => db.doc(`users/${i}`)));
  const invited = snaps.filter((s) => s.exists).map((s) => s.id);
  if (!invited.length) return {};
  const all = [...members, ...invited];
  await ref.update({ members: all });
  const { members: _m, code: _c, ...pub } = c.data()!;
  await Promise.all(invited.map((i) => db.doc(`users/${i}/privateChallenges/${id}`).set({ ...pub, memberCount: all.length, memberIds: all })));
  await syncMembers(id, all);
  await Promise.all(invited.map((i) => notify(i, uid, `pinv_${id}`, { type: "PRIVATE_INVITE", challengeId: id, text: String(c.get("title") ?? "") })));
  return {};
});

// Keeps every member's mirror in step with the canonical member list.
async function syncMembers(id: string, members: string[]) {
  for (const m of members) await db.doc(`users/${m}/privateChallenges/${id}`).set({ memberIds: members, memberCount: members.length }, { merge: true });
}

export const leavePrivateChallenge = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const id = str(req.data?.challengeId, "challengeId");
  const ref = db.doc(`privateChallenges/${id}`);
  const left = await db.runTransaction(async (tx) => {
    const c = await tx.get(ref);
    if (!c.exists) throw new HttpsError("not-found", "Challenge not found");
    if (c.get("ownerId") === uid) throw new HttpsError("failed-precondition", "Owner cannot leave");
    const members = ((c.get("members") as string[]) ?? []).filter((m) => m !== uid);
    tx.update(ref, { members });
    return members;
  });
  await db.doc(`users/${uid}/privateChallenges/${id}`).delete();
  await db.doc(`privateEntries/c_${id}_${uid}`).delete();
  await getStorage().bucket().file(`privateEntries/${id}/c_${id}_${uid}`).delete({ ignoreNotFound: true }).catch(() => undefined);
  await syncMembers(id, left);
  return {};
});

export const removePrivateMember = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const id = str(req.data?.challengeId, "challengeId");
  const target = str(req.data?.userId, "userId");
  const ref = db.doc(`privateChallenges/${id}`);
  const left = await db.runTransaction(async (tx) => {
    const c = await tx.get(ref);
    if (!c.exists) throw new HttpsError("not-found", "Challenge not found");
    if (c.get("ownerId") !== uid) throw new HttpsError("permission-denied", "Only the owner can remove people");
    if (target === uid) throw new HttpsError("failed-precondition", "Owner cannot be removed");
    const members = ((c.get("members") as string[]) ?? []).filter((m) => m !== target);
    tx.update(ref, { members });
    return members;
  });
  await db.doc(`users/${target}/privateChallenges/${id}`).delete();
  await db.doc(`privateEntries/c_${id}_${target}`).delete();
  await getStorage().bucket().file(`privateEntries/${id}/c_${id}_${target}`).delete({ ignoreNotFound: true }).catch(() => undefined);
  await syncMembers(id, left);
  return {};
});

export const deletePrivateChallenge = onCall(opts, async (req) => {
  const uid = uidOf(req);
  const id = str(req.data?.challengeId, "challengeId");
  const ref = db.doc(`privateChallenges/${id}`);
  const c = await ref.get();
  if (!c.exists) throw new HttpsError("not-found", "Challenge not found");
  if (c.get("ownerId") !== uid) throw new HttpsError("permission-denied", "Only the owner can delete");
  const members = (c.get("members") as string[]) ?? [];
  for (const col of ["privateEntries", "outfits"]) {
    const entries = await db.collection(col).where("challengeId", "==", id).get();
    for (const e of entries.docs) await e.ref.delete();
  }
  for (const m of members) await db.doc(`users/${m}/privateChallenges/${id}`).delete();
  await getStorage().bucket().deleteFiles({ prefix: `privateEntries/${id}/` }).catch(() => undefined);
  await db.recursiveDelete(ref);
  return {};
});

// Themes come from a curated rotation for now; a trend-sourcing step can feed this list later.
const THEMES: { title: string; description: string; rules: string; category: string; constraint: string }[] = [
  { title: "Sneaker Spotlight", description: "Build the fit around your best pair.", rules: "Shoes must be clearly visible.", category: "STREETWEAR", constraint: "OPEN" },
  { title: "Thrift Flip", description: "Second-hand only. Show what you found.", rules: "Every piece must be second-hand.", category: "CASUAL", constraint: "THRIFT" },
  { title: "Monochrome Day", description: "One colour family, head to toe.", rules: "Stick to a single colour family.", category: "MINIMALIST", constraint: "OPEN" },
  { title: "Sharp & Tailored", description: "Your best formal look.", rules: "Formal pieces only.", category: "FORMAL", constraint: "OPEN" },
  { title: "Budget Banger", description: "Great fit, small spend.", rules: "Keep the whole look on a budget.", category: "CASUAL", constraint: "BUDGET" },
  { title: "Layer Up", description: "Show off your layering skills.", rules: "At least three visible layers.", category: "STREETWEAR", constraint: "OPEN" },
];

// Keeps one themed challenge running at all times: when none is open, start the next theme in the rotation.
export const createDailyChallenge = onSchedule({ ...opts, schedule: "every 1 hours" }, async () => {
  const open = await db.collection("challenges").where("closed", "==", false).limit(1).get();
  if (!open.empty) return;
  const meta = db.doc("meta/challengeRotation");
  const next = await db.runTransaction(async (tx) => {
    const i = ((await tx.get(meta)).get("index") as number | undefined) ?? 0;
    tx.set(meta, { index: i + 1 });
    return THEMES[i % THEMES.length];
  });
  const now = Date.now();
  await db.collection("challenges").add({ ...next, sponsor: null, closed: false, createdAt: now, endsAt: now + R.CHALLENGE_WINDOW });
});

/* ---------- Reports ---------- */

export const onReportCreated = onDocumentCreated({ document: "reports/{id}", region: REGION }, async (event) => {
  const outfitId = event.data?.get("outfitId") as string | undefined;
  if (!outfitId || outfitId.startsWith("u_") || outfitId.startsWith("c_")) return;
  const open = await db.collection("reports").where("outfitId", "==", outfitId).where("status", "==", "OPEN").get();
  const reporters = new Set(open.docs.map((d) => d.get("reporterId")));
  if (reporters.size >= R.REPORTS_TO_AUTO_HIDE) await db.doc(`outfits/${outfitId}`).update({ hidden: true });
});

/* ---------- Duplicate-photo detection (perceptual dHash) ---------- */

async function dHash(buf: Buffer): Promise<string> {
  const px = await sharp(buf).rotate().grayscale().resize(9, 8, { fit: "fill" }).raw().toBuffer();
  let bits = "";
  for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) bits += px[y * 9 + x] > px[y * 9 + x + 1] ? "1" : "0";
  let hex = "";
  for (let i = 0; i < 64; i += 4) hex += parseInt(bits.slice(i, i + 4), 2).toString(16);
  return hex;
}
const hamming = (a: string, b: string): number => {
  let d = 0;
  for (let i = 0; i < a.length; i++) { let x = parseInt(a[i], 16) ^ parseInt(b[i], 16); while (x) { d += x & 1; x >>= 1; } }
  return d;
};

export const onOutfitPhotoHash = onDocumentCreated({ document: "outfits/{oid}", region: REGION, memory: "512MiB" }, async (event) => {
  const url = event.data?.get("photoUrl") as string | undefined;
  const authorId = event.data?.get("authorId") as string | undefined;
  if (!url || !authorId) return;
  try {
    const res = await fetch(url);
    if (!res.ok) return;
    const hash = await dHash(Buffer.from(await res.arrayBuffer()));
    const others = await db.collection("imageHashes").orderBy("at", "desc").limit(5000).get();
    const match = others.docs.find((d) => d.get("authorId") !== authorId && hamming(hash, d.get("hash") as string) <= 5);
    await db.doc(`imageHashes/${event.params.oid}`).set({ hash, authorId, at: Date.now() });
    if (match) {
      await db.doc(`outfits/${event.params.oid}`).update({ hidden: true, duplicateOf: match.id });
      await db.doc(`reports/${event.params.oid}_system`).set({
        reporterId: "system", outfitId: event.params.oid, reason: `Possible duplicate of ${match.id}`, status: "OPEN", createdAt: Date.now(),
      });
    }
  } catch (e) {
    console.error("photo hash failed", e);
  }
});

/* ---------- Follow counters (kept on userStats so follow edges stay private) ---------- */
export const onFollowWritten = onDocumentWritten({ document: "follows/{pair}", region: REGION }, async (event) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  if (!!before === !!after) return;
  const d = after ?? before!;
  const delta = after ? 1 : -1;
  const batch = db.batch();
  batch.set(db.doc(`userStats/${d.followerId}`), { followingCount: FieldValue.increment(delta) }, { merge: true });
  batch.set(db.doc(`userStats/${d.followedId}`), { followerCount: FieldValue.increment(delta) }, { merge: true });
  await batch.commit();
});

/* ---------- Notifications (users/{uid}/notifications, written only by these triggers) ---------- */

async function notify(to: string, actorId: string, id: string, data: Record<string, unknown>) {
  if (!to || to === actorId) return;
  // A fixed id per event means toggling a prop on and off never piles up duplicates.
  await db.doc(`users/${to}/notifications/${id}`).set({ actorId, at: Date.now(), read: false, ...data });
  await push(to, actorId, data).catch((e) => console.error("push failed", e));
}

// Votes stay anonymous: no voter id, no side, just the running total. One in-app row per battle keeps the inbox tidy.
// Pushes go to the first two participants only: the first few immediately, then at most one batched push per window.
const VOTE_PUSH_FREE = 5;
const VOTE_PUSH_WINDOW_MS = 15 * 60 * 1000;

async function notifyBattleVote(battleId: string) {
  const battleRef = db.doc(`battles/${battleId}`);
  const battle = await battleRef.get();
  const count = Number(battle.get("voteCount") ?? 0);
  const participants: string[] = battle.get("participants") ?? [];
  const state: Record<string, { at: number; count: number }> = battle.get("pushState") ?? {};
  const now = Date.now();
  const updates: Record<string, unknown> = {};
  await Promise.all(participants.map(async (p) => {
    await db.doc(`users/${p}/notifications/bvotes_${battleId}`).set({ actorId: "", at: now, read: false, type: "BATTLE_VOTE", text: String(count) });
    if (await db.doc(`users/${p}`).get().then((s) => s.get("muteBattleVotes") === true)) return;
    const last = state[p] ?? { at: 0, count: 0 };
    const fresh = count - last.count;
    if (count > VOTE_PUSH_FREE && now - last.at < VOTE_PUSH_WINDOW_MS) return;
    updates[`pushState.${p}`] = { at: now, count };
    const devices = await db.collection(`users/${p}/devices`).get();
    if (devices.empty) return;
    const body = fresh <= 1
      ? `Someone voted in your battle · ${count} vote${count === 1 ? "" : "s"}`
      : `${fresh} new votes in your battle · ${count} total`;
    await getMessaging().sendEachForMulticast({
      tokens: devices.docs.map((d) => d.id),
      notification: { title: "Drip", body },
      data: { type: "BATTLE_VOTE" },
      apns: { payload: { aps: { sound: "default" } } },
      android: { notification: { channelId: "drip_default" } },
    }).catch((e) => console.error("push failed", e));
  }));
  if (Object.keys(updates).length) await battleRef.update(updates);
}

async function push(to: string, actorId: string, data: Record<string, unknown>) {
  const devices = await db.collection(`users/${to}/devices`).get();
  if (devices.empty) return;
  const actor = await db.doc(`users/${actorId}`).get();
  const name = String(actor.get("displayName") ?? actor.get("handle") ?? "Someone");
  const body = data.type === "PROPS" ? `${name} gave props to your fit`
    : data.type === "COMMENT" ? `${name} commented: ${String(data.text ?? "")}`
    : data.type === "REPLY" ? `${name} replied: ${String(data.text ?? "")}`
    : data.type === "COMMENT_FLAME" ? `${name} flamed your comment`
    : data.type === "DUEL" ? `${name} challenged you to a duel`
    : data.type === "DUEL_ACCEPTED" ? `${name} accepted your duel`
    : data.type === "PRIVATE_INVITE" ? `${name} invited you to "${String(data.text ?? "")}"`
    : data.type === "DUEL_DECLINED" ? `${name} declined your duel`
    : `${name} started following you`;
  const tokens = devices.docs.map((d) => d.id);
  const res = await getMessaging().sendEachForMulticast({
    tokens,
    notification: { title: "Drip", body },
    data: { type: String(data.type) },
    apns: { payload: { aps: { sound: "default" } } },
    android: { notification: { channelId: "drip_default" } },
  });
  // Drop tokens FCM reports as dead so the list doesn't grow forever.
  await Promise.all(res.responses.map((r, i) =>
    !r.success && /registration-token-not-registered|invalid-argument/.test(r.error?.code ?? "")
      ? devices.docs[i].ref.delete() : null));
}

export const onPropsGiven = onDocumentCreated({ document: "outfits/{oid}/props/{uid}", region: REGION }, async (event) => {
  const { oid, uid } = event.params;
  const outfit = await db.doc(`outfits/${oid}`).get();
  await notify(outfit.get("authorId"), uid, `props_${oid}_${uid}`, { type: "PROPS", outfitId: oid });
});

export const onCommentAdded = onDocumentCreated({ document: "outfits/{oid}/comments/{cid}", region: REGION }, async (event) => {
  const { oid, cid } = event.params;
  const c = event.data?.data();
  if (!c) return;
  const text = String(c.text ?? "").slice(0, 120);
  let parentAuthor: string | undefined;
  if (typeof c.replyTo === "string" && c.replyTo) {
    parentAuthor = (await db.doc(`outfits/${oid}/comments/${c.replyTo}`).get()).get("authorId");
    if (parentAuthor) await notify(parentAuthor, c.authorId, `reply_${cid}`, { type: "REPLY", outfitId: oid, text });
  }
  // Don't double-notify an outfit owner who is also the parent comment's author.
  if (c.outfitAuthorId !== parentAuthor) await notify(c.outfitAuthorId, c.authorId, `comment_${cid}`, { type: "COMMENT", outfitId: oid, text });
});

export const onCommentFlamed = onDocumentUpdated({ document: "outfits/{oid}/comments/{cid}", region: REGION }, async (event) => {
  const { oid, cid } = event.params;
  const before = (event.data?.before.data()?.likes ?? {}) as Record<string, boolean>;
  const after = event.data?.after.data();
  if (!after) return;
  for (const [uid, v] of Object.entries((after.likes ?? {}) as Record<string, boolean>)) {
    if (v === true && before[uid] !== true) {
      await notify(String(after.authorId), uid, `cflame_${cid}_${uid}`, { type: "COMMENT_FLAME", outfitId: oid });
    }
  }
});

export const onFollowed = onDocumentCreated({ document: "follows/{pair}", region: REGION }, async (event) => {
  const f = event.data?.data();
  if (!f) return;
  await notify(f.followedId, f.followerId, `follow_${f.followerId}`, { type: "FOLLOW" });
});

export const expireStories = onSchedule({ ...opts, schedule: "every 60 minutes" }, async () => {
  const expired = await db.collection("stories").where("expiresAt", "<=", Date.now()).limit(200).get();
  for (const d of expired.docs) {
    const author = d.get("authorId") as string | undefined;
    await db.recursiveDelete(d.ref);
    if (author) {
      for (const name of [d.id, `${d.id}_t`]) {
        await getStorage().bucket().file(`stories/${author}/${name}`).delete({ ignoreNotFound: true }).catch(() => undefined);
      }
    }
  }
});

/* ---------- Direct messages ---------- */

/** [owner, conversationKey] pairs to update: both sides of a DM, or every member of a group. */
async function convPairs(cid: string, sender: string, to: string): Promise<string[][]> {
  if (!cid.startsWith("g_")) return [[sender, to], [to, sender]];
  const g = await db.doc(`groups/${cid}`).get();
  return ((g.get("members") ?? []) as string[]).map((u) => [u, cid]);
}

/** Server-side saved-boards cap (free 5, Plus 50): removes a board created beyond the limit. */
export const onBoardSaved = onDocumentCreated({ document: "users/{uid}/closet/{gid}", region: REGION }, async (event) => {
  const { uid, gid } = event.params;
  if (!gid.startsWith("board_")) return;
  const db = getFirestore();
  const premium = (await db.doc(`userStats/${uid}`).get()).get("premium") === true;
  const limit = premium ? 50 : 5;
  const boards = (await db.collection(`users/${uid}/closet`).get()).docs.filter((d) => d.id.startsWith("board_"));
  if (boards.length <= limit) return;
  await db.doc(`users/${uid}/closet/${gid}`).delete();
  await getStorage().bucket().file(`closet/${uid}/${gid}`).delete({ ignoreNotFound: true }).catch(() => {});
});

export const onMessageSent = onDocumentCreated({ document: "chats/{cid}/messages/{mid}", region: REGION }, async (event) => {
  const m = event.data?.data();
  if (!m) return;
  const sender = String(m.senderId);
  const isGroup = event.params.cid.startsWith("g_");
  const [a, b] = event.params.cid.split("~");
  const to = sender === a ? b : a;
  if (!isGroup && (!to || (sender !== a && sender !== b))) return;
  const text = m.stickerUri ? "🏷️ Sticker" : m.audioUri ? "🎤 Voice message" : m.videoUri ? `🎥 ${String(m.text ?? "").slice(0, 190) || "Video"}` : m.photoUri ? `📷 ${String(m.text ?? "").slice(0, 190) || "Photo"}` : String(m.text ?? "").slice(0, 200);
  const at = Date.now();
  if (isGroup) {
    const g = await db.doc(`groups/${event.params.cid}`).get();
    const members = (g.get("members") ?? []) as string[];
    if (!g.exists || !members.includes(sender)) return;
    const actorG = await db.doc(`users/${sender}`).get();
    const who = String(actorG.get("displayName") ?? actorG.get("handle") ?? "Someone");
    await Promise.all(members.map((u) => db.doc(`users/${u}/conversations/${event.params.cid}`).set(
      { otherId: event.params.cid, lastText: text, lastSenderId: sender, lastSenderName: who, lastAt: at, lastMid: event.params.mid, unread: u === sender ? 0 : FieldValue.increment(1) }, { merge: true })));
    const senderDevs = await db.collection(`users/${sender}/devices`).get();
    const own = new Set(senderDevs.docs.map((d) => d.id));
    const refs = new Map<string, FirebaseFirestore.DocumentReference[]>();
    for (const u of members.filter((x) => x !== sender)) {
      const devs = await db.collection(`users/${u}/devices`).get();
      for (const d of devs.docs) if (!own.has(d.id)) refs.set(d.id, [...(refs.get(d.id) ?? []), d.ref]);
    }
    const tokens = [...refs.keys()];
    if (!tokens.length) return;
    const r = await getMessaging().sendEachForMulticast({
      tokens,
      notification: { title: String(g.get("name") ?? "Group"), body: `${who}: ${text}` },
      data: { type: "MESSAGE", userId: event.params.cid },
      apns: { payload: { aps: { sound: "default" } } },
      android: { notification: { channelId: "drip_default" } },
    });
    await Promise.all(r.responses.map((x, i) =>
      !x.success && /registration-token-not-registered|invalid-argument/.test(x.error?.code ?? "")
        ? Promise.all(refs.get(tokens[i])!.map((ref) => ref.delete())) : null));
    return;
  }
  const mine = db.doc(`users/${sender}/conversations/${to}`);
  const theirs = db.doc(`users/${to}/conversations/${sender}`);
  await Promise.all([
    mine.set({ otherId: to, lastText: text, lastSenderId: sender, lastAt: at, lastMid: event.params.mid, unread: 0 }, { merge: true }),
    theirs.set({ otherId: sender, lastText: text, lastSenderId: sender, lastAt: at, lastMid: event.params.mid, unread: FieldValue.increment(1) }, { merge: true }),
  ]);
  const devices = await db.collection(`users/${to}/devices`).get();
  if (devices.empty) return;
  const actor = await db.doc(`users/${sender}`).get();
  const name = String(actor.get("displayName") ?? actor.get("handle") ?? "Someone");
  const res = await getMessaging().sendEachForMulticast({
    tokens: devices.docs.map((d) => d.id),
    notification: { title: name, body: text },
    data: { type: "MESSAGE", userId: sender },
    apns: { payload: { aps: { sound: "default" } } },
    android: { notification: { channelId: "drip_default" } },
  });
  await Promise.all(res.responses.map((r, i) =>
    !r.success && /registration-token-not-registered|invalid-argument/.test(r.error?.code ?? "")
      ? devices.docs[i].ref.delete() : null));
});

export const onMessageUnsent = onDocumentUpdated({ document: "chats/{cid}/messages/{mid}", region: REGION }, async (event) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  if (!before || !after || before.deleted || !after.deleted) return;
  const [a, b] = event.params.cid.split("~");
  const sender = String(after.senderId);
  const to = sender === a ? b : a;
  const at = after.at?.toMillis?.() ?? 0;
  const text = "🚫 Message deleted";
  for (const [uid, other] of await convPairs(event.params.cid, sender, to)) {
    const ref = db.doc(`users/${uid}/conversations/${other}`);
    const snap = await ref.get();
    // Only the newest message drives the inbox preview; allow a small clock skew.
    if (snap.exists && Math.abs(Number(snap.get("lastAt") ?? 0) - at) < 5000) await ref.set({ lastText: text }, { merge: true });
  }
});

export const onMessageEdited = onDocumentUpdated({ document: "chats/{cid}/messages/{mid}", region: REGION }, async (event) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  if (!before || !after || after.deleted || !after.edited || before.text === after.text) return;
  const [a, b] = event.params.cid.split("~");
  const sender = String(after.senderId);
  const to = sender === a ? b : a;
  const at = after.at?.toMillis?.() ?? 0;
  const body = String(after.text ?? "").slice(0, after.photoUri ? 190 : 200);
  const text = after.photoUri ? `📷 ${body || "Photo"}` : body;
  for (const [uid, other] of await convPairs(event.params.cid, sender, to)) {
    const ref = db.doc(`users/${uid}/conversations/${other}`);
    const snap = await ref.get();
    const latest = snap.get("lastMid") === event.params.mid || (!snap.get("lastMid") && Math.abs(Number(snap.get("lastAt") ?? 0) - at) < 60000);
    if (snap.exists && latest) await ref.set({ lastText: text }, { merge: true });
  }
});

export const onMessageReacted = onDocumentUpdated({ document: "chats/{cid}/messages/{mid}", region: REGION }, async (event) => {
  const before = (event.data?.before.data()?.reactions ?? {}) as Record<string, string>;
  const m = event.data?.after.data();
  if (!m) return;
  const author = String(m.senderId);
  const [a, b] = event.params.cid.split("~");
  const gmembers = event.params.cid.startsWith("g_") ? ((await db.doc(`groups/${event.params.cid}`).get()).get("members") ?? []) as string[] : null;
  for (const [uid, emoji] of Object.entries((m.reactions ?? {}) as Record<string, string>)) {
    if (!emoji || before[uid] === emoji || uid === author || (gmembers ? !gmembers.includes(uid) : (uid !== a && uid !== b))) continue;
    const devices = await db.collection(`users/${author}/devices`).get();
    if (devices.empty) return;
    const actor = await db.doc(`users/${uid}`).get();
    const name = String(actor.get("displayName") ?? actor.get("handle") ?? "Someone");
    const preview = m.stickerUri ? "your sticker" : m.audioUri ? "your voice message" : m.videoUri ? "your video" : m.photoUri ? "your photo" : `"${String(m.text ?? "").slice(0, 60)}"`;
    const res = await getMessaging().sendEachForMulticast({
      tokens: devices.docs.map((d) => d.id),
      notification: { title: name, body: `${emoji} Reacted to ${preview}` },
      data: { type: "MESSAGE", userId: gmembers ? event.params.cid : uid },
      apns: { payload: { aps: { sound: "default" } } },
      android: { notification: { channelId: "drip_default" } },
    });
    await Promise.all(res.responses.map((r, i) =>
      !r.success && /registration-token-not-registered|invalid-argument/.test(r.error?.code ?? "")
        ? devices.docs[i].ref.delete() : null));
  }
});

/* ---------- Group chats ---------- */

const MAX_GROUP = 30;

async function syncGroup(gid: string, g: Record<string, unknown>, removed: string[] = []): Promise<void> {
  const members = g.members as string[];
  await Promise.all([
    ...members.map((u) => db.doc(`users/${u}/conversations/${gid}`).set(
      { otherId: gid, group: true, name: g.name, members, admins: g.admins, photoUri: g.photoUri ?? "", createdAt: g.createdAt ?? 0 }, { merge: true })),
    ...removed.map((u) => db.doc(`users/${u}/conversations/${gid}`).delete()),
  ]);
}

export const createGroup = onCall(opts, async (req) => {
  const me = uidOf(req);
  const name = str(req.data?.name, "name", 40).trim();
  const ids = Array.isArray(req.data?.memberIds) ? (req.data.memberIds as unknown[]).map(String) : [];
  const members = [...new Set([me, ...ids])];
  if (members.length < 3 || members.length > MAX_GROUP) throw new HttpsError("invalid-argument", "A group needs 3 to 30 people");
  const snaps = await Promise.all(members.map((u) => db.doc(`users/${u}`).get()));
  if (snaps.some((s) => !s.exists)) throw new HttpsError("invalid-argument", "Unknown member");
  const blocked = await Promise.all(members.filter((u) => u !== me).map((u) => db.doc(`blocks/${u}_${me}`).get()));
  if (blocked.some((s) => s.exists)) throw new HttpsError("failed-precondition", "Someone blocked you");
  const ref = db.collection("groups").doc();
  const gid = `g_${ref.id}`;
  const g = { name, members, admins: [me], createdBy: me, photoUri: "", createdAt: Date.now() };
  await db.doc(`groups/${gid}`).set(g);
  const now = Date.now();
  await Promise.all(members.map((u) => db.doc(`users/${u}/conversations/${gid}`).set(
    { otherId: gid, group: true, name, members, admins: g.admins, photoUri: "", createdAt: g.createdAt, lastText: "👥 Group created", lastSenderId: me, lastAt: now, unread: 0 })));
  return { gid };
});

export const updateGroup = onCall(opts, async (req) => {
  const me = uidOf(req);
  const gid = str(req.data?.gid, "gid", 80);
  if (!gid.startsWith("g_")) throw new HttpsError("invalid-argument", "Bad group");
  const ref = db.doc(`groups/${gid}`);
  const snap = await ref.get();
  if (!snap.exists) throw new HttpsError("not-found", "No such group");
  let members = snap.get("members") as string[];
  let admins = snap.get("admins") as string[];
  if (!members.includes(me)) throw new HttpsError("permission-denied", "Not a member");
  const isAdmin = admins.includes(me);
  const removed: string[] = [];
  if (req.data?.leave === true) {
    members = members.filter((u) => u !== me);
    removed.push(me);
  } else {
    if (!isAdmin) throw new HttpsError("permission-denied", "Admins only");
    if (typeof req.data?.name === "string" && req.data.name.trim()) snap.ref.update({ name: String(req.data.name).trim().slice(0, 40) });
    const add = Array.isArray(req.data?.add) ? (req.data.add as unknown[]).map(String) : [];
    const rem = Array.isArray(req.data?.remove) ? (req.data.remove as unknown[]).map(String) : [];
    for (const u of add) if (!members.includes(u) && (await db.doc(`users/${u}`).get()).exists) members.push(u);
    for (const u of rem) if (u !== me && members.includes(u)) { members = members.filter((x) => x !== u); removed.push(u); }
    if (members.length > MAX_GROUP) throw new HttpsError("invalid-argument", "Group is full");
    const promote = Array.isArray(req.data?.promote) ? (req.data.promote as unknown[]).map(String) : [];
    for (const u of promote) if (members.includes(u) && !admins.includes(u)) admins = [...admins, u];
  }
  admins = admins.filter((u) => members.includes(u));
  if (members.length > 0 && admins.length === 0) admins = [members[0]];
  const name = typeof req.data?.name === "string" && req.data.name.trim() && !req.data.leave ? String(req.data.name).trim().slice(0, 40) : String(snap.get("name"));
  const next = { name, members, admins, photoUri: snap.get("photoUri") ?? "", createdAt: snap.get("createdAt") ?? 0 };
  await ref.set(next, { merge: true });
  await syncGroup(gid, next, removed);
  return { ok: true };
});

/* ---------- Virtual try-on (Gemini image model on Vertex AI) ---------- */

const auth = new GoogleAuth({ scopes: ["https://www.googleapis.com/auth/cloud-platform"] });
const TRYON_MODEL = "virtual-try-on-001";
const TRYON_REGION = "us-central1";
const TRYON_SEED = 7; // fixed seed: same inputs give the same fit, no random drift between tries

type Box = { left: number; top: number; width: number; height: number };
type Rect = { l: number; t: number; r: number; b: number };
type AuthClient = Awaited<ReturnType<typeof auth.getClient>>;

/** Single face box (pixels) found by Cloud Vision, or null if none / more than one. */
async function detectFace(client: AuthClient, b64: string): Promise<Rect | null> {
  try {
    const res: any = (await client.request({
      url: "https://vision.googleapis.com/v1/images:annotate", method: "POST", timeout: 20000,
      data: { requests: [{ image: { content: b64 }, features: [{ type: "FACE_DETECTION", maxResults: 3 }] }] },
    })).data;
    const err = res?.responses?.[0]?.error;
    if (err) { console.warn("tryOn: vision error", err); return null; }
    const faces = res?.responses?.[0]?.faceAnnotations ?? [];
    if (faces.length !== 1) { console.warn("tryOn: faces found", faces.length); return null; }
    const v = (faces[0].boundingPoly?.vertices ?? []) as { x?: number; y?: number }[];
    if (v.length < 4) return null;
    const xs = v.map((p) => p.x ?? 0), ys = v.map((p) => p.y ?? 0);
    const f = { l: Math.min(...xs), t: Math.min(...ys), r: Math.max(...xs), b: Math.max(...ys) };
    return f.r - f.l >= 8 && f.b - f.t >= 8 ? f : null;
  } catch (e) {
    console.warn("tryOn: face detection failed", e);
    return null;
  }
}

/** Grows a face box sideways and up for ears and hair; stops at the chin so collars stay generated. */
function growHead(f: Rect, W: number, H: number): Box | null {
  const w = f.r - f.l, h = f.b - f.t;
  const x0 = Math.max(0, Math.round(f.l - w * 0.2));
  const y0 = Math.max(0, Math.round(f.t - h * 0.3));
  const x1 = Math.min(W, Math.round(f.r + w * 0.2));
  const y1 = Math.min(H, Math.round(f.b + h * 0.02));
  if (x1 - x0 < 16 || y1 - y0 < 16) return null;
  return { left: x0, top: y0, width: x1 - x0, height: y1 - y0 };
}

/**
 * Pastes the original head over the generated image with a soft edge, so the face never changes.
 * The model may crop or resize the picture, so the face is found again in its output and the real head
 * is scaled and placed onto it there.
 */
async function restoreHead(client: AuthClient, out: Buffer, person: Buffer, W: number, H: number, src: Rect): Promise<Buffer> {
  const meta = await sharp(out).metadata();
  const oW = meta.width ?? 0, oH = meta.height ?? 0;
  if (!oW || !oH) return out;
  let dst = await detectFace(client, out.toString("base64"));
  if (!dst && Math.abs(oW / oH - W / H) < 0.03) {
    // Same framing: map the original box straight across.
    const sx = oW / W, sy = oH / H;
    dst = { l: src.l * sx, t: src.t * sy, r: src.r * sx, b: src.b * sy };
  }
  if (!dst) { console.warn("tryOn: no face in output, head not restored", { oW, oH, W, H }); return out; }
  const s = ((dst.r - dst.l) / (src.r - src.l) + (dst.b - dst.t) / (src.b - src.t)) / 2;
  if (!(s > 0.4 && s < 2.5)) { console.warn("tryOn: face scale out of range, head not restored", { s }); return out; }
  const box = growHead(src, W, H);
  if (!box) return out;
  // Where the grown head lands in the output, after scaling.
  let left = Math.round(dst.l - (src.l - box.left) * s);
  let top = Math.round(dst.t - (src.t - box.top) * s);
  const hw = Math.max(1, Math.round(box.width * s)), hh = Math.max(1, Math.round(box.height * s));
  const f = Math.max(2, Math.round(Math.min(hw, hh) * 0.1));
  const mask = Buffer.from(
    `<svg xmlns="http://www.w3.org/2000/svg" width="${hw}" height="${hh}">` +
    `<defs><filter id="b"><feGaussianBlur stdDeviation="${f / 2}"/></filter></defs>` +
    `<ellipse cx="${hw / 2}" cy="${hh / 2}" rx="${hw / 2 - f}" ry="${hh / 2 - f}" fill="#fff" filter="url(#b)"/></svg>`);
  let head = await sharp(await sharp(person).extract(box).resize(hw, hh, { fit: "fill" }).ensureAlpha()
    .composite([{ input: mask, blend: "dest-in" }]).png().toBuffer());
  // Clip to the output canvas; sharp refuses overlays that stick out.
  const cl = Math.max(0, -left), ct = Math.max(0, -top);
  const cw = Math.min(hw - cl, oW - Math.max(0, left)), ch = Math.min(hh - ct, oH - Math.max(0, top));
  if (cw < 8 || ch < 8) return out;
  if (cl || ct || cw !== hw || ch !== hh) head = head.extract({ left: cl, top: ct, width: cw, height: ch });
  left = Math.max(0, left); top = Math.max(0, top);
  console.log("tryOn: head restored", { oW, oH, W, H, s: Number(s.toFixed(3)), left, top });
  return sharp(out).composite([{ input: await head.png().toBuffer(), left, top }]).png().toBuffer();
}

const TRYON_STEPS = 48; // more denoising steps than the default 32: cleaner fabric detail
const TRYON_HEIGHT = 1280;
const TRYON_BG = "#f2f2f2";

/** Garment scans: transparent cut-outs onto white, trimmed tight, small ones upscaled, with a margin. */
async function cleanGarment(buf: Buffer): Promise<string> {
  const flat = sharp(buf).rotate().flatten({ background: "#ffffff" });
  const out = await flat.clone().trim({ threshold: 12 }).toBuffer().catch(() => flat.clone().toBuffer());
  const m = await sharp(out).metadata();
  const longSide = Math.max(m.width ?? 0, m.height ?? 0);
  const sized = longSide && longSide < 768
    ? sharp(out).resize({ width: Math.round((m.width ?? 0) * 768 / longSide), kernel: "lanczos3" })
    : sharp(out);
  const margin = Math.round(Math.max(24, Math.max(768, longSide) * 0.05));
  return (await sized.extend({ top: margin, bottom: margin, left: margin, right: margin, background: "#ffffff" })
    .jpeg({ quality: 94 }).toBuffer()).toString("base64");
}

/**
 * Avatar onto a fixed-size neutral 3:4 canvas: trimmed, scaled to a consistent height and centred.
 * `map` turns a stored face box (fractions of the original photo) into canvas pixels.
 */
async function preparePerson(raw: Buffer): Promise<{ buf: Buffer; W: number; H: number; map: (fx: number, fy: number) => [number, number] }> {
  const rotated = await sharp(raw).rotate().png().toBuffer();
  const meta = await sharp(rotated).metadata();
  const oW = meta.width ?? 0, oH = meta.height ?? 0;
  let cut = rotated, offL = 0, offT = 0;
  if (meta.hasAlpha) {
    const t = await sharp(rotated).trim({ threshold: 10 }).toBuffer({ resolveWithObject: true }).catch(() => null);
    if (t && t.info.width > 16 && t.info.height > 16) {
      cut = t.data;
      offL = -(t.info.trimOffsetLeft ?? 0);
      offT = -(t.info.trimOffsetTop ?? 0);
    }
  }
  const cm = await sharp(cut).metadata();
  const cW = cm.width ?? oW, cH = cm.height ?? oH;
  const bodyH = Math.round(TRYON_HEIGHT * 0.9);
  const k = bodyH / cH;
  const bW = Math.max(1, Math.round(cW * k)), bH = bodyH;
  const H = TRYON_HEIGHT, W = Math.max(Math.round(H * 0.75), bW + 2 * Math.round(H * 0.05));
  const padL = Math.round((W - bW) / 2), padT = Math.round((H - bH) / 2);
  const body = await sharp(cut).resize(bW, bH, { fit: "fill", kernel: "lanczos3" }).toBuffer();
  const buf = await sharp({ create: { width: W, height: H, channels: 3, background: TRYON_BG } })
    .composite([{ input: body, left: padL, top: padT }]).flatten({ background: TRYON_BG }).jpeg({ quality: 94 }).toBuffer();
  const map = (fx: number, fy: number): [number, number] => [(fx * oW - offL) * k + padL, (fy * oH - offT) * k + padT];
  return { buf, W, H, map };
}

/* ---------- FASHN (second engine, under comparison) ---------- */

type TryOnEngine = "google" | "fashn";
const fashnKey = defineSecret("FASHN_API_KEY");
const FASHN_BASE = "https://api.fashn.ai/v1";
const FASHN_MODEL = "tryon-max";
const FASHN_CATEGORY: Record<string, string> = { top: "tops", outer: "tops", bottom: "bottoms" };
const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));

type FashnOpts = { mode: string; photoType: string; segmentationFree: boolean };
/** Tunable from Firestore meta/tryon without a redeploy. */
async function fashnOpts(): Promise<FashnOpts> {
  const d = (await db.doc("meta/tryon").get().catch(() => null))?.data() ?? {};
  const pick = (v: unknown, allowed: string[], def: string) => (typeof v === "string" && allowed.includes(v) ? v : def);
  return {
    mode: pick(d.fashnMode, ["performance", "balanced", "quality"], "quality"),
    photoType: pick(d.fashnPhotoType, ["auto", "flat-lay", "model"], "auto"),
    segmentationFree: typeof d.fashnSegmentationFree === "boolean" ? d.fashnSegmentationFree : false,
  };
}

async function fashnPass(key: string, person: string, garment: string, category: string, deadline: number, _o: FashnOpts): Promise<Buffer> {
  const headers = { Authorization: `Bearer ${key}`, "Content-Type": "application/json" };
  const started = Date.now();
  const run = await fetch(`${FASHN_BASE}/run`, {
    method: "POST", headers, body: JSON.stringify({
      model_name: FASHN_MODEL,
      inputs: {
        model_image: `data:image/jpeg;base64,${person}`,
        product_image: `data:image/jpeg;base64,${garment}`,
        prompt: "male body, masculine proportions, flat chest, natural relaxed and loose fit, preserve the garment's real fit and length, full pants and full sleeves visible, realistic feet and shoes",
        resolution: "1k", generation_mode: "fast",
        seed: TRYON_SEED, num_images: 1, output_format: "png", return_base64: true,
      },
    }),
  });
  const runBody: any = await run.json().catch(() => ({}));
  if (!run.ok || !runBody?.id) {
    console.error("tryOnFashn: run rejected", run.status, runBody);
    throw new HttpsError("internal", "Try-on is unavailable right now");
  }
  while (Date.now() < deadline) {
    await sleep(1500);
    const st = await fetch(`${FASHN_BASE}/status/${runBody.id}`, { headers });
    const body: any = await st.json().catch(() => ({}));
    if (body?.status === "completed") {
      const out = String(body.output?.[0] ?? "");
      console.log("tryOnFashn: pass done", { model: FASHN_MODEL, category, prompt: "male/loose fit", ms: Date.now() - started });
      if (out.startsWith("data:")) return Buffer.from(out.slice(out.indexOf(",") + 1), "base64");
      if (out.startsWith("http")) { const r = await fetch(out); return Buffer.from(await r.arrayBuffer()); }
      throw new HttpsError("internal", "The model returned no image");
    }
    if (body?.status === "failed") {
      console.error("tryOnFashn: failed", body?.error);
      throw new HttpsError("internal", "Try-on failed for this garment");
    }
  }
  throw new HttpsError("deadline-exceeded", "Try-on took too long, try again");
}

async function runTryOn(req: CallableRequest, engine: TryOnEngine) {
  const started = Date.now();
  const uid = uidOf(req);
  const ids = req.data?.garmentIds;
  if (!Array.isArray(ids) || ids.length === 0 || ids.length > 4) throw new HttpsError("invalid-argument", "Pick 1-4 garments");
  const premium = (await db.doc(`userStats/${uid}`).get()).get("premium") === true;
  const limit = premium ? 30 : 3;
  const qref = db.doc(`users/${uid}/quota/${new Date().toISOString().slice(0, 7)}`);
  await db.runTransaction(async (t) => {
    const used = (await t.get(qref)).get("tryOns") ?? 0;
    if (used >= limit) throw new HttpsError("resource-exhausted", "Monthly try-on limit reached");
    t.set(qref, { tryOns: used + 1 }, { merge: true });
  });
  const bucket = getStorage().bucket();
  const download = async (path: string) => (await bucket.file(path).download())[0];
  const active = (await db.doc(`users/${uid}/closet/model`).get()).get("avatarId");
  const avatarFile = typeof active === "string" && /^a_[\w]+$/.test(active) ? active : "model";
  const raw0 = await bucket.file(`closet/${uid}/${avatarFile}`).download().then((r) => r[0]).catch(() => { throw new HttpsError("failed-precondition", "Add your photo first"); });
  const prepared = await preparePerson(raw0);
  const personBuf = prepared.buf;
  const { W, H } = prepared;
  const person = personBuf.toString("base64");
  const ORDER = ["bottom", "top", "outer", "shoes"];
  const slots = new Set(engine === "fashn" ? Object.keys(FASHN_CATEGORY) : ORDER);
  const items: { slot: string; data: string }[] = [];
  for (const raw of ids) {
    const id = str(raw, "garmentId", 80);
    const snap = await db.doc(`users/${uid}/closet/${id}`).get();
    if (!snap.exists) throw new HttpsError("not-found", "Garment not found");
    const slot = snap.get("slot") as string;
    if (!slots.has(slot)) continue;
    if (items.some((it) => it.slot === slot)) throw new HttpsError("invalid-argument", "Pick one garment per slot");
    items.push({ slot, data: await cleanGarment(await download(`closet/${uid}/${id}`)) });
  }
  if (items.length === 0) {
    throw new HttpsError("invalid-argument", engine === "fashn" ? "FASHN can dress tops, bottoms and outerwear only" : "Pick a garment to try on");
  }
  items.sort((x, y) => ORDER.indexOf(x.slot) - ORDER.indexOf(y.slot));
  const project = process.env.GCLOUD_PROJECT ?? "drip-ae9a5";
  const url = `https://${TRYON_REGION}-aiplatform.googleapis.com/v1/projects/${project}/locations/${TRYON_REGION}/publishers/google/models/${TRYON_MODEL}:predict`;
  const client = await auth.getClient();
  // Cloud Vision first; the face box the app stored on device is the fallback.
  const avatarDoc = avatarFile === "model" ? null : await db.doc(`users/${uid}/closet/${avatarFile}`).get();
  const srcFace = await detectFace(client, person) ?? faceFromStored(avatarDoc?.get("face"), prepared.map);
  if (!srcFace) console.warn("tryOn: no single face found, head will not be restored", { uid });
  const deadline = started + 165_000;
  const fopts = engine === "fashn" ? await fashnOpts() : null;
  let current = person;
  let mime = "image/jpeg";
  let steps: number | null = TRYON_STEPS;
  for (const it of items) {
    let outBuf: Buffer;
    if (engine === "fashn") {
      outBuf = await fashnPass(fashnKey.value(), current, it.data, FASHN_CATEGORY[it.slot], deadline, fopts!);
      mime = "image/png";
    } else {
      const call = (s: number | null) => client.request({
        url, method: "POST", timeout: 150000,
        data: {
          instances: [{ personImage: { image: { bytesBase64Encoded: current } }, productImages: [{ image: { bytesBase64Encoded: it.data } }] }],
          parameters: { sampleCount: 1, addWatermark: false, seed: TRYON_SEED, ...(s ? { baseSteps: s } : {}) },
        },
      });
      let data: any;
      try {
        data = (await call(steps)).data;
      } catch (e: any) {
        if (steps && e?.response?.status === 400) {
          console.warn("tryOn: baseSteps rejected, retrying with defaults", e?.response?.data);
          steps = null;
          try { data = (await call(null)).data; } catch (e2) {
            console.error("tryOn failed", e2);
            throw new HttpsError("internal", "Try-on is unavailable right now");
          }
        } else {
          console.error("tryOn failed", e);
          throw new HttpsError("internal", "Try-on is unavailable right now");
        }
      }
      const out = data?.predictions?.[0];
      if (!out?.bytesBase64Encoded) throw new HttpsError("internal", "The model returned no image");
      outBuf = Buffer.from(out.bytesBase64Encoded, "base64");
      mime = out.mimeType ?? "image/png";
    }
    // Restore the real face after every pass so drift can't build up across garments.
    if (srcFace) {
      outBuf = await restoreHead(client, outBuf, personBuf, W, H, srcFace);
      mime = "image/png";
    }
    current = outBuf.toString("base64");
  }
  const path = `closet/${uid}/tryon_${Date.now()}`;
  const token = randomUUID();
  await bucket.file(path).save(Buffer.from(current, "base64"), {
    contentType: mime,
    metadata: { metadata: { firebaseStorageDownloadTokens: token, engine } },
  });
  // Keep only fits the user saved (their closet doc id equals the file name); drop other stale results.
  const saved = new Set((await db.collection(`users/${uid}/closet`).get()).docs.map((d) => d.id));
  const old = await bucket.getFiles({ prefix: `closet/${uid}/tryon_` });
  await Promise.all(old[0].filter((f) => f.name !== path && !saved.has(f.name.split("/").pop() ?? "")).map((f) => f.delete().catch(() => undefined)));
  console.log("tryOn: done", { engine, garments: items.length, ms: Date.now() - started });
  return { url: `https://firebasestorage.googleapis.com/v0/b/${bucket.name}/o/${encodeURIComponent(path)}?alt=media&token=${token}`, engine };
}

export const tryOn = onCall({ ...opts, timeoutSeconds: 180, memory: "1GiB" }, (req) => runTryOn(req, "google"));
export const tryOnFashn = onCall({ ...opts, timeoutSeconds: 180, memory: "1GiB", secrets: [fashnKey] }, (req) => runTryOn(req, "fashn"));

/** Face box the app stored on device (fractions 0..1 of the original photo), in canvas pixels. */
function faceFromStored(face: unknown, map: (fx: number, fy: number) => [number, number]): Rect | null {
  const f = face as { l?: number; t?: number; r?: number; b?: number } | undefined;
  if (!f || [f.l, f.t, f.r, f.b].some((v) => typeof v !== "number" || !isFinite(v as number))) return null;
  const [l, t] = map(f.l!, f.t!);
  const [r, b] = map(f.r!, f.b!);
  return r - l >= 8 && b - t >= 8 ? { l, t, r, b } : null;
}


const rcWebhookSecret = defineSecret("REVENUECAT_WEBHOOK_SECRET");

/** RevenueCat -> Firestore: keeps userStats/{uid}.premium in sync with the drippin_pro entitlement. */
export const revenueCatWebhook = onRequest({ region: "europe-west1", secrets: [rcWebhookSecret] }, async (req, res) => {
  const auth = (req.get("Authorization") ?? "").replace(/^Bearer\s+/i, "").trim();
  if (auth !== rcWebhookSecret.value().trim()) {
    res.status(401).send("unauthorized");
    return;
  }
  const ev = req.body?.event;
  const uid: string | undefined = ev?.app_user_id;
  if (!ev || !uid || uid.startsWith("$RCAnonymousID")) {
    res.status(200).send("ignored");
    return;
  }
  const on = ["INITIAL_PURCHASE", "RENEWAL", "PRODUCT_CHANGE", "UNCANCELLATION", "NON_RENEWING_PURCHASE"];
  const off = ["EXPIRATION"];
  if (on.includes(ev.type)) await db.doc(`userStats/${uid}`).set({ premium: true }, { merge: true });
  else if (off.includes(ev.type)) await db.doc(`userStats/${uid}`).set({ premium: false }, { merge: true });
  res.status(200).send("ok");
});

const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]!));

const fetchPhoto = async (outfitId: string | undefined): Promise<Buffer | null> => {
  if (!outfitId) return null;
  const p = (await db.doc(`outfits/${outfitId}`).get()).get("photoUri");
  if (typeof p !== "string" || !p.startsWith("https://")) return null;
  const r = await fetch(p);
  return r.ok ? Buffer.from(await r.arrayBuffer()) : null;
};

/** Renders a 1200x630 "Look A vs Look B" card for link previews. */
const battleCard = async (id: string): Promise<Buffer | null> => {
  const b = await db.doc(`battles/${id}`).get();
  if (!b.exists) return null;
  const sharp = (await import("sharp")).default;
  const [pa, pb] = await Promise.all([fetchPhoto(b.get("outfitAId")), fetchPhoto(b.get("outfitBId"))]);
  if (!pa) return null;
  const W = 1200, H = 630, bar = 90;
  const photos = [pa, pb].filter((x): x is Buffer => !!x);
  const w = W / photos.length;
  const tiles = await Promise.all(photos.map((p, i) =>
    sharp(p).rotate().resize(w, H - bar, { fit: "cover", position: "attention" }).jpeg({ quality: 82 }).toBuffer().then((input) => ({ input, left: i * w, top: 0 }))));
  const svg = `<svg width="${W}" height="${H}" xmlns="http://www.w3.org/2000/svg">
    <rect y="${H - bar}" width="${W}" height="${bar}" fill="#0F0F14"/>
    <text x="40" y="${H - 32}" font-family="Helvetica,Arial,sans-serif" font-weight="800" font-size="44" fill="#fff" letter-spacing="3">DRIPPIN</text>
    <text x="${W - 40}" y="${H - 32}" text-anchor="end" font-family="Helvetica,Arial,sans-serif" font-weight="700" font-size="34" fill="#C9B6FF">Tap to vote</text>
    ${photos.length > 1 ? `<line x1="${W / 2}" y1="0" x2="${W / 2}" y2="${H - bar}" stroke="#fff" stroke-width="6"/>
    <circle cx="${W / 2}" cy="${(H - bar) / 2}" r="62" fill="#0F0F14" stroke="#fff" stroke-width="6"/>
    <text x="${W / 2}" y="${(H - bar) / 2 + 18}" text-anchor="middle" font-family="Helvetica,Arial,sans-serif" font-weight="900" font-size="52" fill="#fff">VS</text>
    <rect x="24" y="24" width="64" height="64" rx="14" fill="#0F0F14" fill-opacity="0.75"/><text x="56" y="70" text-anchor="middle" font-family="Helvetica,Arial,sans-serif" font-weight="800" font-size="40" fill="#fff">A</text>
    <rect x="${W - 88}" y="24" width="64" height="64" rx="14" fill="#0F0F14" fill-opacity="0.75"/><text x="${W - 56}" y="70" text-anchor="middle" font-family="Helvetica,Arial,sans-serif" font-weight="800" font-size="40" fill="#fff">B</text>` : ""}
  </svg>`;
  return sharp({ create: { width: W, height: H, channels: 3, background: "#0F0F14" } })
    .composite([...tiles, { input: Buffer.from(svg), left: 0, top: 0 }]).jpeg({ quality: 85 }).toBuffer();
};

/** Serves /b/<battleId> with Open Graph tags so chat apps render a rich, tappable link preview, and /b/<id>/og.jpg with the card image. */
export const invite = onRequest({ region: "europe-west1", memory: "512MiB" }, async (req, res) => {
  const parts = req.path.split("/").filter(Boolean);
  const isImage = parts[parts.length - 1] === "og.jpg";
  const id = (isImage ? parts[parts.length - 2] : parts[parts.length - 1]) ?? "";
  if (isImage) {
    try {
      const img = await battleCard(id);
      if (img) { res.set("Cache-Control", "public, max-age=3600").type("image/jpeg").send(img); return; }
    } catch { /* fall through to the default image */ }
    res.redirect(302, "https://drip-ae9a5.web.app/og.png");
    return;
  }
  const url = `https://drip-ae9a5.web.app/b/${encodeURIComponent(id)}`;
  const image = `${url}/og.jpg`;
  const title = "Vote in my outfit showdown on DRIPPIN";
  const desc = "Two fits, one winner. Tap to cast your vote.";
  const page = (await import("fs")).readFileSync(require("path").join(__dirname, "..", "..", "invite.html"), "utf8");
  const tags = `<meta property="og:type" content="website"><meta property="og:title" content="${esc(title)}"><meta property="og:description" content="${esc(desc)}"><meta property="og:image" content="${esc(image)}"><meta property="og:image:width" content="1200"><meta property="og:image:height" content="630"><meta property="og:url" content="${esc(url)}"><meta name="twitter:card" content="summary_large_image">`;
  res.set("Cache-Control", "public, max-age=300").type("html").send(page.replace("</head>", `${tags}</head>`));
});
