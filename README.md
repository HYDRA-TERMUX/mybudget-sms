<p align="center"><img src="docs/banner.png" alt="My Budget SMS" width="100%"></p>

# My Budget SMS

A free, ad-free budget tracker for Android that reads your bank SMS alerts and turns them into payments automatically. Everything stays on your phone.

## Features

- **Auto-tracking:** only money you spend (debit SMS from banks, UPI and cards) becomes an entry, with merchant, amount, account digits and payment type. Credits, refunds, loan offers and other spam are ignored, so you enter your salary yourself.
- **Safety net:** the inbox is re-scanned every minute while the app is open, and anything that looks like money but cannot be read is shown under "Messages to check".
- **Budgets and salary plan:** category budgets, a savings target, safe-to-spend per day and alerts at 80% and 100%.
- **Bills and goals:** monthly or one-time bills with reminders, plus savings goals.
- **Stats:** spending by category, trends and projections.
- **Export:** share a CSV report or save a PDF.
- **PIN and phone-lock protection**, light and dark themes.

## Screenshots

<p align="center">
<img src="docs/screenshots/01-home.png" width="19%"> <img src="docs/screenshots/02-activity.png" width="19%"> <img src="docs/screenshots/03-budgets.png" width="19%"> <img src="docs/screenshots/04-bills-goals.png" width="19%"> <img src="docs/screenshots/05-stats.png" width="19%">
</p>

## Privacy

- The app has **no internet permission**, so it cannot upload anything. You can check this in `app/src/main/AndroidManifest.xml`.
- No ads, no analytics, no accounts, no trackers.
- SMS access is used only to find payment alerts. Messages are read on the phone and never leave it.
- Your data is stored in the app on your phone. Uninstalling the app erases it.

## Install

1. Download `MyBudget-SMS.apk` from the [Releases](../../releases) page.
2. Open it and allow "install unknown apps" for your browser or file manager when asked.
3. Open the app, then turn on **Auto-track bank SMS** and allow SMS access.
4. For instant tracking, set the app's battery mode to **Unrestricted** (some phones also need Auto-start allowed).

The app is installed outside the Play Store because Google restricts SMS permissions for store apps.

## Protect your data

- Export a CSV from the Stats screen regularly.
- Android Auto Backup may restore the app's data when you set up a new phone, but it is not guaranteed.
- A full backup and restore file is planned.

## Build it yourself

1. Fork this repository.
2. Go to **Actions > Build APK > Run workflow**, then download the `MyBudget-SMS` artifact.
3. To publish a release, push a tag such as `v3.0` and the APK is attached automatically.

To keep updates installable over each other, add your own signing key as repository secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD` (key alias `mybudget`). Without them the build uses a debug key and still works, but a later build with a different key needs an uninstall first.

Project layout: `app/src/main/assets/index.html` is the whole interface, and `app/src/main/java/com/mybudget/app/` holds the SMS parser (`Parser.java`), the SMS receiver, reminders and the WebView shell.

## Contributing

If a bank SMS is missed, open an issue with the message text. Remove account numbers, names and balances first, and keep the wording and amount format as they are.

## License

MIT, see [LICENSE](LICENSE).
