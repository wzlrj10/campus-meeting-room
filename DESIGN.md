# Design System

## Direction

The product is a quiet campus operations interface. It prioritizes scannable records, explicit request states, complete decision context, and predictable repeated actions. Visual styling stays restrained so booking status and workflow feedback remain the strongest signals.

## Foundations

- Typography: Inter with PingFang SC and Microsoft YaHei fallbacks; compact headings inside work surfaces.
- Color: neutral white and soft gray-green surfaces, dark olive text, green primary actions, and distinct blue, amber, red, and green semantic accents.
- Shape: 8px radii for controls and work surfaces; no decorative nested cards.
- Spacing: 8px base rhythm, with 12-18px control and panel gaps.
- Motion: short hover transitions only, disabled when `prefers-reduced-motion` is enabled.

Canonical tokens live in `frontend/src/styles/main.css` under `:root`.

## Components

- `AppNavigation`: the single source for desktop sidebar and mobile drawer navigation.
- `AsyncDataState`: mutually exclusive loading, persistent error/retry, empty, and success rendering.
- `MetricTile`: compact dashboard metrics only; it is not a general page-section container.
- Toolbars: auto-fit grids with 170px minimum tracks and full-width controls.
- Tables: remain within their surface and own any horizontal scrolling.
- Dialogs and drawers: use `responsive-dialog` or `responsive-drawer`; narrow screens retain 16px side margins.

## Responsive Rules

- Desktop navigation remains visible above 820px.
- At 820px and below, navigation moves to a left drawer opened by the labeled menu icon.
- Two-column content collapses by 1080px; forms collapse to one column by 820px.
- The supported minimum viewport is 320px. Pagination may scroll inside its row, but the document must not scroll horizontally.

## Interaction Rules

- Query failures are persistent and recoverable; they are never presented as empty data.
- User actions own one success or error toast. The HTTP interceptor never duplicates action feedback.
- Destructive or state-changing actions require confirmation and are locked against repeat submission.
- Keyboard submission and visible focus are required for login and custom controls.
- Booking dates and policy-sensitive date navigation use the Asia/Shanghai calendar.
