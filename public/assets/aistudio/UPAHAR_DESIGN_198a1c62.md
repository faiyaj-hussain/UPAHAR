# UPAHAR — Product UI Design System

**Document:** `DESIGN.md`  
**Version:** 1.0  
**Status:** Official visual direction  
**Product:** UPAHAR — Hyperlocal free-gifting Android app  
**Platform:** Android · Kotlin · Jetpack Compose · Material 3

---

## 1. Design direction

UPAHAR should feel like a **trusted local community service**: welcoming, clear, practical, and safe.

The official logo is the source of the visual identity. Its green represents community and trust; its orange gift box and yellow highlights represent generosity and discovery. The app interface should translate those ideas into a restrained, modern product—not reproduce the detailed logo on every screen.

### Design principles

1. **Trust before decoration.** Make ownership, item condition, distance, request status, and contact permissions obvious.
2. **The gift is the hero.** Item photos and useful information receive more visual weight than branding.
3. **Calm, not childish.** Use the logo's bright colors as accents. Keep most surfaces neutral.
4. **One clear action per screen.** Primary actions must be easy to identify; secondary actions should not compete.
5. **Privacy is visible.** Never imply that a phone number, exact location, or private contact detail is public.
6. **Accessible by default.** Strong contrast, readable type, clear labels, and large touch targets are requirements.
7. **Consistent states.** Loading, empty, error, disabled, pending, and success states must be designed—not improvised.

### Visual keywords

`Warm` · `Trustworthy` · `Local` · `Minimal` · `Human` · `Practical` · `Smooth`

### What UPAHAR should not look like

- A shopping marketplace with price tags, carts, sales badges, or payment patterns.
- A social network with likes, follower counts, endless feeds, or engagement tricks.
- A childish charity poster with too many illustrations and saturated colors.
- A generic admin dashboard squeezed into a mobile screen.
- A glassmorphism/neon interface with low-contrast text and decorative blur.

---

## 2. Brand identity

### Official logo

Use the supplied official UPAHAR logo as the canonical brand asset. Do not redraw, recolor, crop, distort, or rearrange its elements.

The full lockup contains:
- Gift and giving-hands symbol.
- Community figures and location motif.
- UPAHAR wordmark.
- “Give freely. Receive meaningfully.” tagline.

**Use the full lockup** on onboarding, about/help, launch materials, and selected empty states where enough space exists.

**Use a symbol-only asset** for the Android launcher icon, compact app bar placement, and notification artwork. Create/export this as a separate brand asset; do not crop the full lockup automatically.

### Logo usage rules

- Preserve the original proportions and clear space.
- Keep it on a plain white or approved neutral background.
- Do not place text, buttons, or busy imagery over it.
- Do not use the full logo as a watermark behind content.
- Do not force the tagline into small layouts.
- Do not use the full lockup where it becomes unreadable.
- Minimum clear space: approximately the height of the wordmark's letter `U` around the lockup.
- Prefer the symbol-only mark when the available width is below approximately 180 dp.

### Brand voice

Use simple, respectful language.

| Prefer | Avoid |
|---|---|
| Give an item | Sell an item |
| Request this gift | Buy now |
| Choose recipient | Select customer |
| Arrange pickup | Checkout |
| Contact sharing | Reveal number |
| Given away | Order completed |
| Nearby gifts | Deals near you |

Never imply that a recipient is guaranteed to receive an item before the owner selects them.

---

## 3. Color system

The values below are the initial app color tokens, sampled/approximated from the supplied logo and adjusted into usable interface roles. Treat these as design tokens, not as a requirement to reproduce every pixel of the image.

### Core brand palette

