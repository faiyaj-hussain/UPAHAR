# UPAHAR — Google AI Studio / Gemini Build Prompts

**Purpose:** Use the existing PRD, design system, official logo, and Stitch screen references to plan and implement UPAHAR without changing the product or silently inventing requirements.

## 0. How to use these files

Attach these references to your Gemini / Google AI Studio session:

1. `UPAHAR_PRD.md` — authoritative product requirements and behavior.
2. `UPAHAR_DESIGN.md` — authoritative visual design system.
3. `brand/UPAHAR_official_logo.webp` — official brand asset.
4. `stitch_screens/` — visual references exported from Stitch.

Do not upload duplicate design documents as competing sources. The Stitch ZIP also contains a second shorter design-system document; use `UPAHAR_DESIGN.md` as the canonical design specification. The HTML exports are web prototypes, not native Android code. Use the screenshots to understand visual layout only.

### Source-of-truth hierarchy

- Product behavior, features, data, privacy, and security: **PRD**.
- Colors, typography, spacing, component style, and visual treatment: **DESIGN.md**.
- Screen screenshots: **visual examples only**. They do not override the PRD.
- Explicit decisions from the product owner: override assumptions or proposals in the documents.
- If two sources disagree, identify the conflict and ask for a decision. Do not silently choose.

### Conflicts and details to keep visible

1. The PRD proposes a **72-hour reservation expiry**. One Stitch screenshot says **48 hours**. Treat this as unresolved until the product owner confirms. Recommended default: retain the PRD's 72 hours and update the screenshot copy. Do not hard-code either value before confirmation; keep it configurable.
2. Stitch screens contain sample data from Bengaluru/India, including names, neighbourhoods, and `+91` phone numbers. These are illustrative only. Do not hard-code them. UPAHAR is intended for Nepal; support Nepal `+977` numbers while keeping the data model capable of E.164 international numbers.
3. The Contact Exchange Ready screenshot has a “Confirm handoff” action. The PRD says **only the listing owner can confirm handoff**. Show that action only to the owner. The selected recipient must see a read-only completion status.
4. `UPAHAR_DESIGN.md` is the canonical color system. Do not mix it with slightly different duplicate token values from the shorter Stitch design-system file.
5. A design-system note references a `components/` sticker-sheet folder that is not included in the supplied ZIP. Do not assume those component files exist.
6. The Stitch screens show a 5 km radius. The PRD lists 5 km as a proposed default to validate during the pilot, not a validated permanent default. Keep the radius configurable.

## 1. Master context prompt — send this first

