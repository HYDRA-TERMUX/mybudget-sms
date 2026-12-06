package com.mybudget.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

public class SmsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        try {
            if (!Store.smsOn(c)) return;
            SmsMessage[] ms = Telephony.Sms.Intents.getMessagesFromIntent(in);
            if (ms == null || ms.length == 0) return;
            String from = ms[0].getOriginatingAddress();
            StringBuilder b = new StringBuilder();
            for (SmsMessage m : ms) {
                String s = m.getMessageBody();
                if (s != null) b.append(s);
            }
            String body = b.toString();
            Parser.Tx x = Parser.parse(body, from);
            if (x == null) return; // the inbox scan will list it under "Messages to check" if it looks like money
            Store.addPending(c, Parser.json(x, body, System.currentTimeMillis(), 0));
        } catch (Exception ignored) { }
    }
}
