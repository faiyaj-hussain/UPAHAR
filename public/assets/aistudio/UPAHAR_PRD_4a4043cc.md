# UPAHAR --- Product Requirements Document (PRD)

**Product name:** UPAHAR (उपहार --- Gift)\
**Document version:** 2.0 --- Consolidated MVP Specification\
**Product type:** Community-first, hyperlocal free-gifting Android
application\
**Primary platform:** Android\
**Primary implementation:** Kotlin, Jetpack Compose, Firebase\
**Audience:** Product owner, student developer, Codex, Antigravity, and
other AI coding agents\
**Status:** Ready for implementation planning; repository and Firebase
configuration must be audited before code changes.

------------------------------------------------------------------------

## 0. How to use this document

This is the single source of truth for the UPAHAR MVP. It consolidates
the original project specification and the product decisions made
afterward.

When this document conflicts with an older README, task list, code
comment, or previous PRD, follow this document unless the product owner
explicitly approves a change.

### Evidence labels

-   **Decision:** Explicitly chosen product direction.
-   **Requirement:** Must be implemented for MVP acceptance.
-   **Proposed implementation:** Recommended technical approach; an
    agent may improve it if the behavior and constraints remain intact.
-   **Assumption:** Not yet validated through user research.
-   **Deferred:** Intentionally excluded from MVP.

### Important implementation rule

Do not build the whole application in one large code-generation pass.
Implement one milestone at a time, run tests, inspect the diff, and keep
the app buildable after each milestone. An AI agent must not silently
expand scope, replace the stack, weaken security rules, or invent
product behavior.

------------------------------------------------------------------------

# 1. Product overview

## 1.1 Vision

UPAHAR helps people in the same local community give away usable items
to people who need them, without selling, bargaining, or paying.

The product should make it easy to:

1.  Publish an item that is free.
2.  Discover free items within a chosen distance.
3.  Request an item with a short note.
4.  Let the owner choose one recipient.
5.  Exchange contact details only after both people consent.
6.  Arrange pickup outside the app.
7.  Let the owner mark the item as given.

The product exists to support a real community service, not to become a
social network or a commercial marketplace.

## 1.2 Problem

People often keep usable books, clothes, electronics, furniture, and
household items unused or throw them away because giving them away is
inconvenient.

Existing informal group chats can make this difficult because:

-   Posts become buried in message history.
-   Photos and item details are not organized.
-   People cannot reliably tell whether an item is still available.
-   Requests and recipient selection are difficult to track.
-   Sharing a personal phone number too early creates privacy concerns.
-   There is no structured report/block workflow.

UPAHAR provides a focused listing, request, selection, and handoff
workflow.

## 1.3 Product principles

1.  **Giving is always free.** No buying, selling, bidding, payments,
    tips, boosts, or paid placement.
2.  **Local first.** Nearby items should be easier to discover than
    distant items.
3.  **Privacy by default.** Do not expose phone numbers, email
    addresses, exact home addresses, or precise live location publicly.
4.  **Owner controls selection.** A requester does not automatically
    reserve an item.
5.  **Consent before contact exchange.** Both parties must agree before
    either can view the other's contact details.
6.  **Simple coordination.** The MVP does not need an in-app chat
    system.
7.  **Backend-enforced security.** Hiding a button in the UI is not
    authorization.
8.  **Low operating cost.** Prefer managed Firebase services and avoid
    paid search, maps, and chat providers.
9.  **Build for a student-maintained project.** Favor understandable
    architecture, testability, and small modules over enterprise
    complexity.

## 1.4 Target users

These personas are working assumptions, not validated research.

  -----------------------------------------------------------------------
  Persona                 Need                    Main workflow
  ----------------------- ----------------------- -----------------------
  Giver / owner           Give a usable item to   Create listing → review
                          someone nearby          requests → select
                                                  recipient → exchange
                                                  contact → hand off

  Recipient / requester   Find a useful free item Browse → inspect item →
                          nearby                  request → wait →
                                                  consent to contact
                                                  exchange → collect

  Moderator / operator    Respond to abuse and    Review reports →
                          unsafe activity         investigate → take
                                                  action
  -----------------------------------------------------------------------

## 1.5 Primary launch strategy

**Decision:** Start with a small community pilot rather than trying to
attract a large, geographically broad audience immediately.

**Assumption:** Hetauda, Nepal, is a possible initial pilot area. The
exact launch wards/neighborhoods, community partners, and pilot size
have not yet been validated.

The product should work in any supported area; do not hard-code
Hetauda-specific logic.

------------------------------------------------------------------------

# 2. Goals, non-goals, and success criteria

## 2.1 MVP goals

-   Users can sign in with Google.
-   Users can create, edit, and remove free-item listings.
-   Listings contain 1--5 compressed photos and useful details.
-   Users can discover listings within a selected radius.
-   Users can filter by category and search by keyword.
-   Users can request an available item with a short note.
-   The owner can select one recipient, decline requests, or release a
    reservation.
-   The selected recipient and owner can mutually consent to exchange
    contact details.
-   Contact details remain private until the exchange is authorized.
-   The owner can confirm that the item was handed over.
-   Users can report and block other users.
-   Users can delete their account.
-   Core workflows and authorization rules are covered by automated
    tests.
-   The app remains usable on ordinary Android devices and unstable
    mobile networks.

## 2.2 Non-goals for MVP

Do not implement these in the first release:

-   Integrated chat, inbox, message threads, read receipts, or typing
    indicators.
-   Buying, selling, bargaining, payment, tips, or paid boosts.
-   SMS OTP authentication.
-   Public exact addresses or public precise GPS tracking.
-   Background location tracking.
-   Interactive maps or paid Google Maps/Places APIs.
-   Paid search services such as Algolia or hosted Typesense.
-   Third-party chat or masked-call providers.
-   AI-generated listings.
-   Social feeds, likes, followers, comments, leaderboards, or
    gamification.
-   iOS application.
-   Multi-item bulk posting.
-   Complex admin dashboard.
-   Dual-party handoff confirmation.
-   Automated identity verification or background checks.

## 2.3 Success metrics

Do not invent targets before the pilot. Record baselines first.

  -----------------------------------------------------------------------
  Metric                              Definition
  ----------------------------------- -----------------------------------
  Listing completion rate             Published listings / listing
                                      creation attempts

  Request conversion                  Listings receiving at least one
                                      valid request / available listings

  Handoff completion rate             Items marked given / items that
                                      were reserved

  Time to first request               Median time between publishing and
                                      first valid request

  Contact exchange completion         Contact exchanges reaching ready /
                                      exchanges started

  Listing freshness                   Percentage of visible available
                                      listings updated within the chosen
                                      freshness window

  Reports per 100 active listings     Safety signal; investigate trends,
                                      do not optimize by suppressing
                                      reports

  Crash-free sessions                 Sessions without an application
                                      crash

  Monthly operating cost              Actual Firebase and related service
                                      cost
  -----------------------------------------------------------------------

A successful pilot is not defined only by downloads. The strongest
signal is real items successfully reaching recipients.

------------------------------------------------------------------------

# 3. Platform and technology decisions

