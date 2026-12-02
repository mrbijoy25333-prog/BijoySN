package com.bijoy.smartwifi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import java.util.regex.Pattern

class SmsReceiver : BroadcastReceiver() {

    companion object {
        var onOtpReceived: ((String) -> Unit)? = null
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            for (sms in messages) {
                val body = sms.messageBody ?: ""
                if (body.contains("BijoyWiFi-OTP:")) {
                    val pattern = Pattern.compile("BijoyWiFi-OTP:(\\d{6})")
                    val matcher = pattern.matcher(body)
                    if (matcher.find()) {
                        val otpCode = matcher.group(1)
                        if (otpCode != null) {
                            onOtpReceived?.invoke(otpCode)
                        }
                    }
                }
            }
        }
    }
}
