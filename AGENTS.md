# Instructions for work on ANK Player

## Mandatory first step

Before **any** repository operation that reads, writes, edits, deletes, renames, refactors, commits, builds or packages ANK Player, read the complete root document `MASTER_PLAN.md` from the current branch.

This rule is mandatory. Do not rely on conversation summaries, memory, an old copy of the plan, README alone, or assumptions from earlier tasks.

## Required workflow

1. Read `MASTER_PLAN.md` first.
2. Identify the matching pending item and current phase.
3. Inspect the current implementation and dependent files before editing.
4. Keep existing working features unless the plan explicitly authorizes changing them.
5. Implement only real, usable functionality; do not mark placeholders as complete.
6. Run `gradle --no-daemon testDebugUnitTest assembleDebug` (or the repository's current CI command).
7. Verify the build result and artifact before reporting success or sharing an APK.
8. Update checkboxes and the change log in `MASTER_PLAN.md` as part of the same work.
9. Keep implementation status separate from physical-device verification.
10. If blocked or not tested, say so and leave the task pending/partial.

## Product rules

- Preserve `applicationId = com.ank.player`.
- Keep ANK local-first, ad-free and optimized for modest Android devices.
- The video remains the focus. Player controls must be compact, consistent, functional and auto-hide.
- Do not introduce permanent overlays or duplicate the native Media3 controls over a custom player UI.
- Avoid adding heavy decoder libraries without a documented license, APK-size, RAM, performance and compatibility comparison.
- Never commit a signing keystore, password or other release secret.
