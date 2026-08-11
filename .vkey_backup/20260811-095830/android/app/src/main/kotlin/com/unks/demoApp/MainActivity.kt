package com.unks.demoApp

import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import com.google.android.gms.common.GoogleApiAvailability
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugins.GeneratedPluginRegistrant

class MainActivity: FlutterActivity() {

    private val TAG = "MainActivity"
    private var vKeyAppProtection: VKeyAppProtection? = null


    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        GeneratedPluginRegistrant.registerWith(flutterEngine);
        Log.d(TAG, "LN>> configureFlutterEngine ----")
        vKeyAppProtection = VKeyAppProtection.getInstance()
        vKeyAppProtection?.initChannels(flutterEngine)
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        Log.d(TAG, "LN>> onCreate ---- 0")
        super.onCreate(savedInstanceState)
        Log.d(TAG, "LN>> onCreate ---- 1")

        checkGooglePlayServices()

       // checkOverlayPermission()


    }

    private fun checkOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
              //  showDialogAskPermissionOverlay()
                Log.d(TAG, "showDialogAskPermissionOverlay")
            } else {
                // do something
            }
        } else {
            // do something

        }
    }


    private fun checkGooglePlayServices() {
        GoogleApiAvailability.getInstance()
            .makeGooglePlayServicesAvailable(this)
            .addOnSuccessListener { Log.d(TAG, "makeGooglePlayServicesAvailable().onSuccess()") }
            .addOnFailureListener(this) { e ->
                Log.d(TAG, "makeGooglePlayServicesAvailable().onFailure()")
                e.printStackTrace()
                Toast.makeText(
                    this@MainActivity,
                    "Google Play services upgrade required",
                    Toast.LENGTH_SHORT
                ).show()

                // can't proceed without GPS; quit
                this@MainActivity.finish() // this causes a crash
            }
    }


}