## 3.1 Required stack

  -----------------------------------------------------------------------
  Layer                   Technology              Purpose
  ----------------------- ----------------------- -----------------------
  Platform                Android                 Initial client

  Language                Kotlin                  Application logic

  UI                      Jetpack Compose +       Native interface
                          Material 3              

  Architecture            MVVM + repository       Separation of UI and
                          pattern                 data

  Async/state             Kotlin Coroutines +     Reactive state
                          Flow / StateFlow        

  Dependency injection    Hilt                    Dependency management

  Navigation              Navigation Compose with Screen navigation
                          typed routes where      
                          supported               

  Authentication          Firebase                User identity
                          Authentication, Google  
                          sign-in through         
                          Credential Manager      

  Database                Cloud Firestore         Profiles, listings,
                                                  requests, contact
                                                  consent, reports

  Image storage           Firebase Cloud Storage  Listing and profile
                                                  images

  Trusted backend         Firebase Cloud          Privileged workflows,
                          Functions               notifications, cleanup

  Push                    Firebase Cloud          Request and status
                          Messaging               notifications

  Local persistence       Firestore offline       Offline support and
                          cache; DataStore only   settings
                          for small preferences   

  Image loading           Coil 3                  Image display and
                                                  caching

  Tests                   JUnit, coroutine test   Quality and security
                          tools, Compose UI       
                          tests, Firebase         
                          Emulator Suite          

  CI                      GitHub Actions          Build and test
                                                  automation
  -----------------------------------------------------------------------

Use compatible stable dependency versions at implementation time. Do not
blindly copy version numbers from an old specification. Verify official
release notes and compatibility before changing Gradle files.

## 3.2 Architecture

Use a modular but not over-engineered architecture.

``` text
Android App
│
├── Presentation
│   ├── Compose screens
│   ├── UI components
│   ├── Navigation
│   └── ViewModels (StateFlow<UiState>)
│
├── Domain
│   ├── Models
│   ├── Repository interfaces
│   ├── Use cases
│   └── State-transition rules
│
└── Data
    ├── Firebase repository implementations
    ├── DTO / document mapping
    ├── Authentication
    ├── Firestore
    ├── Storage
    └── Cloud Functions client

Firebase
├── Authentication
├── Firestore
├── Cloud Storage
├── Cloud Functions
└── FCM
```

### Architecture rules

-   Compose screens render state and send user actions; they do not
    contain Firebase business logic.
-   ViewModels expose immutable `StateFlow<UiState>`.
-   Repositories isolate Firebase SDK access.
-   Use cases hold multi-step business operations when they improve
    clarity.
-   Keep Firestore document models separate from UI models.
-   Map Firebase exceptions into understandable application errors.
-   Use transactions or trusted Cloud Functions for operations that must
    be atomic or privileged.
-   Do not create microservices, a custom API server, Redis, Kubernetes,
    or a complex event bus for this MVP.

------------------------------------------------------------------------

# 4. Core user experience and navigation

## 4.1 Main navigation

**Decision:** Three bottom-navigation destinations.

1.  **Home** --- discover nearby gifts.
2.  **Activity** --- My Gifts, My Requests, and request status.
3.  **Profile** --- profile, contact settings, blocked users, safety,
    and account actions.

A prominent **Give** floating action button opens Create Listing.

There is no Chat tab.

The bottom navigation may be hidden on sign-in, item detail, create/edit
listing, request review, contact exchange, report, and other focused
full-screen flows.

## 4.2 Main screen map

``` mermaid
flowchart TD
    A[App Launch] --> B{Authenticated?}
    B -- No --> C[Google Sign-In]
    B -- Yes --> D[Home]
    C --> D
    D --> E[Nearby Feed]
    D --> F[Search and Category Filter]
    E --> G[Item Detail]
    F --> G
    D --> H[Give FAB]
    H --> I[Create Listing]
    G --> J[Request Item]
    J --> K[My Requests]
    D --> L[Activity]
    L --> M[My Gifts]
    L --> K
    M --> N[Incoming Requests]
    N --> O[Select / Decline / Release]
    O --> P[Contact Consent]
    K --> P
    P --> Q[Contact Details Available]
    Q --> R[Call / SMS / WhatsApp Outside App]
    R --> S[Owner Confirms Handoff]
    D --> T[Profile]
    T --> U[Edit Profile / Contact Settings]
    T --> V[Blocked Users / Reports / Delete Account]
```

## 4.3 General UI requirements

-   Use Material 3 components and a consistent design system.
-   Support system light/dark themes.
-   Support Android font scaling and screen readers.
-   Maintain minimum 48dp touch targets.
-   Provide loading, empty, offline, error, and retry states.
-   Do not show fake content as if it were real listings.
-   Do not display raw Firebase errors to users.
-   Use clear status labels: Available, Reserved, Given, Removed.
-   Use clear request labels: Pending, Selected, Declined, Cancelled,
    Completed, Expired.
-   Do not use color alone to communicate status.

## 4.4 Visual direction

Use a calm, accessible, community-oriented design.

Suggested initial palette:

  Role                Color
  ------------------- -----------
  Primary             `#0F766E`
  Primary container   `#CCFBF1`
  Secondary accent    `#D97706`
  Background          `#F8FAFC`
  Main text           `#0F172A`
  Secondary text      `#475569`
  Error/destructive   `#B91C1C`
  Success             `#15803D`

These are starting tokens, not a substitute for contrast testing. Verify
WCAG AA contrast for text and controls. Use system typography initially;
keep all UI text in Android string resources so Nepali localization can
be added later.

------------------------------------------------------------------------

# 5. Feature requirements

## F1. Authentication and account lifecycle

**Priority:** P0

### User stories

-   As a user, I can sign in with my Google account.
-   As a returning user, I can reopen the app without signing in every
    time.
-   As a user, I can sign out.
-   As a user, I can request account deletion.

### Requirements

1.  Unauthenticated users can access only the authentication flow and
    public legal information.
2.  Use Google sign-in with Android Credential Manager and Firebase
    Authentication.
3.  On first successful authentication, create `users/{uid}` with safe
    defaults.
4.  Returning users load their profile and account status.
5.  Suspended or disabled users must not be allowed to perform
    restricted writes.
6.  Sign-out clears the local authenticated session and returns to the
    auth gate.
7.  Account deletion must be initiated in-app and supported by a
    documented web deletion route if required by current Play policy.
8.  Account deletion must be handled by a trusted backend function, not
    a client-side sequence that can stop halfway.

### Initial profile fields

-   `uid`
-   `displayName`
-   `photoUrl`
-   `areaLabel`
-   `createdAt`
-   `updatedAt`
-   `givenCount`
-   `receivedCount`
-   `status` (`active`, `suspended`, `deletion_pending`)

Do not store a publicly readable email address or phone number in this
document.

### Acceptance criteria

-   Successful sign-in creates or loads exactly one profile for the
    Firebase UID.
-   Cancelled sign-in returns to a stable sign-in state.
-   Offline or network failure shows retry guidance.
-   Client cannot set its own counters or change itself to an active
    status after suspension.
-   Sign-out prevents access to authenticated screens.
-   Account deletion handles active listings, requests, contact records,
    images, tokens, and Auth identity according to the deletion policy.

------------------------------------------------------------------------

## F2. User profile and private contact settings

**Priority:** P0

### Profile screen

Display:

-   Profile photo.
-   Display name.
-   General area label.
-   Number of gifts given.
-   Number of gifts received.
-   Edit Profile.
-   Contact Settings.
-   Blocked Users.
-   Safety information.
-   Sign Out.
-   Delete Account.

### Contact settings

The user may add or update a phone number for off-app coordination.

Requirements:

1.  Phone number is optional for general app usage.
2.  Contact exchange cannot become ready unless both parties have a
    usable contact method.
3.  Normalize stored phone numbers to E.164 format where possible. For
    Nepal, validate `+977` numbers without assuming every user is in
    Nepal.