| Token | Hex | Intended use |
|---|---:|---|
| `BrandGreen` | `#036232` | Main brand color, primary buttons, selected navigation |
| `BrandGreenDark` | `#024B27` | Pressed states, dark emphasis |
| `LeafGreen` | `#48A038` | Secondary brand accent, small illustrations |
| `GiftOrange` | `#F05A00` | Gift-related highlights, selected promotional accents |
| `WarmYellow` | `#FEB20F` | Small highlights, badges, illustration details |
| `White` | `#FFFFFF` | Cards and elevated surfaces |
| `Canvas` | `#F7F9F6` | Main app background |
| `SoftGreen` | `#EAF3EC` | Selected chips, soft status backgrounds |
| `SoftOrange` | `#FFF1E8` | Gift highlights and low-emphasis warm backgrounds |

### Neutral palette

| Token | Hex | Intended use |
|---|---:|---|
| `Ink` | `#17231C` | Main text |
| `InkSecondary` | `#59665E` | Supporting text |
| `InkMuted` | `#78837B` | Metadata and placeholders |
| `Outline` | `#DDE5DE` | Borders and dividers |
| `OutlineStrong` | `#B8C5BA` | Input borders and stronger separators |
| `Surface` | `#FFFFFF` | Cards, sheets, input surfaces |
| `SurfaceAlt` | `#F0F4F0` | Subtle grouped surfaces |
| `Disabled` | `#AAB5AC` | Disabled controls |

### Semantic colors

| Token | Hex | Meaning |
|---|---:|---|
| `Success` | `#237A45` | Completed, given, confirmed |
| `Warning` | `#A45D00` | Waiting, expiring, attention required |
| `Error` | `#B42318` | Failed, blocked, destructive action |
| `Info` | `#2563A6` | Informational messages |

Semantic color must never be the only way a state is communicated. Pair it with a label and, where useful, an icon.

### Color usage rules

- Use `BrandGreen` for the main CTA and selected navigation state.
- Use `GiftOrange` sparingly. It is an accent, not the default button color.
- Use `WarmYellow` only for small highlights; avoid yellow body text or large yellow surfaces.
- Use `Canvas` for the screen background and `Surface` for cards.
- Prefer borders over heavy shadows to separate content.
- Do not place small white text on `LeafGreen`, `GiftOrange`, or `WarmYellow` without checking contrast.
- Do not use color alone for request or reservation status.

### Dark theme

Dark theme may be implemented after the light theme is stable. When added:
- Use a deep neutral green-tinted background, not pure black.
- Keep cards visibly distinct from the background.
- Desaturate bright accents slightly.
- Re-check every text, icon, border, and status contrast pair.
- Do not simply invert the light palette.

---

## 4. Typography

Use the Android system sans-serif family (Roboto by default). Do not add a custom font dependency for the MVP unless there is a demonstrated brand or readability need.

### Type scale

| Style | Size / line height | Weight | Usage |
|---|---:|---|---|
| `Display` | 32 / 38 sp | Bold | Rare onboarding headline |
| `Headline` | 26 / 32 sp | Bold | Main screen title |
| `TitleLarge` | 22 / 28 sp | SemiBold | Screen section / detail title |
| `TitleMedium` | 18 / 24 sp | SemiBold | Card or dialog title |
| `TitleSmall` | 16 / 22 sp | SemiBold | Group heading |
| `BodyLarge` | 16 / 24 sp | Normal | Main content |
| `BodyMedium` | 14 / 20 sp | Normal | Supporting descriptions |
| `BodySmall` | 12 / 16 sp | Normal | Metadata only |
| `LabelLarge` | 14 / 20 sp | Medium | Buttons |
| `LabelMedium` | 12 / 16 sp | Medium | Chips and compact labels |

### Typography rules

- Use sentence case. Avoid all-caps labels.
- Use bold weight to establish hierarchy, not to emphasize every other phrase.
- Keep body text at 14 sp or larger wherever practical.
- Do not use 10–11 sp text for important information.
- Keep line lengths comfortable; descriptions should not stretch edge-to-edge on large screens.
- Use tabular numerals for distance, time, and count values when available.
- Use explicit labels such as “Within 5 km” rather than relying on a location icon alone.

