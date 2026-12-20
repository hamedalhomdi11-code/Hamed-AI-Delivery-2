# Hamed AI Delivery 2 — Remote Evolution & Full Experience Replacement Requirement

**Status:** Mandatory product requirement; not yet implemented or verified in Build 58.  
**Target repository:** hamedalhomdi11-code/Hamed-AI-Delivery-2  
**Target branch:** main

## User's full requirement

The user wants Hamed AI Delivery 2 to behave as a remotely evolvable application platform, not merely an app with a few remote settings or fixed commands. After the app is installed once and securely paired with its backend, the goal is to make changes remotely with no repeated manual APK reinstall for ordinary product evolution.

This requirement explicitly includes:

1. **Add new features remotely:** introduce capabilities that were not present as visible features in the current UI, where they can be implemented safely within the host's extension/runtime architecture.
2. **Replace the entire UI remotely:** replace the current screen design with a different design; change navigation, screen structure, icons, menus, cards, colors, layouts, and interaction flows.
3. **Change application behavior remotely:** update workflows, business rules, feature behavior, ranking logic, and configurable algorithms.
4. **Replace the app experience remotely:** the user may ask to replace the whole current app experience with a newly designed app experience, without manually reinstalling for every such product-level replacement. The intended experience is that the installed host can load and run a substantially different remotely delivered app experience.
5. **Operate as a continuous product:** version every remotely delivered package/configuration, preview changes, test compatibility, record an audit trail, support rollback, and keep the currently working experience available if an update fails.
6. **Safe autonomy:** automatically perform safe and reversible work; require explicit user approval for sensitive/high-impact actions, permission changes, security boundary changes, or actions with external consequences.

## Required architecture direction

Build a stable Android host/container with a versioned remote experience runtime. Prefer declarative UI definitions and sandboxed/allowlisted feature modules or workflows that the host can download, validate, and activate. Separate:
- remotely replaceable UI and navigation definitions;
- remotely delivered feature/workflow modules supported by the runtime;
- remotely configurable business rules and algorithm parameters;
- local native platform capabilities exposed through narrow, permission-checked interfaces;
- signed native application updates for changes that genuinely require Android code or platform integration.

The remote runtime must validate signatures/integrity, schema and compatibility, permissions/capabilities, resource limits, and module provenance before activation. It must support staged rollout, health checks, version pinning, atomic activation where feasible, rollback, and a persistent local recovery path.

## Critical platform boundary — do not misrepresent

A normal Android application cannot silently replace its installed package with a different Android application/package or arbitrarily replace native executable code without platform/security controls. Therefore:
- The product-level goal is to replace the **in-app experience** remotely through the installed host/container, including a radically different UI and supported feature set.
- Changes requiring new native Android code, new privileged permissions, or a different installed package must use a properly signed, OS-managed update/install flow and any required user approval.
- Do not promise literal replacement of the Android package without installation, and do not bypass Android security using arbitrary remote code execution.

## Acceptance tests required before calling this complete

1. From the paired backend, publish a new screen layout and verify the installed app displays it without reinstalling.
2. Publish a completely different navigation/UI experience and verify it replaces the previous experience remotely.
3. Publish and activate a new supported feature module not previously exposed in the UI; verify it works without reinstalling.
4. Change a business rule/ranking parameter remotely and verify deterministic behavior changes with an audit record.
5. Simulate an invalid, incompatible, tampered, or crashing update; verify rejection or automatic rollback and recovery to the last known-good experience.
6. Verify permission boundaries and user approval for sensitive capabilities.
7. Verify the app can recover after network loss, backend outage, or interrupted download.
8. Demonstrate clearly which changes are remote-runtime updates and which require a signed native APK update.

## Current implementation truth

Build 58 has a limited bridge, signed remote configuration, and allowlisted workflows. It does **not** yet implement the full remote UI/feature runtime described here. Do not describe this requirement as complete until the acceptance tests above pass on a physical Android device paired with the live backend.

## Bidirectional remote operation and visual screen feedback (new mandatory requirement)

The remote architecture must provide a documented, authenticated, bidirectional operational loop:

1. ChatGPT/operator tools can inspect the GitHub repository and the Render service configuration, deployment state, health, logs, and approved diagnostics.
2. The installed Android app maintains an authenticated connection to Render and sends structured device/app state and command acknowledgements.
3. Authorized commands travel from the backend to the paired phone over the authenticated device channel; the phone validates each command against an explicit allowlist, executes only supported actions, and returns a result/acknowledgement.
4. **Visual feedback:** the app must be able to capture screenshots of its own visible app UI and securely upload them to the backend. The backend must make an authorized, retrievable review artifact available through the GitHub-connected workflow so the operator/ChatGPT can inspect the actual screen, compare it with the requested state, and diagnose UI problems.
5. Each screenshot/diagnostic artifact must include timestamp, app/build version, screen identifier, capture reason, and correlation/request ID. Keep retention bounded, provide deletion/retention controls, encrypt transport and storage, and avoid collecting unrelated personal content.
6. Screen capture must respect Android platform rules. Capturing the app's own rendered UI should be preferred. Capturing other apps/system-wide content requires Android MediaProjection consent and the required foreground-service behavior; never bypass OS consent or capture secretly.
7. GitHub must not become a public dumping ground for private screenshots or device data. Use private, access-controlled artifacts or encrypted object storage with short-lived authorized links; expose only the minimum metadata/pointer in GitHub when appropriate. Verify repository visibility and access controls before storing any image there.
8. The operator must be able to request a screenshot/diagnostic capture as a command, receive a correlated completion status, and inspect the resulting image. Add an explicit user-visible privacy indicator/consent control for visual capture and a safe pause/disable option.

## Current implementation audit — visual feedback

The current `HamedBridgeClient.kt` supports a persistent authenticated WebSocket, receiving allowlisted command messages, sending structured state, and acknowledging commands. The current gateway `main.py` exposes authenticated command submission/status and device-state endpoints. However, the inspected Android source and repository tree do not show an implemented screenshot-capture/upload pipeline or a screenshot retrieval/review workflow. Therefore this visual feedback requirement is **not implemented or verified** in the current Build 58; it is a required next engineering milestone, not a current capability.