4.  Let the user choose the preferred handoff contact action: phone
    call, SMS, or WhatsApp, depending on what the device supports.
5.  Explain clearly that a phone number becomes visible to the other
    party only after both parties consent to the specific selected
    request.
6.  Provide a way to remove or update the contact number.
7.  Do not expose phone numbers in public profile, item, or request
    documents.

### Acceptance criteria

-   Public profile reads never return the private phone number.
-   A user can use the app without adding a phone number, but cannot
    complete contact exchange until a valid contact method is
    configured.
-   A user can update contact details without changing their public
    profile.
-   The app clearly explains the consequences before saving a contact
    number.

------------------------------------------------------------------------

## F3. Create, edit, and remove a gift listing

**Priority:** P0

### User story

As a giver, I can publish an item I no longer need so someone nearby can
request it for free.

### Required listing fields

  -------------------------------------------------------------------------
  Field                                     Required Rules
  --------------------- ---------------------------- ----------------------
  Title                                          Yes 3--80 characters

  Description                                    Yes 10--1,000 characters

  Category                                       Yes Must reference an
                                                     active seeded category

  Condition                                      Yes `new`, `like_new`,
                                                     `good`, `fair`,
                                                     `needs_repair`

  Photos                                         Yes 1--5 images

  Area label                                     Yes General
                                                     neighborhood/area, not
                                                     street address

  Approximate location      Yes for radius discovery Coarse
                                                     coordinates/geohash;
                                                     never exact pickup
                                                     address

  Status                           System-controlled Initially `available`
  -------------------------------------------------------------------------

### Photo requirements

-   Use Android Photo Picker; camera support is optional for MVP.
-   Allow 1--5 images.
-   Compress on-device before upload.
-   Target a maximum edge of approximately 1080 pixels.
-   Use WebP or JPEG based on compatibility and image quality.
-   Maximum uploaded file size: 5 MB per image.
-   Validate MIME type and file size in Storage Rules.
-   Show upload progress and retry failed images.
-   Do not publish a listing until all required images have uploaded
    successfully.
-   Avoid orphaned images when a listing creation flow is cancelled or
    fails; clean them up safely.

### Listing behavior

-   Owner can edit title, description, category, condition, photos, and
    area label.
-   Owner can soft-remove their listing.
-   Hard deletion of listing documents is not permitted from the client.
-   A listing cannot be edited into an invalid state or moved backwards
    from `given`.
-   If a reserved listing is removed, all active requests and
    contact-exchange permissions must be closed safely.

### Acceptance criteria

-   Invalid forms cannot publish.
-   A listing contains at least one valid image.
-   Double-tapping Publish does not create duplicate listings.
-   Upload failure does not create a visible incomplete listing.
-   Only the owner can edit or remove a listing.
-   Removed and given listings do not appear in the available feed.

------------------------------------------------------------------------

## F4. Nearby discovery, radius, categories, and keyword search

**Priority:** P0

### Product decision: radius-based discovery

The feed is centered on the user's selected/current approximate location
and filters listings by a selected radius.

Suggested radius options:

-   1 km
-   3 km
-   5 km
-   10 km
-   20 km
-   Entire supported area

The default radius should be configurable and may be 5 km for the first
pilot. Do not assume that this is the final user-research result.

### Location behavior and privacy

1.  Request location only when the user chooses to use nearby discovery
    or changes their search center.
2.  Request foreground/while-in-use location only. No background
    location permission.
3.  Provide a manual area-selection fallback if location permission is
    denied or location is unavailable.
4.  Do not store raw GPS history.
5.  Do not expose exact home coordinates or exact pickup addresses.
6.  Store only an approximate listing coordinate and geohash sufficient
    for radius filtering.
7.  Round or otherwise coarsen coordinates before storing them. A
    starting proposal is approximately three decimal places, but test
    the privacy/accuracy trade-off before release.
8.  Show an area label such as neighborhood, chowk, or ward where
    available.
9.  Do not display a precise pin or exact distance that implies more
    accuracy than the stored location supports.
10. The owner and recipient arrange the exact meeting point outside the
    public listing flow.

### No paid map requirement

The MVP does not need an interactive map. It can use the device's
foreground location provider to obtain a location fix and use a manual
area fallback. A map SDK or paid Maps API must not be added unless
separately approved.

### Radius search implementation

Firestore does not natively execute arbitrary circular-distance queries.
Use a geospatial candidate-search strategy:

1.  Convert the search center and radius into the required geohash range
    bounds.
2.  Query all candidate geohash ranges.
3.  Merge and deduplicate candidate listings.
4.  Calculate actual distance with the Haversine formula.
5.  Remove candidates outside the requested radius.
6.  Sort remaining results by distance or the chosen feed ordering.
7.  Paginate carefully; do not silently omit nearby results at geohash
    range boundaries.

Use a maintained geohash implementation or a small well-tested
implementation. The agent must document the library/algorithm selected
and test boundary cases. Never use only the current geohash cell;
adjacent cells/ranges are required.

### Discovery behavior

-   Default feed shows available listings within the selected radius.
-   Users can change radius.
-   Users can filter by category.
-   Users can search by keyword.
-   Feed supports pagination, pull-to-refresh, loading, empty, offline,
    and error states.
-   Hide listings from users blocked by the current user and users who
    have blocked the current user.
-   Do not claim the search is full-text search. MVP keyword search is
    token-based.

### Keyword search limitations

Use normalized lowercase tokens and Firestore-supported queries. Search
may match one primary token and refine locally where possible. Clearly
handle multi-word queries. Do not promise typo tolerance, stemming,
synonyms, or relevance ranking.

### Acceptance criteria

-   Results outside the selected radius are excluded after exact
    distance calculation.
-   Listings near geohash cell boundaries are not incorrectly omitted.
-   Permission denial does not make the rest of the app unusable.
-   Manual area selection works without a map provider.
-   No exact user coordinates or address are visible in public UI.
-   Feed pagination does not repeatedly return the same items.
-   Search and category filters can be cleared independently.

------------------------------------------------------------------------

## F5. Request an item

**Priority:** P0

### User story

As a recipient, I can request an available item and explain briefly why
I need it.

### Requirements

-   Only authenticated active users can request an item.
-   The owner cannot request their own listing.
-   A user can have only one active request per item.
-   Use deterministic request ID: `{itemId}_{requesterId}`.
-   Request note is required, 10--300 characters.
-   A request can be created only if the item is `available`.
-   A request does not automatically reserve the item.
-   The owner receives an in-app activity update and push notification
    when appropriate.
-   The requester can cancel a pending request.
-   A blocked relationship prevents request creation.

### Request statuses

-   `pending`
-   `selected`
-   `declined`
-   `cancelled`
-   `completed`
-   `expired`

### Acceptance criteria

-   Duplicate requests are prevented.
-   The requester cannot change owner-controlled fields.
-   The owner cannot select a requester who is no longer eligible.
-   A request cannot be created for removed, given, or reserved items.
-   Request creation is protected against concurrent attempts and
    duplicate network retries.

------------------------------------------------------------------------

## F6. Owner reviews requests and selects a recipient

**Priority:** P0

### Owner actions

For each available listing, the owner can:

-   View incoming pending requests.
-   View requester display name and public profile information.
-   Select exactly one recipient.
-   Decline a pending request.
-   Remove the listing.
-   Release a reservation only through the defined release/cancellation
    workflow.

The owner must not see the requester's private phone number before
mutual contact consent.

### Selection behavior

Selection must be atomic:

