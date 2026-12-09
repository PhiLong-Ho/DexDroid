---
name: feature-interaction-review
description: Trace how a proposed feature or fix affects existing user actions, shared state, and transitions between modes. Use during spec and preflight when features share an entry point, target, stored setting, or lifecycle. Turn meaningful interactions into explicit decisions and acceptance scenarios.
---

Review the affected user journeys before finalizing the spec. Feed the findings
into the existing UI and architecture preflight and use existing review roles.

1. Read the owning spec, architecture map, and current tests. Start with the
   changed entry point. Trace the action's target, state owner, and downstream
   behavior in source, then check who else uses the same action or state.
   Look in both directions. An existing feature can affect the new flow, and
   the new flow can invalidate an existing assumption.
2. Walk representative journeys that combine the features. Include the
   boundaries that matter here: changing the active target, switching mode or
   surface, reopening stored data, and an operation still pending during
   cancel, failure, or teardown. For settings, distinguish the saved value, a
   temporary override, and the current effective value. Specify precedence
   and what survives the transition. For shared targets, specify which identity
   the action captures and what happens if it becomes stale.
3. Add a short interaction table to the existing change record.

   | Interaction and source | Current behavior or gap | Expected behavior or open decision | Acceptance and evidence |
   | --- | --- | --- | --- |
   | Name both features and link the owner or call site | State the observed behavior or source inference | Mark a behavior to preserve, an intended change, or a user decision | Describe a combined journey and observable result, and label its evidence status |

   Resolve consequential gaps using the normal decision process. Reconcile the
   owning contracts and requirement mappings for agreed changes. Escalate an
   adjacent finding into scope only when it is needed for the requested result
   or the user agrees. Keep proposals and unrun scenarios labeled.
4. Prefer a small set of high-risk combinations. Include a normal combined
   journey and, where relevant, an old-data, target-change, or failure case.
   Each check should observe the changed result and the neighboring behavior
   that must survive. Reuse existing evidence only if it covers that same
   combination on applicable source and configuration. Single-feature passes
   leave the interaction unverified.

A local change with no shared contract can skip the table. Where an overlap
looks plausible but proves irrelevant, record the source-based reason briefly.
Update the affected rows if the design changes. Keep final review and delivery
under the repository's existing rules.
