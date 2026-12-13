package com.nexo.family.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Кнопка «Отклонить» в уведомлении о звонке: просто убирает уведомление и останавливает мелодию. */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == NotificationHelper.ACTION_DECLINE_CALL) {
            NotificationHelper(context).cancelCallNotification()
        }
    }
}