1.  Confirm the item is still `available`.
2.  Confirm the selected request is `pending`.
3.  Confirm neither party blocks the other.
4.  Set item status to `reserved`.
5.  Set `selectedRequestId` and `selectedRecipientId`.
6.  Set selected request status to `selected`.
7.  Close or decline other pending requests according to the chosen
    product rule.
8.  Set a reservation expiry timestamp.
9.  Record server timestamps.

Use a Firestore transaction or trusted Cloud Function. Do not perform
these writes as unrelated client writes.

### Reservation expiry

**Requirement:** A selected reservation must not remain reserved
forever.

Proposed initial policy:

-   Reservation expiry: 72 hours after selection.
-   Owner may release earlier.
-   Requester may cancel after selection.
-   On expiry, the reservation is released safely and the item becomes
    available again if it has not been removed or given.
-   Expiry processing must be idempotent and server-authoritative.

The 72-hour value is a configurable product assumption and should be
adjustable without changing the state model.

### Cancellation/release rules

-   Requester can cancel their own pending or selected request.
-   If the selected requester cancels, the selected request becomes
    `cancelled`, contact exchange closes, and the item returns to
    `available` if still eligible.
-   The owner may release a selected reservation. The selected request
    becomes `cancelled` or a dedicated `released` status if the
    implementation chooses to add one; do not reuse `pending` after
    selection.
-   Other previously declined requests do not automatically become
    pending again. The owner can invite/review another eligible person
    in a later version; for MVP, a new request may be created only if
    the product rules allow it after the item becomes available.
-   All transitions must be validated by backend rules/functions.

### Acceptance criteria

-   Concurrent owner selection attempts cannot select two recipients.
-   Only the owner can select, decline, or release.
-   A requester cannot mark themselves selected or completed.
-   Expiry and cancellation cannot leave an item permanently reserved.
-   The app displays clear reservation status and expiry information.

------------------------------------------------------------------------

## F7. Mutual-consent contact exchange

**Priority:** P0

### Product decision

There is no integrated chat in MVP.

After the owner selects a recipient, both people separately consent to
share their contact details. Only after both consent can each party view
the other's configured contact information and continue using the
phone's call, SMS, or WhatsApp app.

### Why this design

-   Avoids building and maintaining chat infrastructure.
-   Avoids exposing phone numbers on public profiles or listings.
-   Keeps communication familiar and outside the app.
-   Gives both parties control over whether contact details are
    revealed.

### Flow

``` mermaid
sequenceDiagram
    actor Owner
    actor Recipient
    participant App
    participant Backend
    participant PrivateData as Private Contact Data

    Owner->>App: Select recipient
    App->>Backend: Create/initialize contact exchange
    Owner->>App: Consent to share contact
    App->>Backend: Record owner's consent
    Recipient->>App: Consent to share contact
    App->>Backend: Record recipient's consent
    Backend->>Backend: Validate selected request, item, blocks, and both consents
    Backend-->>App: Exchange becomes ready
    App->>PrivateData: Authorized read of other party's contact
    App->>Owner: Show recipient contact
    App->>Recipient: Show owner contact
    Owner->>Recipient: Call / SMS / WhatsApp outside app
    Owner->>App: Confirm handoff
```

### Requirements

1.  Contact exchange exists only for the selected request.
2.  Both owner and selected recipient must consent independently.
3.  Consent for one request does not authorize contact access for
    another request.
4.  A user can withdraw consent before the exchange becomes ready.
5.  Contact exchange cannot become ready if the request is no longer
    selected, the item is no longer reserved, either account is
    suspended, or a block exists.
6.  The backend, not the client, validates both consents and finalizes
    exchange status.
7.  Private contact data is stored separately from public user
    documents.
8.  The contact-sharing document stores consent state and references,
    not raw phone numbers.
9.  Contact access is allowed only to the two participants for that
    exact selected request after status becomes `ready`.
10. If either party has not configured a contact number, show a clear
    setup action.
11. If a user has not consented, show `Waiting for the other person` or
    `Consent not given`; do not reveal contact details.
12. Provide buttons that launch supported external actions: `tel:`,
    `sms:`, or a WhatsApp deep link. Validate and encode phone numbers
    safely.
13. If WhatsApp is unavailable, provide call/SMS fallback.
14. Do not automatically send messages or call anyone.
15. Once a phone number has been revealed, the app cannot guarantee that
    the other party will not copy, screenshot, or share it. Explain this
    limitation before consent.

### Contact exchange states

-   `not_started`
-   `waiting_for_consent`
-   `ready`
-   `closed`
-   `revoked`

State transitions must be monotonic where appropriate. A ready exchange
must close when the request is cancelled, expired, completed, removed,
or invalidated. Closing access does not erase information already seen
or copied by a user.

### Acceptance criteria

-   Neither participant can read the other's private contact before both
    consent.
-   A forged client-side `bothConsented=true` value cannot grant access.
-   A user cannot consent on behalf of the other participant.
-   Non-participants cannot read consent or contact data.
-   Blocked users cannot start or continue a contact exchange.
-   Contact exchange closes when the selected request becomes invalid.
-   The UI explains that contact details leave the app's privacy
    boundary after disclosure.

------------------------------------------------------------------------

## F8. Handoff completion

**Priority:** P0

### Requirements

-   Only the listing owner can confirm handoff in MVP.
-   Owner sees a confirmation dialog before marking the item given.
-   On confirmation, item status becomes `given` and selected request
    becomes `completed`.
-   The operation is atomic and idempotent.
-   Increment owner `givenCount` and recipient `receivedCount` through
    trusted backend logic, not direct client writes.
-   Close contact exchange after completion.
-   Given listings disappear from the available feed.
-   Keep enough non-sensitive history for Activity.

### Acceptance criteria

-   Non-owner cannot mark an item given.
-   Repeated taps/retries do not increment counters more than once.
-   Completed items cannot return to available.
-   A completed request cannot be selected again.

------------------------------------------------------------------------

## F9. Activity and notifications

**Priority:** P0

### Activity sections

-   **My Gifts:** listings created by the user, their status, and
    incoming requests.
-   **My Requests:** requests submitted by the user and their current
    status.
-   **Contact exchange:** consent status and next action for a selected
    request.

### Notifications

No chat notifications are needed.

Send notifications for relevant events:

-   New request received by owner.
-   Request selected or declined.
-   Selected request cancelled.
-   Reservation nearing expiry or expired, if implemented within cost
    limits.
-   Contact consent received / exchange ready.
-   Handoff completed.

Requirements:

-   Store FCM tokens per user/device.
-   Handle token refresh and invalid token cleanup.
-   Re-check account status and block relationships before sending.
-   Do not include phone numbers, private contact data, sensitive notes,
    or exact location in push payloads.
-   Notifications are best-effort; the in-app Activity screen remains
    the source of truth.
-   App must work if notification permission is denied.
-   Request notifications should not be duplicated by retries.

------------------------------------------------------------------------

## F10. Report, block, and moderation

**Priority:** P0

### Report

Users can report:

-   A user.
-   A listing.
-   A request or other supported interaction where necessary.

Report fields:

-   `reporterId`
-   `targetType`
-   `targetId`
-   `targetOwnerId`
-   `reason`
-   `note` (optional, limited length)
-   `status`
-   `createdAt`

Reason examples:

-   Spam or misleading listing.
-   Harassment or abusive behavior.
-   Unsafe or suspicious behavior.
-   Prohibited item.
-   Other.

Requirements:

-   A user cannot report themselves.
-   A report is write-only to the reporter; normal users cannot read,
    edit, or delete reports.
