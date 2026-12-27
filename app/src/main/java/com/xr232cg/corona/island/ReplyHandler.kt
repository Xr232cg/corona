package com.xr232cg.corona.island

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.xr232cg.corona.core.bus.NotificationReplyAction

object ReplyHandler {

    fun sendReply(
        context: Context,
        replyAction: NotificationReplyAction,
        replyText: String
    ): Boolean {
        if (replyText.isBlank()) return false
        return try {
            val intent = Intent()
            val results = Bundle().apply {
                putCharSequence(replyAction.remoteInput.resultKey, replyText)
            }
            RemoteInput.addResultsToIntent(arrayOf(replyAction.remoteInput), intent, results)
            replyAction.actionIntent.send(context, 0, intent)
            true
        } catch (_: PendingIntent.CanceledException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun triggerMarkRead(markReadIntent: PendingIntent): Boolean {
        return try {
            markReadIntent.send()
            true
        } catch (_: PendingIntent.CanceledException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
