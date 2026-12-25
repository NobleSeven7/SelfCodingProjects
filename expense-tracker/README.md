# Expenses

A small personal Android app that reads payment alerts from Easypaisa, Askari and SadaPay and asks what each payment was for.

- **C1**: Rs 350 is added Monday to Thursday. What you don't spend, or overspend, carries over. It resets on the 1st. Mark holidays under **Days off**.
- **KFC**: shows whether this Friday's visit is used, and how many weeks in a row you kept KFC to Fridays.
- **Month**: spending against each budget line, and where the money went. Change the amounts under **Edit budget**.
- SadaPay card payments are marked Subscriptions without asking, and go to the matching line (Claude, Proton and so on) by place name.
- Payments to your own accounts are skipped. If the app isn't sure, it asks.

Everything stays on the phone. The app has no internet permission and is left out of Google backup, so **uninstalling it deletes the data**.

## Install

1. Open `expenses.apk` on the phone and allow installing from that app if Android asks. If Play Protect warns about it, choose **More details**, then **Install anyway**.
2. Open Expenses and allow notifications.
3. Tap **Turn on** and switch on notification access for Expenses.
   If Android says the setting is restricted, go to Settings > Apps > Expenses, tap the three dots at the top, choose **Allow restricted settings**, and try again.
4. Tap **My own accounts** and enter the last 4 digits of each of your accounts, separated by commas.
5. In Settings > Apps > Expenses > Battery, choose **Unrestricted** (or allow autostart), so the phone doesn't stop the app.

Alerts must also be switched on in each bank app.

## Test

Tap **Recent bank alerts**, then **Test with a pasted alert**. Paste this and tap **Read as Askari**:

> PKR 280.00 sent to C1 CAFE from your Askari A/C ****1000 on 18-Dec-2026 via RAAST Tx ID 352613339244

A notification should ask what it was. Tap **C1**, and C1 should drop by Rs 280. To undo it, tap the payment in the list and choose **Not an expense**.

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
| `MainActivity.java` | The screen |

To build it, open this folder in Android Studio and press Run. An app built on another computer is signed differently, so Android makes you uninstall the old one first, which deletes its data.