-   Duplicate report spam must be rate-limited or detected.
-   Reports must be reviewable by the authorized operator.
-   Do not claim that reports are actively moderated 24/7 unless that
    operation exists.

### Block

-   User A can block User B.
-   Blocking is enforced bidirectionally for relevant interactions.
-   Blocked users' listings are hidden from the blocker.
-   A blocked user cannot create a new request involving the blocker.
-   Contact exchange cannot proceed between blocked users.
-   Unblocking does not automatically reopen old requests or contact
    exchanges.
-   Users can view and unblock accounts they blocked.
-   Rules/functions must check both directions; client-side filtering
    alone is insufficient.

### Moderation operations

For MVP, an authorized operator may review reports using Firebase
Console or a tightly restricted internal workflow. Do not build a public
admin panel.

Define who is responsible for reviewing reports before public launch.
This is an operational launch gate, not a feature to assume away.

------------------------------------------------------------------------

# 6. Data model

The following is a proposed Firestore model. Exact field names may be
adjusted during implementation, but privacy boundaries and state
semantics must remain.

## 6.1 Public user profile

`users/{uid}`

``` json
{
  "displayName": "Example User",
  "photoUrl": "https://...",
  "areaLabel": "Example neighborhood",
  "createdAt": "server timestamp",
  "updatedAt": "server timestamp",
  "givenCount": 0,
  "receivedCount": 0,
  "status": "active"
}
```

Never put email, phone number, exact coordinates, home address, or
private contact preferences in this public document.

## 6.2 Private contact

`privateContacts/{uid}`

``` json
{
  "phoneE164": "+97798XXXXXXXX",
  "preferredMethod": "whatsapp",
  "updatedAt": "server timestamp"
}
```

Only the owner can create/update their private contact record. A
participant may read it only when a matching `contactShares/{requestId}`
document is `ready` and the caller is the other participant. Enforce
this with Firestore Rules and/or a trusted callable function. Test the
exact rule path in the Emulator Suite.

## 6.3 Item

`items/{itemId}`

``` json
{
  "ownerId": "uid",
  "ownerName": "Public display name snapshot",
  "ownerPhotoUrl": "https://...",
  "title": "Used programming textbook",
  "titleLower": "used programming textbook",
  "searchTokens": ["used", "programming", "textbook"],
  "description": "A usable textbook in good condition.",
  "categoryId": "books",
  "condition": "good",
  "areaLabel": "General neighborhood",
  "location": {
    "latitudeApprox": 27.4,
    "longitudeApprox": 85.0,
    "geohash": "..."
  },
  "photoUrls": ["https://..."],
  "status": "available",
  "selectedRequestId": null,
  "selectedRecipientId": null,
  "reservationExpiresAt": null,
  "requestCount": 0,
  "createdAt": "server timestamp",
  "updatedAt": "server timestamp"
}
```

The coordinates above are illustrative only. Do not copy them as real
launch coordinates.

The item location must be coarse/approximate. Do not store or expose the
exact pickup point. If more precise coordinates are needed internally
for a query, keep them in a restricted document and do not make them
readable to every signed-in user.

## 6.4 Request

`requests/{itemId_requesterId}`

``` json
{
  "itemId": "itemId",
  "itemTitle": "Used programming textbook",
  "itemPhotoUrl": "https://...",
  "ownerId": "ownerUid",
  "requesterId": "requesterUid",
  "requesterName": "Public display name snapshot",
  "message": "I need this for my semester course.",
  "status": "pending",
  "createdAt": "server timestamp",
  "updatedAt": "server timestamp"
}
```

Do not copy phone numbers or private contact details into request
documents.

## 6.5 Contact share

`contactShares/{requestId}`

``` json
{
  "requestId": "itemId_requesterId",
  "itemId": "itemId",
  "ownerId": "ownerUid",
  "requesterId": "requesterUid",
  "ownerConsent": false,
  "requesterConsent": false,
  "status": "waiting_for_consent",
  "createdAt": "server timestamp",
  "updatedAt": "server timestamp",
  "readyAt": null,
  "closedAt": null
}
```

Only each participant may change their own consent field. The backend
controls the final `status`, `readyAt`, and `closedAt`. Clients must not
write `status: ready`.

## 6.6 Categories

`categories/{categoryId}`

Fields:

-   `name`
-   `iconKey`
-   `sortOrder`
-   `active`

Seed a small initial catalog, for example:

-   Books & Study
-   Clothing
-   Electronics
-   Home & Kitchen
-   Furniture
-   Toys & Kids
-   Sports & Outdoor
-   Other

The catalog should be easy to update without an app release.

## 6.7 Blocks

`users/{uid}/blocks/{blockedUid}`

Fields:

-   `blockedUid`
-   `createdAt`

## 6.8 Reports

`reports/{reportId}`

Fields:

-   `reporterId`
-   `targetType`
-   `targetId`
-   `targetOwnerId`
-   `reason`
-   `note`
-   `status` (server/operator controlled)
-   `createdAt`

## 6.9 FCM tokens

`users/{uid}/fcmTokens/{tokenId}`

Fields:

-   `token`
-   `platform`
-   `updatedAt`

## 6.10 Indexes

Create only indexes required by actual queries. Likely candidates:

-   Items by `status + createdAt`.
-   Items by `status + categoryId + createdAt`.
-   Items by `status + geohash` or geohash range fields.
-   Items by `ownerId + createdAt`.
-   Requests by `ownerId + status + createdAt`.
-   Requests by `requesterId + createdAt`.
-   Contact shares by participant IDs/status only if required by a real
    query.

Document every composite index in `firestore.indexes.json`. Do not add
speculative indexes without a query.

------------------------------------------------------------------------

# 7. State machines and business invariants

## 7.1 Item lifecycle

``` mermaid
stateDiagram-v2
    [*] --> available
    available --> reserved: Owner selects recipient
    reserved --> given: Owner confirms handoff
    reserved --> available: Selected request cancelled / released / expired
    available --> removed: Owner removes
    reserved --> removed: Owner removes
    given --> [*]
    removed --> [*]
```

Rules:

-   `given` is terminal.
-   `removed` is terminal for the public listing.
-   Only owner or trusted backend may perform allowed transitions.
-   No client may directly set `reserved`, `given`, or selection fields
    without the validated workflow.
-   Every transition must be checked against the current stored state.

## 7.2 Request lifecycle

``` mermaid
stateDiagram-v2
    [*] --> pending
    pending --> selected: Owner selects
    pending --> declined: Owner declines
    pending --> cancelled: Requester cancels
    selected --> completed: Owner confirms handoff
    selected --> cancelled: Requester cancels / owner releases
    selected --> expired: Reservation expires
    declined --> [*]
    cancelled --> [*]
    completed --> [*]
    expired --> [*]
```

Do not transition `selected → pending`. If a selected request is
cancelled or expires, close it and release the item. This avoids
silently reactivating old requests.

## 7.3 Contact exchange lifecycle

``` mermaid
stateDiagram-v2
    [*] --> not_started
    not_started --> waiting_for_consent: Exchange initialized
    waiting_for_consent --> ready: Both participants consent
    waiting_for_consent --> revoked: Consent withdrawn
    waiting_for_consent --> closed: Request becomes invalid
    ready --> closed: Request completed/cancelled/expired/removed
    revoked --> [*]
    closed --> [*]
```

## 7.4 Global invariants

