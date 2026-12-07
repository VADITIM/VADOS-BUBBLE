# Verification

Where each Phase Q item stands on the phone. The roadmap holds what each item is; this file holds only what was walked, what came back, and what is left. Updated in the same task as every check. An item is ticked in `roadmap.md` only once it is verified here.

**Now:** Q·A (Dot Matrix), walking item by item. Phone has **0.11.6**; `compose` is at **0.11.7** (another session merged lock-screen, launch and search work on top).

## Q·A — Dot Matrix

| Item | Built | Status | Walked | Came back | Left to check |
|---|---|---|---|---|---|
| Q1 State label | 0.11.0, 0.11.4 | Fixed, unverified | 2026-12-03: three of five checks passed | Label under the orb → moved above it, Clash Semibold, heavier weight | Label sits above the orb, in Clash Semibold; un-types and retypes on a state change; un-types as the orb leaves |
| Q2 Animation per state | 0.11.1, 0.11.5, 0.11.6 | Fixed, unverified | 2026-12-03: answered the open questions | Idle had a breath and ripple → rotation only. Too many spikes → a third per cycle. Ring settled as a 3D band | Off only turns; Starting has fewer spikes; Thinking bubbles; the cross-fades do not jump |
| Q3 Orb rides the chat | 0.11.2, 0.11.5 | Fixed, unverified | 2026-12-03: walked with Q1 | Dots ran two ways at the start and end of a move → spring spread narrowed. Dots should bounce off the chat → the chat's top edge is a floor. The orb followed the closing chat → held in place | Drag the chat fast: the dots trail one way, settle with one small bounce, and bounce off the chat edge; closing the chat leaves the orb where it stood |
| Q4 Leave dot by dot | 0.11.3, lengthened to 1100 ms | Built, not walked | — | — | Each dot swells out, then falls in, outermost first, over 1100 ms |

**Held:** Q2's Executing Command blast and Checking/Browsing ring wait for Q6 (user, 2026-12-03). Nothing can enter those states before Q6.

## Q·B to Q·F

Not started: Q·B AI chat (Q5–Q20), Q·C lock screen (Q21–Q27), Q·D launcher (Q28–Q35), Q·E Now pill (Q36–Q39), Q·F general (Q40–Q41).
