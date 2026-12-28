# Natish Card Game — Cloud Functions v2 (Undeployed Local Source)

These functions implement the **server-authoritative** half of the Advanced Multiplayer Update:
- `processQuickMatchQueue` — pairs public 4P/6P players (with party support) and fills empty seats with AI bots after **30 seconds**.
- `checkSeatReconnectGrace` — guarantees disconnected human players receive a **45-second** grace period before bot takeover.
- `finalizeRankedMatch` — computes authoritative **27-tier** 4P/6P ratings, enforces **Gold V cap** on bot-filled matches, **repeat-opponent anti-farming**, and **1-match demotion shield**.
- `onFriendRequestUpdated` — creates symmetric `users/{uid}/friends/{friendUid}` edges when a friend request is accepted.

## Why This Is Not Live Yet
Deploying Cloud Functions v2 requires upgrading Firebase project `gen-lang-client-0308319179` from the **Spark (free)** plan to the **Blaze (pay-as-you-go)** plan. Per workspace policy, no billing changes or deployments have been executed automatically.

## Manual Deployment (When Approved)
```bash
cd functions
npm install
npm run build
firebase deploy --only firestore:rules,functions --project gen-lang-client-0308319179
```