---

## 5. Layout, spacing, and shape

### Spacing scale

Use a 4 dp base grid. Prefer these values:

| Token | Value |
|---|---:|
| `Space2` | 2 dp |
| `Space4` | 4 dp |
| `Space8` | 8 dp |
| `Space12` | 12 dp |
| `Space16` | 16 dp |
| `Space20` | 20 dp |
| `Space24` | 24 dp |
| `Space32` | 32 dp |
| `Space40` | 40 dp |
| `Space48` | 48 dp |

Default screen horizontal padding: **20 dp**.  
Compact layouts may use 16 dp.  
Do not use arbitrary values without a layout reason.

### Corner radius

| Component | Radius |
|---|---:|
| Small chips | 10–12 dp |
| Text fields | 14 dp |
| Standard cards | 16 dp |
| Large feature cards / sheets | 20 dp |
| Dialogs | 24 dp |
| Full pill | Only for compact chips or intentional capsule controls |

Use rounded corners consistently. Do not make every element a pill.

### Elevation and borders

- Standard cards: 1 dp outline, no visible shadow by default.
- Menus and dialogs: Material 3 elevation.
- Bottom sheets: clear top edge and 20 dp top corners.
- Floating action button: modest elevation, not a large glowing shadow.
- Use dividers only where they improve grouping.

### Responsive layout

- Primary target: Android phone portrait.
- Support narrow phones without clipped text or horizontal scrolling.
- On larger screens, constrain content width and use adaptive columns only when item cards remain readable.
- Respect system bars, display cutouts, navigation mode, and IME insets.
- Use scroll containers for long forms and details; keep primary actions accessible.

---

## 6. Navigation and information architecture

Use the agreed three-tab structure. Do not introduce a Chat tab.

```text
UPAHAR
├── Home
│   ├── Nearby gifts
│   ├── Search
│   ├── Category filters
│   └── Gift details
│       └── Request gift
├── Activity
│   ├── My gifts
│   │   └── Requests received
│   │       └── Select recipient
│   └── My requests
│       └── Request status
│           └── Contact exchange
└── Profile
    ├── Public profile
    ├── Private contact settings
    ├── Blocked users
    ├── Help and safety
    └── Account settings

Global action: Create gift listing (FAB)
```

### Bottom navigation

Three destinations:
- **Home** — home icon.
- **Activity** — list/check icon.
- **Profile** — person icon.

Rules:
- Show a short text label with each icon.
- Selected destination uses `BrandGreen`.
- Unselected destinations use `InkMuted`.
- Activity may show a small unread indicator; do not show noisy numeric badges for every event.
- Do not hide the bottom bar on the main destinations.
- Detail and form flows may use a standard top app bar and hide bottom navigation when focus is required.

### Floating action button

The Home screen has a clear “Give an item” FAB.

- Use a compact extended FAB with icon + “Give an item” on the main Home screen.
- On scroll, it may collapse to an icon-only FAB if the behavior is predictable and accessible.
- Do not use an orange FAB by default; use `BrandGreen`.
- The action opens the Create Listing flow.

---

## 7. Main screen specifications

The following describes layout and behavior. It does not change the product requirements or backend state rules.

### 7.1 Splash screen

Purpose: identify the app while initialization completes.

Layout:
- Plain `Canvas` or white background.
- Centered official logo; use a suitably sized symbol/full lockup depending on asset dimensions.
- Small loading indicator only when startup takes noticeable time.

Do not:
- Add promotional copy.
- Add fake progress percentages.
- Keep the splash screen visible after initialization is complete.

### 7.2 Onboarding and sign-in

Purpose: explain the value quickly and allow sign-in.