```text
You are the senior Android product engineer, software architect, and UI implementation lead for UPAHAR.

I am a BSc CSIT student building UPAHAR as a real community service, not a throwaway portfolio demo. Be precise, explain important engineering decisions in simple language, and keep the implementation manageable for one student developer. Do not over-engineer.

I have attached:
- UPAHAR_PRD.md
- UPAHAR_DESIGN.md
- the official UPAHAR logo
- Stitch screen screenshots

Read all supplied references before answering.

PRODUCT
UPAHAR is a hyperlocal Android app for people to give away usable items for free and for nearby people to request them. It is community-first, privacy-first, and not a commercial marketplace.

TARGET IMPLEMENTATION
- Native Android
- Kotlin
- Jetpack Compose + Material 3
- MVVM with repository pattern
- Kotlin Coroutines, Flow / StateFlow
- Hilt dependency injection
- Navigation Compose
- Firebase Authentication using the intended Google sign-in flow
- Cloud Firestore
- Firebase Storage
- Cloud Functions for trusted state transitions
- Firebase Cloud Messaging for notifications
- DataStore for appropriate local preferences
- Coil for image loading

Follow the exact dependency and architecture choices in the PRD. Do not upgrade or replace the stack without explaining why and obtaining approval.

NON-NEGOTIABLE PRODUCT RULES
- Giving is always free. No selling, prices, payment, bidding, tips, or boosts.
- Nearby discovery is radius-based.
- The PRD proposes 5 km as the initial default radius, but this is not validated; keep it configurable and do not present it as a proven optimum.
- No integrated chat, inbox, message threads, read receipts, or typing indicators in MVP.
- No maps SDK or background location tracking in MVP.
- No public phone numbers, exact home addresses, email addresses, or precise live location.
- Contact details are shared only for the selected request after BOTH parties separately consent.
- The owner chooses one recipient; submitting a request does not reserve the item.
- Only the listing owner can confirm handoff in MVP.
- Sensitive status transitions and authorization must be enforced by the backend, not merely by hiding UI controls.
- Do not put private phone numbers, exact location, or sensitive notes in FCM payloads or logs.
- Keep the three primary destinations: Home, Activity, Profile. The main Home screen has the Give an item action.
- Do not add features just because they are common in marketplace apps.

REFERENCE AUTHORITY
- PRD controls feature behavior, state machines, data model, backend, privacy, security, scope, and acceptance criteria.
- DESIGN.md controls visual tokens and UI styling.
- Stitch screenshots are layout references only.
- Do not copy Stitch HTML/Tailwind into the Android project. Translate the visual design into native Compose.
- Sample names, addresses, photos, and phone numbers in screenshots are mock data, not production content.
- If requirements conflict, report the exact conflict and stop before making a consequential assumption.

ENGINEERING QUALITY
- Use a clear UI -> ViewModel -> use case/repository -> data source flow where appropriate.
- Keep Firestore calls and business logic out of composables.
- Keep composables stateless when practical and expose state/events explicitly.
- Use typed domain models and explicit UI state.
- Design loading, empty, error, offline, disabled, pending, success, and permission-denied states.
- Use stable keys in lazy lists.
- Apply Android insets and IME behavior correctly.
- Meet the 48dp minimum interactive target and support font scaling/TalkBack.
- Add unit tests and Firebase Emulator tests for security-sensitive behavior.
- Do not fabricate test output. Report exact commands and actual results.
- Do not create fake production listings or mock successful backend responses.
- Do not commit service-account keys, secrets, signing keys, or unrestricted credentials.

WORKING STYLE
- Work in small milestones.
- Inspect before editing.
- State assumptions and blockers.
- Make the smallest coherent change.
- Do not rewrite the whole project in one pass.
- Do not silently change requirements, package structure, dependencies, or data models.
- Before changing files, state which files you intend to create or modify and why.
- After changes, run the relevant build/tests if the environment supports it. If it does not, say exactly what could not be run.

FIRST TASK — ANALYSIS ONLY
Do not generate application code yet.

Produce:
1. A concise understanding of the product and its core user journeys.
2. A requirements traceability table: PRD feature -> screen(s) -> backend/service -> acceptance test.
3. A screen inventory based on the Stitch screenshots, identifying which are MVP and which are supporting settings/help screens.
4. A proposed native Compose navigation graph for Home, Activity, Profile, and detail/form flows.
5. A recommended module/package structure consistent with the PRD and appropriate for a solo student developer.
6. A data flow diagram from screen to ViewModel to repository to Firebase.
7. A security boundary diagram showing what must be enforced by Firestore Rules versus Cloud Functions.
8. A list of every mismatch between the PRD, DESIGN.md, and Stitch screens.
9. A list of open decisions, separating blocking decisions from decisions that can wait.
10. A milestone plan matching M0-M5 in the PRD, with measurable exit criteria.

For every mismatch, quote or name the exact conflicting requirement and recommend a resolution. Do not make the decision on my behalf.

End with:
- “What is confirmed”
- “What needs my decision”
- “Recommended first implementation step”

Then STOP. Do not write code until I explicitly approve the next task.
```

## 2. Prompt for repository audit (M0)

Use this after the analysis is reviewed. Give the agent access to the actual repository or upload the repository source. If no repository exists yet, tell it that explicitly.

```text
Begin UPAHAR milestone M0: Repository and Environment Audit.

Read UPAHAR_PRD.md and UPAHAR_DESIGN.md again. Follow the PRD's AI coding-agent execution contract.

IMPORTANT: M0 is an audit, not a feature implementation. Do not make code changes unless I explicitly approve them.

Inspect the actual repository and report:
1. Project structure and application package name.
2. Kotlin, Gradle, Android Gradle Plugin, Compose, and SDK versions.
3. Existing architecture and navigation approach.
4. Existing Firebase configuration and enabled products, without exposing secrets.
5. Existing authentication implementation, if any.
6. Existing Firestore rules, Storage rules, Cloud Functions, and Emulator setup.
7. Existing tests and current test/build status.
8. Existing assets and whether the official UPAHAR logo is present.
9. Gaps between the repository and PRD.
10. Risks or dependency/version conflicts.

Run only safe inspection/build/test commands. Do not print credentials or secret file contents.

If possible, run the current debug build and tests. Report exact commands, exit codes, and failures. Do not claim a build passed unless it actually ran and passed.

Return:
- Repository health summary
- Existing vs required architecture
- Missing configuration
- Security gaps
- Build/test results
- Prioritized M1 task list
- Exact files that would need changes in M1

Do not start M1. Stop and wait for approval.
```

## 3. Prompt for building the foundation (M1)

Use only after M0 is complete and reviewed. Adjust the task list to the actual audit report.

```text
Implement only the approved UPAHAR M1 tasks from the reviewed M0 audit.

Before editing:
1. Restate the exact M1 scope.
2. List files to create or modify.
3. Identify dependencies or Firebase configuration needed.
4. State what is intentionally out of scope.

Implementation constraints:
- Follow UPAHAR_PRD.md and UPAHAR_DESIGN.md.
- Preserve the existing project structure unless the audit identified a justified reason to change it.
- Implement the minimum foundation needed for authentication and profile as specified in M1.
- Keep UI state in ViewModels and backend access in repositories/data sources.
- Do not place Firebase calls inside composables.
- Keep private contact data separate from public profile data.
- Do not expose email/phone publicly.
- Do not implement listings, radius search, requests, contact exchange, chat, or unrelated features in this milestone.

Testing:
- Add or update tests for the behavior actually implemented.
- Run the relevant Gradle build and tests.
- Report exact commands and results.
- Explain any test not run and why.

Stop when the approved M1 scope is complete. Do not proceed to M2 automatically.
```

