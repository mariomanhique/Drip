# Drippin backlog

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