Layout:
1. Brand symbol / full logo.
2. Headline: **“Give what you no longer need.”**
3. Supporting line: “Find useful gifts shared by people nearby.”
4. Three short value points: Free to give · Nearby community · Contact shared with consent.
5. Primary action: **Continue with Google**.
6. Terms and privacy links in quiet supporting text.

Rules:
- Do not imply that UPAHAR guarantees item quality or recipient safety.
- Do not request location before explaining why it is needed.
- Provide a manual area-selection fallback if location permission is denied.
- Keep onboarding to one focused screen or a maximum of three short pages. Do not force a long tutorial.

### 7.3 Home — nearby gifts

Suggested structure:

```text
┌──────────────────────────────────┐
│ UPAHAR                 [Profile] │
│ Nearby gifts                     │
│ [Within 5 km  ▾] [Area label]    │
│ [ Search gifts near you       ]  │
│ [All] [Books] [Home] [Electronics]│
│                                  │
│ Gifts near you                   │
│ ┌──────────────┐ ┌──────────────┐ │
│ │  Item photo  │ │  Item photo  │ │
│ │              │ │              │ │
│ │ Desk lamp    │ │ Story books  │ │
│ │ 1.2 km away  │ │ 2.4 km away  │ │
│ │ Good         │ │ Like new     │ │
│ └──────────────┘ └──────────────┘ │
│                                  │
│                         [Give +]│
├──────────────────────────────────┤
│       Home    Activity   Profile │
└──────────────────────────────────┘
```

Header:
- Compact brand mark or “UPAHAR” wordmark.
- Location/radius selector with a clear current value.
- Search field below or beside the location row depending on width.

Content:
- Category chips in a horizontally scrollable row.
- Two-column gift grid when screen width allows; single-column list is acceptable on narrow screens or accessibility settings.
- Each card prioritizes the photo, then title, condition, and approximate distance.
- Show “Reserved” or “Given” only when relevant; do not display unavailable gifts as requestable.

Gift card:
- Image ratio: approximately 4:3.
- Image fills width and crops safely; use a neutral placeholder when unavailable.
- Title: one or two lines.
- Metadata: condition and approximate distance.
- Optional small status label.
- Entire card is one clear tap target.

Do not add:
- Price fields.
- Buy/cart buttons.
- Like counters.
- Follower counts.
- Sponsored placements or paid boosts.

### 7.4 Search and filters

Search:
- Search by item title and supported keyword tokens.
- Keep the search field visible while results are being explored.
- Include a clear action to remove the query.
- Show the active radius and category filters.

Filters:
- Radius options: 1 km, 3 km, 5 km, 10 km, 20 km, and whole supported area, subject to product configuration.
- Category.
- Condition, if the listing model supports it.
- Sort: nearest first or most recently posted, if supported.

Rules:
- Display active filters as removable chips.
- Provide a clear “Reset” action.
- Explain when no results are found; do not show a blank screen.
- Do not suggest that search is full-text if the implementation only supports token matching.

### 7.5 Gift details

Order of information:
1. Large photo gallery.
2. Gift title.
3. Availability state.
4. Approximate distance and area label.
5. Condition.
6. Description.
7. Owner's public display name and profile context.
8. Primary request action.
9. Report action in a secondary menu.

Primary CTA:
- Available and not owned by current user: **Request this gift**.
- Already requested: **Request sent** with status.
- Reserved: show **Reserved** and disable new request.
- Given/removed: show the terminal status and disable request.
- Own listing: show owner actions such as Edit / Remove.

Privacy:
- Never show exact pickup address by default.
- Never show phone number on the public gift detail screen.
- Do not reveal the owner's private contact merely because a request was submitted.

### 7.6 Create listing

Use a focused, vertically scrolling form with clear sections.

Fields:
- Photos (1–5).
- Title.
- Category.
- Condition.
- Description.
- Approximate area/location.
- Preview before publish.

