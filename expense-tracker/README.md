# Expenses

A small personal Android app that reads payment alerts from Easypaisa, Askari and SadaPay and asks what each payment was for.

- **C1**: Rs 350 is added Monday to Thursday. What you don't spend, or overspend, carries over. It resets on the 1st. Mark holidays under **Days off** in the menu.
- **KFC**: shows whether this Friday's visit is used, and how many weeks in a row you kept KFC to Fridays.
- **Month**: spending against each budget line, and where the money went. Change the amounts under **Edit budget**.
- **Your own categories**: tap **New** when saving a payment, or open **My categories** in the menu. A monthly limit is optional.
- Light and dark modes: pick one under **Light or dark** in the menu, or let it follow the phone.
- SadaPay card payments are marked Subscriptions without asking, and go to the matching line (Claude, Proton and so on) by place name.
- Payments to your own accounts are skipped. If the app isn't sure, it asks.

Everything stays on the phone. The app has no internet permission and is left out of Google backup, so **uninstalling it deletes the data**.

## Install

Play Protect blocks apps that read notifications when they are opened from the phone's Downloads, so install from a PC over USB.

1. On the phone, turn on **USB debugging** (tap **Build number** 7 times in About phone first), and **Install via USB** if it is there. Plug the phone in.
2. On the PC, put `expenses.apk` in the folder of Google's [platform tools](https://developer.android.com/tools/releases/platform-tools), open PowerShell there and run `.\adb install -r expenses.apk`. The `-r` keeps your data when updating.
3. **Turn USB debugging off again.** The Askari app says "device tampered" while it is on.
   Then open Expenses, allow notifications, tap **Turn on** and switch on notification access.
4. Open the menu (three dots), tap **My own accounts** and enter the last 4 digits of each of your accounts, separated by commas.
5. In Settings > Apps > Expenses > Battery, choose **Unrestricted** (or allow autostart), so the phone doesn't stop the app.

Alerts must also be switched on in each bank app.

## Test

Open the menu, tap **Recent bank alerts**, then **Test with a pasted alert**. Paste this and tap **Read as Askari**:

> PKR 280.00 sent to C1 CAFE from your Askari A/C ****1000 on 18-Dec-2026 via RAAST Tx ID 352613339244

A notification should ask what it was. Tap **C1**, and C1 should drop by Rs 280. To take it back, tap **Undo** in the message at the bottom. Later on, open the **Payments** tab, tap the payment and choose **Not an expense**.

**Recent bank alerts** shows every alert the app saw and how it read it. Login codes are never stored.

## Change it

| File (in `app/src/main/java/com/nobleseven/expenses`) | What it does |
|---|---|
| `Rules.java` | The C1 and KFC rules |
| `Budget.java` | The budget lines and which subscription goes where |
| `Alert.java` | Reads the amount, place and type from alert text |
| `AlertListener.java` | Receives notifications and asks about them |
| `PresetReceiver.java` | Handles the buttons on the notification |
| `Db.java` | Saves everything on the phone |
| `MainActivity.java` | The home screen |
| `Sheets.java` | The panels: a payment, budget, days off, accounts and alerts |
| `WeekView.java`, `BarView.java` | The week chart and the budget bars |
| `Ui.java` | Shared text, buttons and icons |

Colours are in `app/src/main/res/values/colors.xml`, with dark ones in `values-night`. Movements are in `res/anim`, `res/animator` and `res/interpolator`. The font is [Archivo](https://github.com/Omnibus-Type/Archivo) (see `FONT-LICENSE.txt`) and the icons are Google's Material Symbols (Apache 2.0).

To build it, open this folder in Android Studio and press Run. An app built on another computer is signed differently, so Android makes you uninstall the old one first, which deletes its data.
