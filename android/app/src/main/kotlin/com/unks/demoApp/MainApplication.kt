package com.unks.demoApp

import android.app.Activity
import android.app.Application
import android.os.Bundle
import io.flutter.app.FlutterApplication

class MainApplication : FlutterApplication(), Application.ActivityLifecycleCallbacks {

    private val TAG = "MainApplication"

    private var vKeyAppProtection: VKeyAppProtection? = null


    override fun onCreate() {
        super.onCreate()
        vKeyAppProtection = VKeyAppProtection.getInstance()
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        vKeyAppProtection?.onActivityCreated(activity, savedInstanceState)
    }

    override fun onActivityStarted(activity: Activity) {
    }

    override fun onActivityResumed(activity: Activity) {
        vKeyAppProtection?.onActivityResumed(activity)
    }

    override fun onActivityPaused(activity: Activity) {
        vKeyAppProtection?.onActivityPaused(activity)
    }

    override fun onActivityStopped(activity: Activity) {

    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {

    }

    override fun onActivityDestroyed(activity: Activity) {
        vKeyAppProtection?.onActivityDestroyed(activity)
    }


}