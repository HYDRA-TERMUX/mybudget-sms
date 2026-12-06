<p align="center"><img src="docs/banner.png" alt="My Budget SMS" width="100%"></p>

# My Budget SMS

A free, open-source, ad-free budget tracker for Android. It reads the bank SMS alerts already on your phone and turns the money you **spend** into entries automatically. Nothing is ever sent anywhere: the app has no internet permission at all.

## Contents

- [What the app does](#what-the-app-does)
- [Screenshots](#screenshots)
- [Privacy: what is and is not collected](#privacy-what-is-and-is-not-collected)
- [Permissions, and why each one is needed](#permissions-and-why-each-one-is-needed)
- [Installing, and the Google Play Protect warning](#installing-and-the-google-play-protect-warning)
- [Check the download yourself](#check-the-download-yourself)
- [Protect your data](#protect-your-data)
- [Build it yourself](#build-it-yourself)
- [Publishing a release (for maintainers)](#publishing-a-release-for-maintainers)
- [Contributing](#contributing)
- [License](#license)

## What the app does

- **Tracks spending from SMS.** When your bank, UPI app or card sends a debit alert, the app adds an entry with the amount, the shop or person's name, the account's last digits and the payment type (UPI, card or bank).
- **Ignores everything else.** Credits, refunds, OTPs, "will be debited" reminders, failed transactions, bill reminders, loan offers and other promotional SMS are skipped. Salary is not read from SMS: you enter your monthly salary yourself and start each month's plan when you choose.
- **Sorts into categories.** The category (food, groceries, transport and so on) is guessed from the shop name. Anything unknown goes to a "To sort" list for you to fix.
- **Never silently loses a payment.** The inbox is checked again every minute while the app is open and each time you open it. A message that looks like a payment but cannot be read is shown under "Messages to check" so you can add it by hand.
- **Budgets and salary plan.** Category budgets, a savings target, safe-to-spend per day, and alerts at 80% and 100% of a budget.
- **Bills and goals.** Monthly or one-time bills with reminders, and savings goals.
- **Stats.** Spending by category, daily average and projected spend.
- **Export.** Share a CSV report or save a PDF.
- **Protection.** Optional 4-digit PIN and phone-lock (fingerprint) unlock, light and dark themes.

You can also add any payment by hand, or paste a bank SMS into the app to fill the form.

## Screenshots

<p align="center">
<img src="docs/screenshots/01-home.png" width="19%"> <img src="docs/screenshots/02-activity.png" width="19%"> <img src="docs/screenshots/03-budgets.png" width="19%"> <img src="docs/screenshots/04-bills-goals.png" width="19%"> <img src="docs/screenshots/05-stats.png" width="19%">
</p>

## Privacy: what is and is not collected

The developer does not collect, receive or have access to anyone's data. This is not only a promise, it is how the app is built:

- The app does **not** request the internet permission, so Android does not allow it to send anything over any network. You can confirm this in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml).
- No ads, no analytics, no crash reporting, no accounts, no trackers, and no code that contacts a server.
- SMS are read on your phone only to find spending alerts. The text of a message is kept inside the app only for the entries it creates (you can view or hide it there), and it never leaves the phone.
- Your data lives in the app's private storage on your phone. Uninstalling the app erases it.

Two things you decide yourself, so you should know about them:

- **Exports.** If you share a CSV or PDF, it goes wherever you send it through the Android share menu.
- **Android backup.** The app allows Android's standard Auto Backup, which may save the app's data to *your own* Google account backup and restore it on a new phone. The developer cannot see it. If you prefer no backup, turn off Google backup for this app in Android settings.

## Permissions, and why each one is needed

| Permission | Why |
| --- | --- |
| Receive SMS | To notice a new bank alert the moment it arrives. |
| Read SMS | To check the inbox for any alert that arrived while the app was not running. |
| Notifications | For budget alerts and bill reminders. |
| Run at startup | To set bill reminders again after the phone restarts. |

There is **no** internet, contacts, location, camera, microphone or storage permission. SMS access is only switched on after you turn on "Auto-track bank SMS" inside the app, and you can turn it off there or revoke it in Android settings at any time.

## Installing, and the Google Play Protect warning

Download `MyBudget-SMS.apk` from the [Releases](../../releases) page (download the `.apk` file, not the "Source code" zip).

**You may see a Google Play Protect warning, and this is expected.** The app is not on the Play Store (Google restricts SMS permissions for store apps), and any app installed from outside the store that asks for SMS access gets an "unknown app" warning, because Google has not reviewed this developer. The warning does not mean a problem was found in the app.

You do not need to switch Play Protect off. Choose one of these when the warning appears:

1. Tap **More details**, then **Install anyway**; or
2. Tap **Scan app** and let Play Protect check it, then install.

Then:

1. Allow your browser or file manager to install apps when Android asks.
2. Open the app, go to Profile and turn on **Auto-track bank SMS**, then allow SMS access.
3. **Android 13 or newer:** if the SMS permission is greyed out or the prompt does not appear, open Settings, Apps, My Budget, tap the three dots at the top right and choose **Allow restricted settings**, then try again. Android does this for every app installed from outside the store.
4. For instant tracking, set the app's battery mode to **Unrestricted** (some phones also need Auto-start allowed).

If you would rather not trust a downloaded file at all, [build it yourself](#build-it-yourself) from the source.

## Check the download yourself

Everything about the app is open to inspection:

- The full source is in this repository. The SMS reading logic is in [`Parser.java`](app/src/main/java/com/mybudget/app/Parser.java) and the screens are in [`index.html`](app/src/main/assets/index.html).
- Each release contains a `MyBudget-SMS.apk.sha256` file. After downloading, compare its value with the checksum of your file (for example with a checksum app, or `sha256sum MyBudget-SMS.apk` on a computer). If they match, the file is exactly what GitHub built.
- The APK is built by the public workflow in `.github/workflows/build.yml`, so anyone can see how it is produced.

## Protect your data

- Export a CSV from the Stats screen regularly.
- Android Auto Backup may restore the app's data on a new phone, but it is not guaranteed.
- A full backup-and-restore file is planned.

## Build it yourself

1. Fork this repository.
2. Open **Actions**, choose **Build APK**, press **Run workflow**, then download the `MyBudget-SMS` artifact. Artifacts are always packed in a zip by GitHub, so unzip it to get the `.apk`.

To keep updates installable over each other, add your own signing key as repository secrets `KEYSTORE_BASE64` (the keystore file encoded as base64) and `KEYSTORE_PASSWORD` (key alias `mybudget`). Without them the build uses a debug key and still works, but a later build signed with a different key needs an uninstall first, which erases the app's data.

Never commit a keystore or password to the repository.

## Publishing a release (for maintainers)

A release should contain the **APK file**, not a zip. GitHub adds "Source code (zip)" to every release by itself, which is fine.

Easiest way, automatic:

1. Open **Releases**, then **Draft a new release**.
2. In **Choose a tag**, type a new tag such as `v3.0` and pick **Create new tag on publish**.
3. Add a title and a short description, then press **Publish release**.
4. The workflow starts, builds the app and attaches `MyBudget-SMS.apk` and `MyBudget-SMS.apk.sha256` to that release after a few minutes.

Manual way: run the workflow, download the artifact, unzip it, and drag `MyBudget-SMS.apk` and the `.sha256` file into the release's attachments.

Use a new tag (`v3.1`, `v3.2` and so on) for every update.

## Contributing

If a bank SMS is missed, or a spam message gets through, open an issue with the message text. Remove account numbers, names and balances first, and keep the wording and amount format as they are.

## License

MIT, see [LICENSE](LICENSE).
