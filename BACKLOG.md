# Drippin backlog

## Launch checklist (target: public beta in about 3-5 weeks)

### 1. Store requirements (~1 week)
- [x] Privacy policy and terms, hosted at a public URL and linked in the app.
- [x] In-app account deletion (Apple requires it): wipe profile, outfits, chats, storage, auth.
- [x] Content report and block (done), plus a visible "Contact / support" link.
- [ ] Age rating and data-safety / privacy-nutrition answers.
- [ ] Store listing: name, description, keywords, screenshots, icon, review notes with a test account.
- [ ] Paid Apple developer account (also unblocks the iOS closed-app badge) and a Play Console account.

### 2. Moderation (~1 week)
- [ ] Reports cover outfits, comments, chat messages and profiles.
- [ ] A way for you to review and remove reported content (admin screen or console workflow).
- [ ] Block hides the user everywhere (feed, chat, comments, duels).
- [ ] Decide the response time for reports (stores expect action within 24h).

### 3. Hardening (~1 week)
- [ ] Firestore and Storage rules review; add App Check.
- [ ] Cost guardrails: Functions limits, Translate quota and budget alerts.
- [ ] Crashlytics and basic analytics events.
- [ ] Test on several devices and OS versions, slow network and offline.
- [ ] Release builds: Android signing and ProGuard, iOS archive and bundle ID.
- [ ] Back up the Firestore data and keep the rollback plan for rules and functions.

### 4. Closed beta (~1-2 weeks) 
- [ ] TestFlight and Play internal testing with 20-50 people.
- [ ] Seed challenges and content so the app is not empty on day one.
- [ ] Fix the top issues found, then submit for review.

### Risks
- An empty social app feels dead: line up a launch group and a few weeks of challenges.
- Store review rejections are common on user-generated-content apps: get items 1 and 2 right first.

## Ideas

### Ghost-mannequin closet (3D-look outfits)
Clothes displayed as if worn by an invisible person, built from scanned garments.
- Pipeline: scan garment -> auto background removal (iOS Vision foreground mask, Android ML Kit subject segmentation) -> store cut-out.
- Level 1 (~1 week): fake 3D with shading, shadow and gyro/drag parallax; garments stacked in an invisible-body layout. Shared Compose code.
- Level 2 (weeks): 2.5D inflated mesh with a shader (AGSL / Metal), about ±30° rotation.
- Level 3: true 3D scan. Not planned.
- Start with closet scan + background removal, which all levels share.

## Product / copy
- Reword `showdown_confirm`.
- Decide whether to rename "Drip Points/Score".
- AI challenges sourced from trends.
- Quorum scaling for small challenges.
- Sticker art decision.
- Show a reason for an empty Showdowns tab.

## Cleanup
- Remove unused strings and use cases: `battles_yours`, `auth_age_confirm`, leftover moderation strings, `ResolveReport`, dead `closeChallenge`.
- Use `onPrimary` on the feed badge.

## Testing
- Seeded VOTING showdown test.

## Blocked
- iOS closed-app badge (needs a paid Apple developer account).

## Known limits
- Presence heartbeat keeps running while the app is only backgrounded, so "online" can linger up to 2 minutes.