1.  An item has at most one selected request at a time.
2.  Only the item owner can select a recipient.
3.  Only the selected requester can consent as requester.
4.  Only the owner can consent as owner.
5.  A contact exchange belongs to exactly one request.
6.  No contact details are readable before exchange status is `ready`.
7.  A block relationship prevents new requests and contact exchange.
8.  A given item cannot become available again.
9.  Counters are server-maintained and idempotent.
10. All timestamps used for authorization and expiry are server
    timestamps.
11. Clients cannot assign themselves elevated roles or moderation
    status.
12. Every security-sensitive workflow must be tested against malicious
    client writes.

------------------------------------------------------------------------

# 8. Backend workflows and Cloud Functions

Use Cloud Functions only for trusted operations that cannot safely be
delegated to an untrusted client. Keep functions small, idempotent,
observable, and covered by tests.

Required or strongly recommended functions:

  -------------------------------------------------------------------------------
  Function                    Trigger/type            Responsibility
  --------------------------- ----------------------- ---------------------------
  `selectRecipient`           Callable                Validate
                                                      owner/request/item/blocks
                                                      and atomically reserve item

  `updateContactConsent`      Callable or carefully   Record the caller's own
                              ruled write + trigger   consent

  `finalizeContactExchange`   Trigger/callable        Verify both consents and
                                                      current eligibility; mark
                                                      exchange ready

  `closeContactExchange`      Trigger/callable        Close access when
                                                      request/item becomes
                                                      invalid

  `expireReservations`        Scheduled               Release expired
                                                      reservations safely

  `onRequestCreated`          Firestore trigger       Notify owner and update
                                                      request count idempotently

  `onRequestUpdated`          Firestore trigger       Notify relevant participant
                                                      of state change

  `completeHandoff`           Callable                Validate owner and
                                                      atomically complete
                                                      item/request/counters

  `deleteUserAccount`         Callable                Clean up user-owned data
                                                      and delete Auth identity

  `sendNotification`          Internal helper         Centralize FCM delivery and
                                                      invalid-token cleanup
  -------------------------------------------------------------------------------

### Function requirements

-   Validate Firebase Authentication identity.
-   Validate all input fields and document ownership.
-   Re-read authoritative documents inside transactions where needed.
-   Check account status and both directions of blocking.
-   Never trust client-supplied owner IDs or role claims without
    verification.
-   Make operations idempotent so retries do not double-count or
    duplicate side effects.
-   Use server timestamps.
-   Avoid putting private data in logs.
-   Return stable error codes that the app can map to user-facing
    messages.
-   Apply App Check where supported.
-   Keep secrets in managed secret configuration, not source control.

### Transaction boundaries

The following operations must be atomic:

-   Select recipient + reserve item + update selected request.
-   Cancel selected request + release item + close contact exchange.
-   Expire reservation + release item + expire request + close contact
    exchange.
-   Complete handoff + complete request + update counters exactly once.
-   Finalize contact exchange after verifying both consents and
    eligibility.

------------------------------------------------------------------------

# 9. Security and privacy requirements

Security is a release requirement, not a later polish task.

## 9.1 Firestore Rules

Rules must enforce:

-   Authenticated active users only for protected writes.
-   Owner-only listing edits.
-   Valid item and request transitions.
-   Requester-only cancellation of their own request.
-   Owner-only recipient selection and handoff completion through
    trusted workflows.
-   No client writes to counters.
-   No client writes to moderation status or privileged fields.
-   No non-participant reads of private contact exchange data.
-   Private contact reads only by owner or authorized exchange
    participant after `ready`.
-   No contact reads when blocked, suspended, cancelled, expired,
    completed, or removed if the policy closes access.
-   Reports are create-only for ordinary users.
-   Blocks are writable only by the blocking user.
-   No access to data belonging to a different user unless explicitly
    authorized.

Do not rely on client-side filtering or UI visibility as a security
control.

## 9.2 Storage Rules

-   Authenticated active users only.
-   Listing image path must be scoped to the owner and listing.
-   Validate image content type and maximum size.
-   Profile image path must be scoped to the user.
-   Deny arbitrary file uploads.
-   Prevent unauthorized overwrites and deletes.
-   Define cleanup behavior for removed listings and account deletion.

## 9.3 Location privacy

-   No background location.
-   No location history.
-   No exact pickup address in public listing data.
-   No precise map pin in MVP.
-   Use approximate coordinates/geohash only for discovery.
-   Show area labels, not street addresses.
-   Explain location use in permission rationale and privacy policy.

## 9.4 Contact privacy

-   Public profile and listing documents contain no phone number.
-   Private contact document is not readable by arbitrary signed-in
    users.
-   Mutual consent is request-specific.
-   Do not place phone numbers in FCM payloads, analytics, crash logs,
    or ordinary application logs.
-   Explain that once revealed, a phone number can be copied or shared
    outside the app.

## 9.5 Abuse prevention

-   App Check / Play Integrity where appropriate.
-   Rate-limit or detect repeated requests and reports.
-   Prevent duplicate requests.
-   Validate item ownership and request eligibility on backend.
-   Provide block and report tools from relevant screens.
-   Define an actual human report-review process before launch.

------------------------------------------------------------------------

# 10. Offline, performance, accessibility, and reliability

## 10.1 Offline behavior

-   Show cached listings where Firestore cache has them.
-   Show a visible offline indicator.
-   Do not falsely show a failed write as successful.
-   Allow safe retry for uploads and actions.
-   Disable or clearly explain actions that require online validation,
    such as selecting a recipient or finalizing contact exchange.
-   Do not queue privileged state transitions as blind client writes.

## 10.2 Performance

-   Paginate feed results; initial page target: 20 listings.
-   Use Coil caching.
-   Compress images before upload.
-   Avoid loading full-resolution images in feed cards.
-   Avoid unbounded listeners.
-   Detach listeners when screens/ViewModels no longer need them.
-   Avoid repeated reads caused by recomposition.
-   Measure query reads and Storage egress during pilot.

## 10.3 Accessibility

-   Minimum 48dp interactive targets.
-   Content descriptions for meaningful images and icons.
-   Correct semantic labels for status and actions.
-   Support system font scaling.
-   Sufficient contrast in light and dark modes.
-   Do not communicate state by color alone.
-   Respect system reduced-animation preferences.

## 10.4 Reliability

-   All loading operations have success/error outcomes.
-   All retryable operations are idempotent.
-   Handle app process death during image upload and form submission.
-   Prevent duplicate submissions.
-   Use stable IDs and server timestamps.
-   Record non-sensitive diagnostics for failures.

------------------------------------------------------------------------

# 11. Testing strategy and definition of done

## 11.1 Unit tests

At minimum:

-   Search token normalization.
-   Haversine distance calculation.
-   Geohash range candidate logic and boundary cases.
-   Item/request/contact state transitions.
-   Reservation expiry calculation.
-   Phone normalization and validation.
-   ViewModel loading/success/error states.
-   Idempotent counter logic where testable.

## 11.2 Firebase Emulator tests

Must test both allowed and denied operations.

Examples:

-   Unauthenticated user cannot create a listing.
-   Non-owner cannot edit/remove a listing.
-   User cannot forge item status or selected recipient.
-   User cannot request their own item.
-   Duplicate request is rejected.
-   Blocked user cannot request.
-   Non-owner cannot select recipient.
-   Two concurrent selections cannot reserve the same item for different
    users.