Layout:
- Photo picker first; selected photos shown as a consistent grid.
- Title and description use persistent labels, not placeholder-only labels.
- Show remaining character count only where it helps.
- Make required fields explicit.
- Primary bottom action: **Publish gift**.
- Secondary action: **Save draft** only if draft support is actually implemented. Otherwise, do not show it.

Validation:
- Validate inline near the field.
- Preserve entered values after recoverable errors.
- Show upload progress per image where possible.
- Disable duplicate submission while publishing.
- On success, show a clear confirmation and navigate to the new gift.

### 7.7 Request gift

Keep the request simple.

- Show a compact summary of the gift.
- Optional short note field.
- Explain that the owner reviews requests and chooses a recipient.
- Primary CTA: **Send request**.
- Confirmation state: **Request sent**.

Do not promise selection or show a countdown before reservation exists.

### 7.8 Activity

Use segmented sections or tabs:
- **My gifts**
- **My requests**

Each list item should show:
- Gift thumbnail.
- Gift title.
- Current item/request status.
- Most relevant next action.

For My gifts:
- Available: view listing / edit / remove.
- Reserved: review selected request, reservation expiry, contact consent state.
- Given: completed state.
- Removed: removed state where history is retained.

For My requests:
- Pending: waiting for owner.
- Selected: complete contact consent steps.
- Declined/cancelled/expired: show a plain-language status and next step if one exists.
- Completed: show handoff completion.

Do not mix all events into an unstructured notification feed.

### 7.9 Request review and recipient selection

Owner-facing screen:
- Show request list with each requester's public name and note.
- Clearly state that selecting one recipient reserves the gift.
- Provide one prominent action to select the recipient.
- Confirmation dialog must state that other pending requests will be closed/declined according to the product rules.
- Show reservation expiry after selection.
- Never show a requester's private contact before the contact exchange is ready.

### 7.10 Mutual contact exchange

This screen must make consent explicit.

Show:
- Gift title and selected participant.
- Two separate consent rows: owner consent and recipient consent.
- Current state: waiting for your consent / waiting for the other person / ready / closed.
- A short explanation: contact information is shared only after both people consent.

After both consents:
- Show the permitted contact method and number.
- Offer call, SMS, or WhatsApp actions only when the corresponding method is configured.
- Explain that contact details can be copied or shared after they are revealed.
- Keep exact pickup arrangements between participants; do not show an exact address publicly.

Never:
- Reveal contact information after only one consent.
- Include phone numbers in push notification text.
- Place phone numbers in public profiles, item documents, request notes, or analytics.
- Use labels such as “number verified” unless verification actually exists.

### 7.11 Profile and contact settings

Public profile:
- Display name.
- Profile photo.
- General area label.
- Relevant public activity, only if product rules define it.

Private settings:
- Preferred contact method.
- Phone/contact value.
- Clear explanation of when it can be shared.
- Edit and save actions.

Do not display private contact details on the public profile.

### 7.12 Safety and reporting

Provide report and block actions through a visible but non-dominant menu.

Report flow:
- Select a reason.
- Optional explanation.
- Submit.
- Show confirmation that the report was received; do not claim immediate review unless that process exists.

Block flow:
- Explain the effect before confirmation.
- Require confirmation.
- Provide an unblock option in settings.

Avoid alarming red UI for ordinary safety controls. Reserve destructive styling for the confirmation action itself.

---

## 8. Reusable component specifications

Build a small component library before duplicating styles across screens.

