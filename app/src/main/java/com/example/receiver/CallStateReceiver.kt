package com.example.receiver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.CallDirection
import com.example.data.RecorderPreferences
import com.example.service.CallRecordingService
import com.example.service.RecordingStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CallStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext

        @Suppress("DEPRECATION")
        if (action == Intent.ACTION_NEW_OUTGOING_CALL) {
            val outgoingNumber = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER)
            if (!outgoingNumber.isNullOrBlank()) {
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        RecorderPreferences(appContext).setLastOutgoingNumber(outgoingNumber)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error saving outgoing call number", e)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            return
        }

        if (action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val stateExtra = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val preferences = RecorderPreferences(appContext)
                val settings = preferences.getCurrentSettings()
                val previousState = preferences.getLastCallState()

                if (stateExtra == previousState) {
                    return@launch
                }
                preferences.setLastCallState(stateExtra)

                when (stateExtra) {
                    TelephonyManager.EXTRA_STATE_RINGING -> {
                        preferences.setLastOutgoingNumber(null)
                        val callerLabel = incomingNumber?.takeIf { it.isNotBlank() }
                            ?: appContext.getString(R.string.direction_incoming)
                        RecordingStateHolder.onIncomingCallDetected(callerLabel)

                        if (settings.autoOpenOnCall) {
                            CallRecordingService.showIncomingCallNotification(appContext, callerLabel)
                            launchRecorderActivity(appContext, callerLabel)
                        }
                    }

                    TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                        val hasAudioPerm = ContextCompat.checkSelfPermission(
                            appContext,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED

                        val isIncoming = previousState == TelephonyManager.EXTRA_STATE_RINGING

                        if (isIncoming && settings.autoRecordIncoming && hasAudioPerm) {
                            val label = incomingNumber?.takeIf { it.isNotBlank() }
                                ?: appContext.getString(R.string.direction_incoming)
                            CallRecordingService.startRecording(
                                context = appContext,
                                direction = CallDirection.INCOMING,
                                callerLabel = label,
                                phoneNumber = incomingNumber,
                                delaySeconds = settings.startDelaySeconds
                            )
                        } else if (!isIncoming && settings.autoRecordOutgoing && hasAudioPerm) {
                            val dialedNumber = preferences.getLastOutgoingNumber()
                                ?: incomingNumber?.takeIf { it.isNotBlank() }
                            val outgoingLabel = dialedNumber
                                ?: appContext.getString(R.string.direction_outgoing)
                            if (settings.autoOpenOnCall) {
                                launchRecorderActivity(appContext, outgoingLabel)
                            }
                            CallRecordingService.startRecording(
                                context = appContext,
                                direction = CallDirection.OUTGOING,
                                callerLabel = outgoingLabel,
                                phoneNumber = dialedNumber,
                                delaySeconds = settings.startDelaySeconds
                            )
                        }
                    }

                    TelephonyManager.EXTRA_STATE_IDLE -> {
                        preferences.setLastOutgoingNumber(null)
                        RecordingStateHolder.dismissIncomingAlert()
                        CallRecordingService.cancelIncomingCallNotification(appContext)
                        CallRecordingService.stopIfCallRecording(appContext)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error handling phone state transition", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun launchRecorderActivity(context: Context, callerLabel: String) {
        try {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                putExtra(MainActivity.EXTRA_OPEN_RECORDER, true)
                putExtra(MainActivity.EXTRA_INCOMING_CALLER, callerLabel)
            }
            context.startActivity(launchIntent)
        } catch (e: Exception) {
            Log.w(TAG, "Direct background activity launch restricted on this Android version; notification posted", e)
        }
    }

    companion object {
        private const val TAG = "CallStateReceiver"
    }
}