-   Requester cannot set owner consent.
-   Owner cannot set requester consent.
-   One consent alone cannot expose contact data.
-   Both consents can expose contact data only for the selected request.
-   Non-participant cannot read contact data.
-   Blocked users cannot access contact data.
-   Client cannot change counters.
-   Non-owner cannot complete handoff.
-   Repeated completion does not double-increment counters.
-   Expired reservation is safely released.
-   Suspended users cannot perform protected writes.
-   Reports cannot be read/modified by ordinary users.
-   Storage rejects oversized and non-image files.

## 11.3 UI tests

Cover:

-   Authentication gate.
-   Home loading/empty/error states.
-   Create listing validation.
-   Photo upload progress and failure.
-   Radius selection and permission denial.
-   Item detail and request flow.
-   Owner incoming requests and selection.
-   Mutual contact consent states.
-   Contact action fallback when WhatsApp is not installed.
-   Handoff confirmation.
-   Report/block flows.
-   Sign-out and account deletion confirmation.

## 11.4 Manual QA

Test on at least two physical Android devices or one physical device
plus a reliable emulator:

-   Owner and recipient accounts.
-   Concurrent requests.
-   Slow network and offline transitions.
-   Location permission denied.
-   No WhatsApp installed.
-   Notification permission denied.
-   App killed during upload.
-   User blocked after a request is created.
-   Reservation expires while app is closed.
-   Account deletion with active listings and requests.

## 11.5 Definition of done for each feature

A feature is not done merely because the screen exists.

It is done when:

1.  UI behavior is implemented.
2.  Loading, empty, error, and retry states exist.
3.  Domain validation exists.
4.  Backend authorization exists.
5.  Relevant unit tests pass.
6.  Relevant Emulator tests pass.
7.  No known critical security issue remains.
8.  App builds successfully.
9.  Documentation and setup instructions are updated.

------------------------------------------------------------------------

# 12. Milestones and implementation order

Build sequentially. Keep `main` buildable.

## M0 --- Repository and environment audit

**Starting status:** The original project notes report M0 as complete,
including a running four-tab scaffold, passing 10/10 earlier security
tests, and a successful debug build. These claims must be re-verified
against the current repository; do not assume they are still true.

Tasks:

-   Inspect repository structure and current Git status.
-   Read README, Gradle files, AndroidManifest, navigation, Firebase
    rules, Storage rules, tests, and existing screens.
-   Run the current build and tests before editing.
-   Identify existing code that conflicts with this PRD.
-   Record actual dependency versions and configuration.
-   Confirm Firebase project and emulator configuration.
-   Produce a short audit report and implementation plan.
-   Do not rewrite working code just to match an imagined architecture.

**Exit criteria:** Current baseline builds or known failures are
documented; no product code changed before the audit is reviewed.

## M1 --- Foundation, authentication, and profile

Tasks:

-   Align theme to Material 3 edge-to-edge / NoActionBar setup.
-   Configure dependency injection and typed navigation.
-   Add string resources.
-   Implement Google sign-in through Credential Manager and Firebase
    Auth.
-   Implement auth gate, session restoration, sign-out.
-   Create/read/update public profile.
-   Add private contact settings.
-   Add Firestore and Storage rules for profile boundaries.

**Exit criteria:** A user can sign in, see/edit their profile, save
private contact settings, and sign out. Rules and tests prove private
contact is not public.

## M2 --- Listings, images, and discovery

Tasks:

-   Seed categories.
-   Implement create/edit/remove listing.
-   Implement Photo Picker and image compression.
-   Upload images to Storage.
-   Implement feed pagination and item detail.
-   Implement location permission and manual area fallback.
-   Implement approximate listing location.
-   Implement geohash range search + Haversine filtering.
-   Implement radius and category filters.
-   Implement token-based keyword search.

**Exit criteria:** Two test accounts can publish and discover listings
within radius; boundary tests pass; no exact location is exposed.

## M3 --- Requests, selection, and reservation lifecycle

Tasks:

-   Implement request creation and cancellation.
-   Implement My Gifts and My Requests.
-   Implement incoming request list.
-   Implement trusted recipient selection.
-   Implement decline/release/cancel.
-   Implement reservation expiry.
-   Implement owner-only handoff completion.
-   Implement server-owned counters and idempotency.

**Exit criteria:** Concurrent selection and cancellation tests pass;
item and request states cannot diverge.

## M4 --- Mutual contact exchange and notifications

Tasks:

-   Implement contact-share record.
-   Implement independent owner and requester consent.
-   Implement backend validation/finalization.
-   Enforce private contact read authorization.
-   Add call/SMS/WhatsApp external intents.
-   Implement request/contact/handoff notifications.
-   Handle FCM token lifecycle and notification permission.

**Exit criteria:** Contact details are inaccessible before mutual
consent and inaccessible to non-participants; external app fallback
works; no chat feature exists.

## M5 --- Safety, deletion, polish, and pilot release

Tasks:

-   Implement report and block/unblock.
-   Verify bidirectional block enforcement.
-   Implement account deletion and data cleanup.
-   Complete accessibility and offline pass.
-   Add privacy policy and Play data disclosures.
-   Define report-review ownership.
-   Configure budget alerts and Firebase monitoring.
-   Run two-device QA and regression suite.
-   Prepare internal/closed testing release.

**Exit criteria:** Security, privacy, deletion, moderation operations,
build, and QA release gates pass.

------------------------------------------------------------------------

# 13. Cost and operations

## 13.1 Cost strategy

Use Firebase's current pricing page and actual usage metrics. Previous
estimates in the earlier PRD were assumptions, not measured bills, and
must not be treated as guarantees.

Requirements:

-   Use the lowest suitable Firebase configuration.
-   Confirm current Storage region pricing and free allowances before
    choosing a region.
-   Do not select a region solely because an old document called it
    Always Free.
-   Set billing budget alerts before public testing.
-   Monitor Firestore reads/writes, Storage usage/egress, Cloud
    Functions invocations, and FCM behavior.
-   Compress images and cache them.
-   Avoid unbounded real-time listeners.
-   Avoid paid Maps, search, and chat products.
-   Never promise the app will remain free at every scale.

## 13.2 Operational responsibilities

Before public launch, identify:

-   Who reviews reports.
-   How quickly reports are normally reviewed.
-   How suspended accounts are handled.
-   How prohibited or unsafe listings are removed.
-   How account deletion requests are monitored.
-   Who receives Firebase billing alerts.

These are operational responsibilities, not tasks that code alone can
solve.

------------------------------------------------------------------------

# 14. Risks and mitigations

  -----------------------------------------------------------------------
  Risk                    Impact                  Mitigation
  ----------------------- ----------------------- -----------------------
  Cold start: few         Users see an empty app  Start with a small
  listings                                        community pilot and
                                                  recruit givers first

  Low trust between       Handoff failure or      Mutual contact consent,
  strangers               safety incidents        public-place safety
                                                  guidance, report/block

  Location privacy        Users may feel exposed  Approximate location,
                                                  no background tracking,
                                                  no exact address

  Geospatial query        Missing or inaccurate   Geohash range tests +
  complexity              nearby results          Haversine filtering

  Firebase cost growth    Unexpected bill         Compression,
                                                  pagination, budgets,
                                                  usage monitoring

  Spam requests           Owner frustration       Duplicate prevention,
                                                  rate limits, blocking,
                                                  moderation

  Reservation never       Item remains            Expiry workflow and
  completed               unavailable             owner release

  Contact details copied  Privacy cannot be fully Explicit consent
  after disclosure        reversed                warning; reveal only
                                                  after both agree

  AI-generated code       Fragile app             Milestone workflow,
  inconsistency                                   tests, code review, no
                                                  giant code dump

  No moderator available  Reports remain          Do not launch publicly
                          unresolved              until a report owner is
                                                  assigned
  -----------------------------------------------------------------------