| Component | Standard behavior |
|---|---|
| `UpaharButtonPrimary` | Filled `BrandGreen`, high-emphasis action |
| `UpaharButtonSecondary` | Tonal or outlined, never competes with primary |
| `UpaharTextField` | Persistent label, supporting/error text, 14 dp corners |
| `GiftCard` | Photo, title, condition, distance, optional status |
| `CategoryChip` | Selected/unselected states with clear contrast |
| `StatusChip` | Text + optional icon + semantic color |
| `LocationRadiusSelector` | Displays current area and radius clearly |
| `SectionHeader` | Title and optional trailing action |
| `EmptyState` | Simple illustration/icon, useful title, one next step |
| `ErrorState` | Human-readable error and retry action when safe |
| `LoadingState` | Stable skeleton or progress indicator; avoid layout jumps |
| `ConfirmDialog` | Explicit consequence and clear cancel/confirm actions |
| `PhotoPickerTile` | Add/remove/reorder photos with accessible labels |

### Buttons

- Minimum height: 48 dp.
- Primary button fills available width in forms and confirmation flows.
- Button label uses a direct verb: “Publish gift”, “Send request”, “Confirm handoff”.
- Show loading state during submission and prevent accidental repeat taps.
- Disabled state must remain readable.
- Do not use multiple filled primary buttons in one visual group.

### Text fields

- Always include a visible label.
- Error message appears directly below the field.
- Support multiline input for description and request note.
- Preserve typed content when validation fails.
- Do not communicate errors by border color alone.

### Cards

- Use a white surface, subtle outline, and 16 dp corner radius.
- Keep content spacing consistent.
- Avoid multiple nested card surfaces.
- Use image aspect ratio consistently within a list.
- Do not put every metadata value into a separate badge.

### Status chips

Suggested labels:
- `Available`
- `Request pending`
- `Reserved`
- `Waiting for consent`
- `Contact ready`
- `Given`
- `Expired`
- `Removed`

Use status colors consistently, but always include the actual text label.

### Empty states

Examples:
- Home: “No gifts nearby yet” / “Try a wider radius or check again later.”
- My gifts: “You haven't shared a gift yet” / “Give an item someone nearby can use.”
- My requests: “No requests yet” / “Explore gifts shared by your community.”
- Search: “No matching gifts” / “Try a different keyword or remove a filter.”

Each empty state should have at most one primary next action.

---

## 9. Motion and interaction

Motion should make state changes understandable, not entertain the user.

### Motion rules

- Use short transitions for navigation and small state changes.
- Prefer Material 3 motion defaults unless there is a specific usability reason to customize.
- Use fade/size transitions for content appearing or disappearing.
- Use subtle press feedback for tappable cards and buttons.
- Keep animations interruptible and respect system animation settings.
- Never delay an action to finish a decorative animation.

### Suggested durations

| Interaction | Duration |
|---|---:|
| Button press feedback | 100–150 ms |
| Chip selection | 120–180 ms |
| Small content fade | 150–200 ms |
| Bottom sheet transition | Use Material default |
| Screen transition | Use Navigation/Material default |

Avoid:
- Parallax on gift cards.
- Continuous pulsing.
- Large spring bounces.
- Auto-playing carousels.
- Confetti for routine actions.
- Animations that obscure status or consent changes.

---

## 10. Icons and imagery

### Icons

Use Material Symbols / Material Icons consistently.

- Prefer outline icons for unselected navigation.
- Use filled icons for selected or active states where the icon family supports it.
- Keep icon size around 20–24 dp for controls.
- Pair unfamiliar icons with text labels.
- Do not mix several icon libraries.

### Gift photos

Photos are product content and should receive priority.

- Use Coil for image loading.
- Preserve a stable aspect ratio to prevent layout shifts.
- Use center-crop for card thumbnails; allow full-screen viewing in detail.
- Show a neutral placeholder when no image exists.
- Support retry for failed image loads.
- Compress uploads while preserving enough detail to identify the item.
- Avoid decorative filters or AI alterations that misrepresent an item.
- Do not use stock photos as if they were real user listings.

### Illustrations

Use a small, consistent illustration style for onboarding and empty states. Keep illustrations secondary to text and action. Do not reuse the detailed full logo as a generic illustration on every empty screen.

---

## 11. Accessibility and usability requirements

Treat these as release requirements.

