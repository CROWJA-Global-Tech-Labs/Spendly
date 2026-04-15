# Spendly

Minimal personal income/expense tracker. Post-inflation personal-finance interest is a durable retention category; daily-open behaviour means strong AdMob banner inventory.

## Stack
- Java 17, Material Components, ViewBinding
- SharedPreferences (JSON-backed) — upgrade path to Room when schema stabilises
- AdMob SDK 23 + UMP SDK 2.2

## Play Store compliance
- [x] `allowBackup=false`, no sensitive cloud backups
- [x] Privacy policy screen in toolbar overflow
- [x] Only `INTERNET` + `ACCESS_NETWORK_STATE` permissions
- [x] English default strings + Indonesian (`values-id`) translation
- [x] Interstitial gated (no surprise fullscreen, 60s cap)
- [ ] Add hosted Privacy Policy URL to Play Console listing before publish
- [ ] Swap test AdMob IDs for real production IDs before release

## UX / ad principles
- Banner lives in its own labeled container, 8dp padding — no accidental taps.
- Interstitial only on every 3rd save, and additionally gated by `AdGate` (no first-action, 60s cap).
- Clear "AD" label in the banner tray so users never mistake ads for app content.

## Monetization
- Banner always visible (~1 impression per open)
- Interstitial on save (≤1 per minute)
- v1.1: Rewarded ad for CSV export feature