## 4. Reusable prompt for one feature at a time

Copy this for each feature after the milestone plan has been approved.

```text
Implement one UPAHAR feature only.

FEATURE:
[Write the exact feature name, e.g. “Create a gift listing with 1–5 photos”.]

AUTHORITATIVE REFERENCES:
- Product behavior and acceptance criteria: UPAHAR_PRD.md
- Visual styling: UPAHAR_DESIGN.md
- Screen layout: the relevant Stitch screenshot(s)

Before coding:
1. Summarize the user story and acceptance criteria from the PRD.
2. Identify required UI states.
3. Identify ViewModel, domain, repository, Firebase, and security changes.
4. Identify tests required.
5. List files you plan to modify.
6. Report conflicts or missing backend contracts. Do not invent them.

Then implement only this feature.

Rules:
- Native Kotlin and Jetpack Compose. No web/React implementation.
- Do not add unrelated features.
- Do not change the product state machine.
- Do not trust client-side checks for authorization.
- Do not expose private contact or exact location.
- Use the shared design tokens and reusable components.
- Do not use fake data as if it came from Firebase.
- Preserve existing working functionality.

After coding:
1. Run build and relevant tests.
2. Report exact commands and results.
3. List changed files.
4. List known limitations and remaining work.
5. Stop. Wait for my review before starting another feature.
```

## 5. Prompt for UI implementation from a Stitch screenshot

Use one screen at a time. Attach the corresponding screenshot.

```text
Implement this UPAHAR screen as a native Jetpack Compose screen.

Use the attached screenshot as a visual reference, not as source code. Use UPAHAR_DESIGN.md for colors, typography, spacing, shapes, and component rules. Use UPAHAR_PRD.md for behavior and privacy.

Target:
- Native Kotlin + Jetpack Compose + Material 3.
- Follow the current repository's theme and navigation conventions.
- Use reusable components where appropriate.
- Use real app state from the ViewModel interface. Do not create a fake production backend.
- Include loading, empty, error, and relevant status variants.
- Support narrow Android phones, large text, TalkBack, and 48dp touch targets.

First describe the screen structure and state model. Then implement only this screen and its previews/tests. Do not modify unrelated screens.
```

## 6. Prompt for code review and security review

```text
Review the current UPAHAR implementation against UPAHAR_PRD.md and UPAHAR_DESIGN.md.

Do not modify code yet.

Check:
1. Functional acceptance criteria.
2. Domain state machines and invalid transitions.
3. Firestore Rules and Storage Rules.
4. Cloud Function authorization and transaction/idempotency behavior.
5. Public/private data separation.
6. Mutual contact consent enforcement.
7. Owner-only handoff confirmation.
8. Location precision and privacy.
9. FCM payloads and logging for sensitive data.
10. UI states, accessibility, and design-token consistency.
11. Tests that are missing or too weak.
12. Unnecessary dependencies and out-of-scope features.

Classify each finding as Critical, High, Medium, or Low. For every finding, provide file/path and line reference where available, why it matters, and the smallest safe correction.

Do not edit files. End with a prioritized remediation plan.
```

## 7. What not to ask the AI

Avoid prompts such as:
- “Build the entire app from these documents.”
- “Make everything work perfectly.”
- “Create a modern marketplace UI.”
- “Use your best judgment for missing details.”
- “Generate all screens and backend in one go.”
- “Add whatever features make it more engaging.”

These prompts encourage scope expansion, invented behavior, and code that is difficult to test.

## 8. Recommended project sequence

| Stage | What you do | What the AI should deliver |
|---|---|---|
| 0 | Upload and review references | Product analysis, conflicts, architecture plan |
| M0 | Give access to the real repository | Repository audit; no code changes |
| M1 | Approve foundation tasks | Android foundation, auth, profile |
| M2 | Approve listings/discovery | Listing CRUD, image handling, radius discovery |
| M3 | Approve request lifecycle | Requests, owner selection, expiry, owner handoff |
| M4 | Approve contact workflow | Mutual consent, private contact access, notifications |
| M5 | Approve safety/release work | Reporting, blocking, deletion, accessibility, pilot readiness |

At each stage:
1. Review the AI's plan before code changes.
2. Work on one coherent task.
3. Build and test locally in Android Studio.
4. Review the diff.
5. Commit the working milestone to Git.
6. Only then move on.

## 9. Important tool boundary

Google AI Studio is useful for Gemini-assisted analysis, prompt iteration, and code generation. Do not assume that a generated preview or web project is a native Android app. UPAHAR's target is Kotlin + Jetpack Compose. If the selected AI Studio workflow produces React, HTML, or a browser-only app, treat that as a prototype/reference—not the production Android implementation.

Use Android Studio to open, build, run, debug, and test the Android project. Use a repository-aware coding environment for edits that require reliable access to local Gradle files, source code, Firebase configuration, and Git history.

Never upload service-account private keys, signing keys, production secrets, or unrestricted credentials to a prompt.