- Minimum interactive target: **48 × 48 dp**.
- Support Android font scaling without clipping.
- Maintain readable contrast for normal text and controls.
- Provide content descriptions for meaningful images and icons.
- Mark decorative images as decorative to screen readers.
- Make status understandable without color.
- Ensure logical TalkBack focus order.
- Do not use placeholder text as the only field label.
- Avoid gesture-only actions; provide visible alternatives.
- Respect system back navigation.
- Support keyboard/IME actions for forms.
- Keep error messages specific and actionable.
- Do not rely on color, position, or animation alone to communicate state.

---

## 12. Screen state requirements

Every data-driven screen must account for these states.

| State | Required UI behavior |
|---|---|
| Initial loading | Stable progress/skeleton; no misleading empty message |
| Refreshing | Preserve existing content where possible |
| Loaded with data | Show current data and available actions |
| Empty | Explain why content is absent and provide one next step |
| Offline | State that connection is unavailable; preserve safe local input |
| Error | Human-readable message and retry where appropriate |
| Permission denied | Explain the impact and offer manual area selection |
| Submitting | Disable duplicate submit and show progress |
| Success | Confirm the result and show the next relevant action |
| Access denied | Do not leak whether private data exists |

Do not show a permanent spinner when a request has failed. Do not replace an error with an empty state.

---

## 13. Jetpack Compose implementation guidance

### Theme structure

Create a single source of truth for theme tokens.

Suggested package layout:

```text
ui/
├── theme/
│   ├── Color.kt
│   ├── Type.kt
│   ├── Shape.kt
│   ├── Dimens.kt
│   └── Theme.kt
├── components/
│   ├── UpaharButton.kt
│   ├── UpaharTextField.kt
│   ├── GiftCard.kt
│   ├── StatusChip.kt
│   ├── EmptyState.kt
│   ├── ErrorState.kt
│   └── LoadingState.kt
└── screens/
    ├── home/
    ├── search/
    ├── gift_detail/
    ├── create_listing/
    ├── activity/
    ├── contact_exchange/
    ├── profile/
    └── safety/
```

### Compose rules

- Use Material 3 components as the base; customize through the app theme.
- Keep colors, typography, shapes, and spacing centralized.
- Use `WindowInsets` correctly for edge-to-edge layouts and IME handling.
- Use `LazyVerticalGrid` or `LazyColumn` for scalable lists.
- Give lazy list items stable keys.
- Keep composables stateless where practical; expose state and events from screen-level state holders.
- Do not put Firestore calls inside composables.
- Do not duplicate design tokens as inline hex values throughout the codebase.
- Use previews for components and key screen states.
- Add semantics and content descriptions for accessibility.
- Test at narrow screen widths and large font scales.

### Initial color token example

```kotlin
// ui/theme/Color.kt
package your.package.ui.theme

import androidx.compose.ui.graphics.Color

val BrandGreen = Color(0xFF036232)
val BrandGreenDark = Color(0xFF024B27)
val LeafGreen = Color(0xFF48A038)
val GiftOrange = Color(0xFFF05A00)
val WarmYellow = Color(0xFFFEB20F)

val Canvas = Color(0xFFF7F9F6)
val SurfaceWhite = Color(0xFFFFFFFF)
val Ink = Color(0xFF17231C)
val InkSecondary = Color(0xFF59665E)
val InkMuted = Color(0xFF78837B)
val Outline = Color(0xFFDDE5DE)
val SoftGreen = Color(0xFFEAF3EC)
val SoftOrange = Color(0xFFFFF1E8)

val Success = Color(0xFF237A45)
val Warning = Color(0xFFA45D00)
val Error = Color(0xFFB42318)
val Info = Color(0xFF2563A6)
```

Replace `your.package` with the actual application package. The snippet is a starting token set; map these tokens into a complete Material 3 `ColorScheme` and validate contrast before release.

### Component API direction

