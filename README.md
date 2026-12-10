# Free This App

One personal Android app with many verticals, each its own screen. Expenses is the first one.

## Expenses, Phase 1

- Add expenses, income and refunds by hand; split one entry across categories
- Day-grouped list with search, filters and long-press bulk edit
- Categories (built-in plus your own icon and colour), free-form tags, saved groups
- Rules ("merchant contains X") and learn-from-corrections, always with your confirmation
- Overview: month spent/earned/saved, category donut, 6-month trend, top merchants
- Family: label entries with people by user name, split equally or by amount, per-person view
- Wi-Fi sync: two phones on the same network sync both ways only the entries both people are on.
  First sync shows a 6-digit code on both phones; after that it's one tap.

Bank statement import is Phase 2.

## Layout

| Module | What it holds |
|---|---|
| `app` | Shell: onboarding (user name), home hub of verticals |
| `core:designsystem` | Theme, motion tokens, shared components |
| `core:feature-api` | `FeatureEntry` contract and the app-wide profile |
| `feature:expenses` | Expenses screens, Room database, Wi-Fi sync transport |
| `feature:expenses-core` | Pure Kotlin: models, stats, rules, splits, sync protocol. Unit tested. |

## Build

`./gradlew :app:assembleDebug` (needs the Android SDK). CI builds a debug APK on every push;
download it from the workflow run's artifacts.

The pure Kotlin module also builds without the Android SDK:
`cd feature/expenses-core && ../../gradlew test`.