------------------------------------------------------------------------

# 15. Deferred roadmap

These are not MVP commitments.

## Possible v1.1

-   Nepali and English language toggle.
-   Offline listing drafts.
-   Pickup availability windows.
-   Low-bandwidth image mode.
-   More polished neighborhood/ward selection.
-   Shareable listing summaries.
-   Textbook/uniform tags if pilot users request them.
-   Safety tips and pickup checklist.
-   Notification preferences.
-   Basic moderation tooling.
-   Crash reporting and analytics after privacy review.

## Possible v2

-   Community donation drives.
-   Bulk item posting.
-   Wishlist / "looking for" alerts.
-   Optional map view if users demonstrate demand.
-   iOS client.
-   Other community features only after validating actual need.

Do not implement deferred features during MVP unless the product owner
explicitly changes scope.

------------------------------------------------------------------------

# 16. Open decisions and launch gates

These are genuinely unresolved; do not invent answers.

  -----------------------------------------------------------------------
  Decision                Current state           Required before
  ----------------------- ----------------------- -----------------------
  Exact pilot             TBD; Hetauda is a       Pilot
  neighborhoods / wards   possible pilot, not     
                          validated               

  Default radius          Proposed 5 km; validate M2 release
                          with pilot              

  Coordinate precision    Proposed approximately  M2 release
                          3 decimal places;       
                          privacy/accuracy test   
                          required                

  Reservation expiry      Proposed 72 hours       M3 release

  Report reviewer         Not assigned            Public launch

  Firebase project/region Must verify current     M1/M2
                          project and pricing     

  Whether phone contact   Proposed optional until M4
  is mandatory for owners an exchange is needed   

  Minimum Android version Verify current project  M1
                          and target audience     

  Current Play target API Verify at release time  M5
  requirement                                     
  -----------------------------------------------------------------------

A coding agent may implement configurable defaults for unresolved
product values, but must not pretend they have been validated.

------------------------------------------------------------------------

# 17. AI coding-agent execution contract

This section is intended for Codex, Antigravity, or another coding
agent.

## 17.1 First instruction: inspect, do not immediately code

Before modifying files:

1.  Inspect the full repository.
2.  Read the current project documentation.
3.  Check Git status and recent commits.
4.  Inspect Gradle configuration and dependency catalog.
5.  Inspect AndroidManifest and application setup.
6.  Inspect navigation and existing Compose screens.
7.  Inspect Firestore and Storage rules.
8.  Inspect Firebase Functions and emulator tests.
9.  Run the existing build and tests.
10. Report what already exists, what is broken, and what conflicts with
    this PRD.

Do not assume that a milestone is complete because an old note says so.

## 17.2 Work in small, reviewable tasks

For each milestone:

1.  State the exact goal.
2.  List files expected to change.
3.  Implement the smallest coherent slice.
4.  Run formatting/lint, unit tests, and build.
5.  Run Emulator tests for security-sensitive changes.
6.  Inspect the diff for unrelated edits and secrets.
7.  Summarize completed work and remaining issues.
8.  Stop at the milestone boundary for review.

Do not rewrite the entire application in one pass.

## 17.3 Non-negotiable constraints

-   Keep Kotlin + Jetpack Compose + Firebase unless the product owner
    approves a stack change.
-   Do not add integrated chat to MVP.
-   Do not add payments, selling, maps, background location, or paid
    services.
-   Do not expose private contact information.
-   Do not expose exact pickup locations.
-   Do not trust client-side authorization.
-   Do not let clients write counters or privileged statuses.
-   Do not remove or weaken existing security tests to make a build
    pass.
-   Do not commit credentials, service account keys, or unrestricted API
    keys.
-   Do not fabricate test results.
-   Do not silently change product requirements.
-   Do not add dependencies without explaining why they are needed.
-   Keep the project understandable to a solo BSc CSIT student
    developer.

## 17.4 Required agent response format

At the end of each task, report:

-   **Implemented:** Exact behavior added.
-   **Files changed:** Paths and purpose.
-   **Tests run:** Exact commands and actual outcomes.
-   **Security impact:** Rules/functions changed and tests covering
    them.
-   **Known issues:** Anything incomplete or uncertain.
-   **Next task:** One logically next implementation slice.

## 17.5 Suggested initial agent prompt

> Read the complete UPAHAR PRD before making changes. First perform the
> M0 repository audit only. Do not edit application code yet. Inspect
> the repository, current Git state, Gradle/dependencies,
> AndroidManifest, navigation, Compose screens, Firebase configuration,
> Firestore rules, Storage rules, Cloud Functions, and tests. Run the
> existing build and tests. Compare the actual repository against the
> PRD and produce a concise gap report with: (1) what already works, (2)
> what is missing, (3) what conflicts with the PRD, (4) security risks,
> (5) proposed milestone order, and (6) exact commands/results. Do not
> invent repository contents or claim tests passed unless you ran them.
> Wait for approval before implementing M1.

------------------------------------------------------------------------

# 18. MVP release checklist

The app is not ready for public release until all applicable items are
checked.

### Product

-   [ ] Google sign-in works.
-   [ ] Profile and private contact settings work.
-   [ ] Create/edit/remove listing works.
-   [ ] Photo upload and compression work.
-   [ ] Nearby radius discovery works.
-   [ ] Category and keyword filters work.
-   [ ] Request creation and cancellation work.
-   [ ] Owner selection, decline, release, and expiry work.
-   [ ] Mutual contact consent works.
-   [ ] Call/SMS/WhatsApp external actions work with fallback.
-   [ ] Owner can confirm handoff.
-   [ ] Activity and notifications work.
-   [ ] Report and block work.
-   [ ] Account deletion works.

### Security and privacy

-   [ ] Firestore rules tests pass.
-   [ ] Storage rules tests pass.
-   [ ] Private contact cannot be read before mutual consent.
-   [ ] Exact address and precise location are not public.
-   [ ] Block enforcement is backend-authoritative.
-   [ ] Suspended users cannot perform protected writes.
-   [ ] Counters and privileged states cannot be forged.
-   [ ] Account deletion cleans up relevant data.
-   [ ] Privacy policy and Play disclosures are accurate.

### Engineering

-   [ ] Debug/release builds pass.
-   [ ] Unit tests pass.
-   [ ] Emulator tests pass.
-   [ ] Critical UI tests pass.
-   [ ] Two-device manual QA passes.
-   [ ] Offline/error states are handled.
-   [ ] No secrets are committed.
-   [ ] Firebase budget alerts and monitoring are configured.
-   [ ] README setup instructions are current.

### Operations

-   [ ] Pilot area is selected.
-   [ ] Initial givers/listings are recruited.
-   [ ] Report reviewer is assigned.
-   [ ] Safety guidance is visible.
-   [ ] A process exists for suspended users and unsafe listings.

------------------------------------------------------------------------

# 19. Final product definition

UPAHAR MVP is a native Android application where people can give away
usable items to nearby community members.

A user signs in, publishes a free item with photos and an approximate
area, and other users discover it within a selected radius. A recipient
requests the item with a short note. The owner chooses one recipient.
Both people separately consent to share their contact details. Once both
consent, they can use their preferred phone, SMS, or WhatsApp
application to arrange pickup. The owner confirms the handoff in UPAHAR.

The MVP does not include in-app chat, payments, selling, maps,
background GPS, or a social network.

**The implementation priority is a secure, working end-to-end gifting
flow---not a large feature count.**
