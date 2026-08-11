package com.unks.demoApp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Parcelable
import android.os.Process
import android.util.Log
import androidx.annotation.NonNull
import com.vkey.android.internal.vguard.engine.BasicThreatInfo
import com.vkey.android.vguard.ActivityLifecycleHook
import com.vkey.android.vguard.LocalBroadcastManager
import com.vkey.android.vguard.MemoryConfiguration
import com.vkey.android.vguard.VGExceptionHandler
import com.vkey.android.vguard.VGuard
import com.vkey.android.vguard.VGuardBroadcastReceiver
import com.vkey.android.vguard.VGuardBroadcastReceiver.VGUARD_NETWORK_TYPES
import com.vkey.android.vguard.VGuardBroadcastReceiver.VGUARD_VIRTUAL_SPACE_TYPE
import com.vkey.android.vguard.VGuardBroadcastReceiver.VGUARD_VIRTUAL_TAP_TYPE
import com.vkey.android.vguard.VGuardFactory
import com.vkey.android.vguard.VGuardLifecycleHook
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vkey.android.vos.VosWrapper

class VKeyAppProtection : VGExceptionHandler, MethodChannel.MethodCallHandler,
    EventChannel.StreamHandler {

    private var vGuardMgr: VGuard? = null

    // LifecycleHook to notify VGuard of activity's lifecycle
    private var hook: VGuardLifecycleHook? = null

    // For VGuard to notify host app of events
    private var broadcastRvcr: VGuardBroadcastReceiver? = null

    private var startTime: Long = 0


    private val vguardpluginChannel = "com.vkey.vguard/vguardplugin"
    private val vguardReceiverChannel = "com.vkey.vguard/vguardreceiver"

    private lateinit var channel: MethodChannel
    private var messageChannel: EventChannel? = null
    private var mEventSink: EventChannel.EventSink? = null
    private val pendingEvents = mutableListOf<Map<String, Any?>>()


    fun initChannels(@NonNull flutterEngine: FlutterEngine) {
        // TODO: setup V-OS App Protection here,
        // see steps that follow
        channel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, vguardpluginChannel)
        channel.setMethodCallHandler(this)

        messageChannel =
            EventChannel(flutterEngine.dartExecutor.binaryMessenger, vguardReceiverChannel)
        messageChannel?.setStreamHandler(this)
    }


    private fun initVGuardBroadcastReceiver() {
        Log.d(TAG, "initialize  VGuardBroadcastReceiver")
        broadcastRvcr = object : VGuardBroadcastReceiver(null) {
            override fun onReceive(context: Context, intent: Intent) {
                super.onReceive(context, intent)

                if (PROFILE_LOADED_ACTION == intent.action) {
                    VosWrapper.getInstance(mContext).setLoggerBaseUrl("https://stg-cloud.v-key.com")
                    vGuardMgr?.setThreatIntelligenceServerURL("https://stg-cloud.v-key.com/")
                }

                if (VOS_READY == intent.action) {
                    val firmwareReturnCode = intent.getLongExtra(VOS_FIRMWARE_RETURN_CODE_KEY, 0)
                    // -1039 : run on emulator
                    createVGuardInstance()
                    val endTime = System.nanoTime()
                    val diff = endTime - startTime
                    Log.d(TAG, "firmwareReturnCode: $firmwareReturnCode")
                    sendVguardEvent("VOS_READY", firmwareReturnCode)
                    if (firmwareReturnCode < 0) {
                        handleVguardError(firmwareReturnCode.toInt())
                    }
                }
                if (ACTION_SCAN_COMPLETE == intent.action) {
                    val arrayData = getArrayThreats(intent)
                    sendVguardEvent("ACTION_SCAN_COMPLETE", arrayData)
                    Log.d(TAG, "ACTION_SCAN_COMPLETE: $arrayData")
                }


                if (VGUARD_OVERLAY_DETECTED == intent.action) {
                    Log.d(TAG, "Overlay Detected =================> ")
                    showAlert("Overlay Detected")
                }


                if (VGUARD_OVERLAY_DETECTED_DISABLE == intent.action) {
                    Log.d(TAG, "Overlay Detected Disable =================> ")
                    showAlert("Overlay Detected Disable")
                }

                if (VGUARD_SCREEN_SHARING_DETECTED == intent.action) {
                    val sharingDisplays = intent.getStringArrayListExtra(
                        VGUARD_SCREEN_SHARING_DISPLAY_NAMES
                    ) ?: arrayListOf()
                    Log.d(TAG, "Screen Sharing Detected: $sharingDisplays")
                    sendVguardEvent(
                        "VGUARD_SCREEN_SHARING_DETECTED",
                        mapOf("displays" to sharingDisplays.toList())
                    )
                }

                if (VGUARD_SIDELOADED_APP_WITH_ACCESSIBILITY_PERMISSION_DETECTED == intent.action) {
                    val packageID = intent.getStringExtra(VGUARD_SIDELOADED_PACKAGE_ID)
                    val source = intent.getStringExtra(VGUARD_SIDELOADED_SOURCE)
                    Log.d(TAG, "Sideloaded Detected: $packageID from $source")
                    sendVguardEvent(
                        "VGUARD_SIDELOADED_DETECTED",
                        mapOf("packageId" to packageID, "source" to source)
                    )
                }

                // Device-state detections. These fire almost immediately at
                // startup — well before Dart subscribes — so they rely on the
                // pendingEvents buffer in sendVguardEvent to survive the gap.
                if (VGuardBroadcastReceiver.VGUARD_NETWORK_DETECTED == intent.action) {
                    val types = getArrayNetworkTypes(intent)
                    Log.d(TAG, "Network Detected: $types")
                    sendVguardEvent(
                        "VGUARD_NETWORK_DETECTED",
                        mapOf("networkTypes" to types)
                    )
                }

                if (VGuardBroadcastReceiver.VGUARD_DEVELOPER_OPTIONS_ENABLED == intent.action) {
                    Log.d(TAG, "Developer Options Enabled")
                    sendVguardEvent("VGUARD_DEVELOPER_OPTIONS_ENABLED", true)
                }

                if (VGuardBroadcastReceiver.VGUARD_ACTION_ADB_DEBUGGING_STATUS == intent.action) {
                    val isEnabled = intent.getBooleanExtra(
                        VGuardBroadcastReceiver.VGUARD_EXTRA_STATUS_IS_ENABLED, false
                    )
                    Log.d(TAG, "ADB Debugging isEnabled: $isEnabled")
                    sendVguardEvent("VGUARD_ADB_DEBUGGING_STATUS", isEnabled)
                }

                if (VGuardBroadcastReceiver.VGUARD_VIRTUAL_TAP_DETECTED == intent.action) {
                    val type = intent.getSerializableExtra(VGUARD_VIRTUAL_TAP_TYPE)
                    Log.d(TAG, "Virtual Tap Detected: $type")
                    sendVguardEvent(
                        "VGUARD_VIRTUAL_TAP_DETECTED",
                        mapOf("type" to type?.toString())
                    )
                }

                if (VGuardBroadcastReceiver.VGUARD_AIRDROID_PORT_IS_OPEN == intent.action) {
                    Log.d(TAG, "AirDroid Port Open")
                    sendVguardEvent("VGUARD_AIRDROID_PORT_IS_OPEN", true)
                }

                if (VGuardBroadcastReceiver.VGUARD_VIRTUAL_SPACE_DETECTED == intent.action) {
                    val type = intent.getSerializableExtra(VGUARD_VIRTUAL_SPACE_TYPE)
                    Log.d(TAG, "Virtual Space Detected: $type")
                    sendVguardEvent(
                        "VGUARD_VIRTUAL_SPACE_DETECTED",
                        mapOf("type" to type?.toString())
                    )
                }
            }
        }

        // register using LocalBroadcastManager only for keeping data within your app
        val localBroadcastMgr = LocalBroadcastManager.getInstance(mContext)
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.ACTION_FINISH)
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.ACTION_SCAN_COMPLETE)
        )
        localBroadcastMgr.registerReceiver(broadcastRvcr, IntentFilter(PROFILE_LOADED_ACTION))
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VOS_READY)
        )
        localBroadcastMgr.registerReceiver(broadcastRvcr, IntentFilter(PROFILE_THREAT_RESPONSE))
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_OVERLAY_DETECTED)
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_OVERLAY_DETECTED_DISABLE)
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_VIRTUAL_SPACE_DETECTED)
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr, IntentFilter(
                VGUARD_SCREEN_SHARING_DETECTED
            )
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr, IntentFilter(
                VGUARD_SIDELOADED_APP_WITH_ACCESSIBILITY_PERMISSION_DETECTED
            )
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_STATUS)
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_STOP_OVERLAY_SERVICE)
        )
        // Device-state detections — VPN arrives as VGUARD_NETWORK_DETECTED,
        // not as an ACTION_SCAN_COMPLETE threat class. Without these filters
        // the events never reach onReceive at all.
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_NETWORK_DETECTED)
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_DEVELOPER_OPTIONS_ENABLED)
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_ACTION_ADB_DEBUGGING_STATUS)
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_VIRTUAL_TAP_DETECTED)
        )
        localBroadcastMgr.registerReceiver(
            broadcastRvcr,
            IntentFilter(VGuardBroadcastReceiver.VGUARD_AIRDROID_PORT_IS_OPEN)
        )
    }

    /** VGUARD_NETWORK_TYPES arrives as an array of VGuardNetworkType enums. */
    private fun getArrayNetworkTypes(intent: Intent): List<String> {
        val raw = intent.getSerializableExtra(VGUARD_NETWORK_TYPES) as? Array<*>
            ?: return emptyList()
        return raw.mapNotNull { it?.toString() }
    }

    private fun handleVguardError(error: Int) {
        sendVguardEvent("VGUARD_ERROR", error)
    }

    private fun showAlert(message: String) {
        sendVguardEvent("VGUARD_ALERT", message)
    }

    private fun getArrayThreats(intent: Intent): MutableList<Map<String, String>> {
        val detectedThreats =
            intent.getParcelableArrayListExtra<Parcelable>(VGuardBroadcastReceiver.SCAN_COMPLETE_RESULT) as ArrayList<Parcelable>?
        val builder = java.lang.StringBuilder()
        val arrayData = mutableListOf<Map<String, String>>()
        for (info in detectedThreats!!) {
            val threatInfo = info as BasicThreatInfo
            val infoMap = mutableMapOf<String, String>()
            infoMap["ThreatClass"] = threatInfo.threatClass
            infoMap["ThreatInfo"] = threatInfo.threatInfo
            infoMap["ThreatName"] = threatInfo.threatName
            infoMap["ThreatPackageID"] = threatInfo.threatPackage
            arrayData.add(infoMap)
            // print log
            val infoStr = info.toString()
            builder.append(infoStr).append("\n")

            when (threatInfo.threatClass) {
                VkeyErrorCode.THREAT_ROOT_JAILBREAK -> {
                    sendVguardEvent("THREAT_DETECTED", mapOf("threatClass" to VkeyErrorCode.THREAT_ROOT_JAILBREAK, "infoMap" to infoMap))
                }

                VkeyErrorCode.THREAT_RATS -> {
                    sendVguardEvent("THREAT_DETECTED", mapOf("threatClass" to VkeyErrorCode.THREAT_RATS, "infoMap" to infoMap))
                }

                VkeyErrorCode.THREAT_APPLICATION_TAMPERING -> {
                    sendVguardEvent("THREAT_DETECTED", mapOf("threatClass" to VkeyErrorCode.THREAT_APPLICATION_TAMPERING, "infoMap" to infoMap))
                }

                VkeyErrorCode.THREAT_RUNTIME_TAMPERING -> {
                    sendVguardEvent("THREAT_DETECTED", mapOf("threatClass" to VkeyErrorCode.THREAT_RUNTIME_TAMPERING, "infoMap" to infoMap))
                }

                VkeyErrorCode.THREAT_LIBRARIES_TAMPERING -> {
                    sendVguardEvent("THREAT_DETECTED", mapOf("threatClass" to VkeyErrorCode.THREAT_LIBRARIES_TAMPERING, "infoMap" to infoMap))
                }

                VkeyErrorCode.THREAT_MALWARE -> {
                    sendVguardEvent("THREAT_DETECTED", mapOf("threatClass" to VkeyErrorCode.THREAT_MALWARE, "infoMap" to infoMap))
                }
            }
        }
        return arrayData
    }

    private fun setupVGuard(context: Context?) {
        mContext = context
        initVGuardBroadcastReceiver()
        try {
            Log.d(TAG, "setupVGuard called")
            val builder = VGuardFactory.Builder()
                //false - enable, true - disable
                .setAllowsArbitraryNetworking(false)
                .setDebugable(true)
                .setVGExceptionHandler(this)
                .setMemoryConfiguration(MemoryConfiguration.DEFAULT)
            VGuardFactory().getVGuard(mContext, builder)
        } catch (e: Exception) {
            Log.e(TAG, "A serious exception has occurred within V-Guard", e)
        }
    }

    override fun handleException(e: Exception) {
        createVGuardInstance()
        val sVGuardErrorCode = e.message!!
        Log.d(TAG, "sVGuardErrorCode:  $sVGuardErrorCode")
        sendVguardEvent("VGUARD_ERROR", sVGuardErrorCode)
        if (sVGuardErrorCode.equals(VkeyErrorCode.VGUARD_ERROR_VOS_TRUST_STORAGE_FAILED, ignoreCase = true)) {
            // reset VOS
            if (vGuardMgr != null) {
                vGuardMgr!!.resetVOSTrustedStorage()
            }
            destroy()
            setupVGuard(mContext)
        } else if (sVGuardErrorCode.equals(
                VkeyErrorCode.VGUARD_ERROR_EMULATOR_DETECTED,
                ignoreCase = true
            ) || sVGuardErrorCode.equals(VkeyErrorCode.VOS_EMULATOR_DETECTED.toString(), ignoreCase = true)
        ) {
            sendVguardEvent("VOS_READY", VkeyErrorCode.VOS_EMULATOR_DETECTED)
        }
    }


    private fun createVGuardInstance() {
        if (vGuardMgr == null) {
            vGuardMgr = VGuardFactory.getInstance() as VGuard
            hook = ActivityLifecycleHook(vGuardMgr)
        }
    }

    fun onActivityCreated(activity: Activity, bundle: Bundle?) {
        countActivity++
        Log.d(TAG, "onActivityCreated - countActivity: $countActivity - activityName: $activity")

        // ปิด native block page ให้ Flutter แสดงของตัวเองแทน
        if (activity.javaClass.name == "com.vkey.android.vguard.VGFullScreenDialogActivity") {
            Log.d(TAG, "VGFullScreenDialogActivity intercepted — finishing")
            activity.finish()
            return
        }

        if (vGuardMgr == null && activity is MainActivity) {
            setupVGuard(activity.applicationContext)
        }
    }

    fun onActivityResumed(activity: Activity) {
        Log.d(TAG, "onActivityResumed - countActivity: $countActivity - activityName: $activity")
        if (vGuardMgr != null) {
            vGuardMgr!!.onResume(hook, activity)
        }
    }

    fun onActivityPaused(activity: Activity) {
        Log.d(TAG, "onActivityPaused - countActivity: $countActivity - activityName: $activity")
        if (vGuardMgr != null) {
            vGuardMgr!!.onPause(hook)
        }
    }

    fun onActivityDestroyed(activity: Activity) {
        countActivity--
        Log.d(TAG, "onActivityDestroyed - countActivity: $countActivity")
        if (vGuardMgr != null && countActivity <= 0) {
            destroy()
        }
    }

   private fun destroy() {
        if (broadcastRvcr != null) {
            try {
                LocalBroadcastManager.getInstance(mContext).unregisterReceiver(broadcastRvcr)
            } catch (e: Exception) {
                Log.e(TAG, "Ex: " + e.message)
            }
        }
        if (vGuardMgr != null) {
            // Stop VKEY
            Log.d(TAG, "------ destroy Vguard")
            vGuardMgr!!.destroy()
            vGuardMgr = null
        }
       countActivity = 0
    }

    val isIsolatedProcess: Boolean
        get() = isIsolated(Process.myUid())

    private fun isIsolated(uid: Int): Boolean {
        var mUid = uid
        mUid %= PER_USER_RANGE
        return mUid in FIRST_ISOLATED_UID..LAST_ISOLATED_UID || mUid in FIRST_APP_ZYGOTE_ISOLATED_UID..LAST_APP_ZYGOTE_ISOLATED_UID
    }


    companion object {
        const val TAG = "VKeyAppProtection"
        private const val PROFILE_LOADED_ACTION = "vkey.android.vguard.PROFILE_LOADED"
        private const val VOS_FIRMWARE_RETURN_CODE_KEY = "vkey.android.vguard.FIRMWARE_RETURN_CODE"
        private const val PROFILE_THREAT_RESPONSE = "vkey.android.vguard.PROFILE_THREAT_RESPONSE"
        const val VGUARD_SCREEN_SHARING_DETECTED =
            "vkey.android.vguard.VGUARD_SCREEN_SHARING_DETECTED"
        const val VGUARD_SIDELOADED_APP_WITH_ACCESSIBILITY_PERMISSION_DETECTED =
            "vkey.android.vguard.VGUARD_SIDELOADED_APP_WITH_ACCESSIBILITY_PERMISSION_DETECTED"
        const val VGUARD_SIDELOADED_PACKAGE_ID = "vkey.android.vguard.VGUARD_SIDELOADED_PACKAGE_ID"
        const val VGUARD_SIDELOADED_SOURCE = "vkey.android.vguard.VGUARD_SIDELOADED_SOURCE"
        const val VGUARD_INIT_STATUS = "vkey.android.vguard.init_status"
        private var countActivity = 0
        private var mContext: Context? = null
        private var instance: VKeyAppProtection? = null

        fun getInstance(): VKeyAppProtection? {
            if (instance == null) {
                instance = VKeyAppProtection()
                instance!!.startTime = System.nanoTime()
            }
            return instance
        }

        const val LAST_ISOLATED_UID = 99999
        const val PER_USER_RANGE = 100000
        const val LAST_APP_ZYGOTE_ISOLATED_UID = 98999
        const val FIRST_APP_ZYGOTE_ISOLATED_UID = 90000
        const val FIRST_ISOLATED_UID = 99000
    }


    override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
        this.mEventSink = events
        if (events != null && pendingEvents.isNotEmpty()) {
            for (event in pendingEvents) {
                events.success(event)
            }
            pendingEvents.clear()
        }
    }

    override fun onCancel(arguments: Any?) {
        mEventSink = null
        messageChannel = null
    }

   private fun sendVguardEvent(eventName: String, data: Any?) {
        val event = mutableMapOf("name" to eventName, "data" to data)
        val sink = mEventSink
        if (sink != null) {
            sink.success(event)
        } else {
            Log.d(TAG, "EventSink not available, queueing event: $eventName")
            pendingEvents.add(event)
        }
    }

    override fun onMethodCall(@NonNull call: MethodCall, @NonNull result: MethodChannel.Result) {
        when (call.method) {
            // Every branch below must terminate the Result exactly once —
            // a branch that returns without calling success/error leaves the
            // Dart-side `await invokeMethod(...)` pending forever.
            "requestScan" -> {
                val vguard = vGuardMgr
                if (vguard == null) {
                    result.error("VGUARD_NOT_READY", "V-Guard is not initialized yet", null)
                } else {
                    vguard.requestScan()
                    result.success(true)
                }
            }

            "resetVOSTrustedStorage" -> {
                val vguard = vGuardMgr
                if (vguard == null) {
                    result.error("VGUARD_NOT_READY", "V-Guard is not initialized yet", null)
                } else {
                    result.success(vguard.resetVOSTrustedStorage())
                }
            }

            "allowsArbitraryNetworking" -> {
                val vguard = vGuardMgr
                val allow: Boolean? = call.argument("allow")
                if (vguard == null) {
                    result.error("VGUARD_NOT_READY", "V-Guard is not initialized yet", null)
                } else if (allow == null) {
                    result.error("BAD_ARGS", "Missing required argument 'allow'", null)
                } else {
                    vguard.allowsArbitraryNetworking(allow)
                    result.success(true)
                }
            }

            "setLoggerBaseUrl" -> {
                val tlaUrl: String = call.argument<String?>("value").toString()
                VosWrapper.getInstance(mContext).setLoggerBaseUrl(tlaUrl)
                result.success(true)
            }

            "forceSyncLogs" -> {
                // VosWrapper.getInstance(activity).forceSyncLogs();
                result.success(true)
            }

            else -> {
                result.notImplemented()
            }
        }
    }

}