Prefer components with explicit inputs rather than hidden global styling.

```kotlin
@Composable
fun GiftCard(
    title: String,
    imageUrl: String?,
    condition: String,
    distanceLabel: String,
    statusLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
)
```

```kotlin
@Composable
fun StatusChip(
    label: String,
    status: GiftStatus,
    modifier: Modifier = Modifier,
)
```

Keep business status types in the domain layer. UI components should render them; they should not decide or mutate backend state.

---

## 14. Design acceptance checklist

A screen is not design-complete until all applicable checks pass.

### Brand and visual quality
- [ ] Uses the approved UPAHAR logo asset correctly.
- [ ] Uses centralized brand and neutral color tokens.
- [ ] Uses the defined typography and spacing scale.
- [ ] Has consistent card, field, chip, and button shapes.
- [ ] Avoids excessive shadows, gradients, and decorative elements.
- [ ] Prioritizes real gift photos and useful item information.

### Usability
- [ ] Primary action is obvious.
- [ ] Secondary actions do not compete with the primary action.
- [ ] Loading, empty, error, offline, and success states exist.
- [ ] Forms have persistent labels and inline validation.
- [ ] No important information is clipped at small widths or large font scales.
- [ ] Back navigation and keyboard behavior are correct.

### Privacy and trust
- [ ] No public screen exposes private phone/contact data.
- [ ] No screen suggests exact location is public.
- [ ] Contact exchange clearly shows both consent states.
- [ ] Item and request statuses match the actual domain state.
- [ ] Report/block controls are discoverable.
- [ ] No UI promises a result the backend has not confirmed.

### Android quality
- [ ] Touch targets are at least 48 dp.
- [ ] TalkBack labels and focus order are checked.
- [ ] Contrast is checked.
- [ ] Screen insets are handled.
- [ ] Compose previews cover key states.
- [ ] UI tests cover the main user journeys.

---

## 15. AI coding-agent instructions

When implementing this design system:

1. **Inspect the current repository first.** Do not assume package names, navigation structure, Material version, or existing theme files.
2. Read the product PRD and preserve its feature scope, state machines, privacy rules, and architecture.
3. Implement theme tokens and shared components before styling every screen independently.
4. Do not change product behavior to make a UI easier to build.
5. Do not add chat, payments, maps SDKs, social-feed features, or other deferred scope.
6. Do not invent backend fields or states. Ask for clarification or report the missing contract.
7. Keep business logic out of composables.
8. Use real assets and real data contracts. Never fabricate listings in production screens.
9. Add previews for loading, empty, error, normal, and relevant status variants.
10. Run build and tests after each implementation milestone. Report exact commands and results.

### Recommended implementation order

| Step | Deliverable | Completion condition |
|---|---|---|
| 1 | Theme tokens | Color, type, shapes, and spacing centralized |
| 2 | Shared components | Buttons, fields, cards, chips, empty/error/loading states |
| 3 | App shell | Top bars, three-tab navigation, FAB, insets |
| 4 | Home and gift detail | Responsive gift grid/list and detail states |
| 5 | Create listing and request | Usable validated forms |
| 6 | Activity and selection | My gifts, My requests, owner selection states |
| 7 | Contact exchange and profile | Explicit consent and private contact presentation |
| 8 | Safety flows | Report, block, confirmations |
| 9 | Quality pass | Accessibility, previews, UI tests, visual consistency |

Do not implement all screens in one large change. Complete and verify each step before moving to the next.

---

## 16. Final visual rule

When uncertain, choose the simpler option:

- More whitespace, not more decoration.
- Clear labels, not icon-only controls.
- Real item photos, not generic marketing imagery.
- One strong action, not several competing buttons.
- Explicit privacy states, not implied trust.
- Consistent components, not screen-specific improvisation.

**UPAHAR should look like a reliable community utility with a warm identity—not a commercial marketplace.**
