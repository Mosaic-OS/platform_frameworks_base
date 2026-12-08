package com.android.server.am;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.icu.text.DateFormat;
import android.net.Uri;
import android.os.Build;
import android.os.UserHandle;

import com.android.internal.R;
import com.android.internal.messages.nano.SystemMessageProto;
import com.android.internal.notification.SystemNotificationChannels;

import java.time.YearMonth;
import java.util.GregorianCalendar;

class EolDeviceNotification {

    static void maybeShow(Context ctx) {
        String eolDate;
        switch (Build.DEVICE) {
            case "oriole":
                eolDate = "2026-10";
                break;
            case "raven":
                eolDate = "2026-10";
                break;
            default:
                return;
        }

        var b = new Notification.Builder(ctx, SystemNotificationChannels.DEVICE_IS_EOL);
        b.setSmallIcon(R.drawable.stat_sys_warning);
        b.setContentTitle(ctx.getString(R.string.notif_eol_device_title));

        var eolMonth = YearMonth.parse(eolDate);
        var locale = ctx.getResources().getConfiguration().getLocales().get(0);
        String localizedDate = DateFormat.getInstanceForSkeleton(DateFormat.YEAR_MONTH, locale)
                .format(new GregorianCalendar(eolMonth.getYear(), eolMonth.getMonthValue() - 1, 1)
                        .getTime());
        String text = ctx.getString(R.string.notif_eol_device_text, localizedDate);

        b.setStyle(new Notification.BigTextStyle().bigText(text));

        var link = new Intent(Intent.ACTION_VIEW, Uri.parse("https://mosaicos.io/pixel-6-and-pixel-6-pro/"));
        b.setContentIntent(PendingIntent.getActivity(ctx, 0, link, PendingIntent.FLAG_IMMUTABLE));

        b.setVisibility(Notification.VISIBILITY_PUBLIC);

        var notificationManager = ctx.getSystemService(NotificationManager.class);
        notificationManager.notifyAsUser(null, SystemMessageProto.SystemMessage.NOTE_LEGACY_DEVICE,
                b.build(), UserHandle.SYSTEM);
    }
}
