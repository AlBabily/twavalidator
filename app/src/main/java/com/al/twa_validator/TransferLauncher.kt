package com.al.twa_validator

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsCallback
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsService
import androidx.browser.customtabs.CustomTabsServiceConnection
import androidx.browser.customtabs.CustomTabsSession
import androidx.browser.trusted.TrustedWebActivityIntentBuilder
import org.json.JSONObject

class TransferLauncher(
    private val activity: AppCompatActivity,
) {
    private var customTabsClient: CustomTabsClient? = null
    private var customTabsSession: CustomTabsSession? = null
    private var serviceConnection: CustomTabsServiceConnection? = null

    private var targetUrl = ""
    private lateinit var webOrigin: Uri

    fun launch(savedInstanceState: Bundle?) {
        targetUrl = activity.getString(R.string.twa_url)
        webOrigin = Uri.parse(targetUrl)

        Log.d("CUSTOM_TAB_INIT", "Initializing with Target URL: $targetUrl")
        // 1. Establish background connection to the browser service
        bindCustomTabsService()
    }

    private fun bindCustomTabsService() {
        val packageName = CustomTabsClient.getPackageName(activity, null)

        if (packageName == null) {
            Log.e("CUSTOM_TAB_INIT", "CRITICAL ERROR: No browser found on this device!")
            return
        }

        serviceConnection = object : CustomTabsServiceConnection() {
            override fun onCustomTabsServiceConnected(name: ComponentName, client: CustomTabsClient) {
                customTabsClient = client
                customTabsClient?.warmup(0L)
                initializeSession()
            }

            override fun onServiceDisconnected(name: ComponentName) {
                customTabsClient = null
                customTabsSession = null
            }
        }

        CustomTabsClient.bindCustomTabsService(activity, packageName, serviceConnection!!)
    }

    private fun initializeSession() {
        val callback = object : CustomTabsCallback() {
            override fun onPostMessage(message: String, extras: Bundle?) {
                super.onPostMessage(message, extras)
                Log.d("CUSTOM_TAB_MSG", "Command received from web view: $message")

                when (message) {
                    "REQUEST_PERSON" -> {
                        Log.d("CUSTOM_TAB_INIT", "Valid request detected! Dispatched JSON data back...")
                        Handler(Looper.getMainLooper()).post {
                            sendPersonToWeb()
                        }
                    }

                    // NEW: Detect the termination string command
                    "FINISH_SESSION" -> {
                        Log.d("CUSTOM_TAB_INIT", "Termination command detected! Dismissing browser...")
                        Handler(Looper.getMainLooper()).post {

                            // 1. Create an intent pointing back to this exact same Activity
                            val intent = Intent(activity, HomeActivity::class.java).apply {
                                // This flag removes the Custom Tab overlay activity from the window stack
                                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                // This flag avoids recreating a new instance of your activity
                                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }

                            // 2. Launch the intent to bring ProfileWebActivity back to the foreground
                            onDestroy()
                            activity.startActivity(intent)

                        }
                    }
                }
            }

            override fun onMessageChannelReady(extras: Bundle?) {
                super.onMessageChannelReady(extras)
                Log.d("CUSTOM_TAB_INIT", "The communication bridge is open and ready!")
            }

            override fun onRelationshipValidationResult(relation: Int, requestedOrigin: Uri, result: Boolean, extras: Bundle?) {
                super.onRelationshipValidationResult(relation, requestedOrigin, result, extras)
                if (result) {
                    customTabsSession?.requestPostMessageChannel(webOrigin)
                }
            }

            override fun onNavigationEvent(navigationEvent: Int, extras: Bundle?) {
                super.onNavigationEvent(navigationEvent, extras)
                if (navigationEvent == 2) {
                    Log.d("CUSTOM_TAB_INIT", "Web page render completed. Waiting for interaction...")
                }
            }
        }

        customTabsSession = customTabsClient?.newSession(callback)

        if (customTabsSession != null) {
            customTabsSession?.validateRelationship(CustomTabsService.RELATION_USE_AS_ORIGIN, webOrigin, null)
            launchCustomTab()
        }
    }



    private fun launchCustomTab() {
        if (targetUrl.isEmpty()) return

        // 1. Build a specialized Trusted Web Activity Intent instead of a standard Custom Tab
        val twaBuilder = TrustedWebActivityIntentBuilder(Uri.parse(targetUrl))

        // 2. Pass your active validated customTabsSession into the builder engine
        val twaIntent = twaBuilder.build(customTabsSession!!)

        Log.d("CUSTOM_TAB_INIT", "Launching fullscreen TWA mode for URL: $targetUrl")

        // 3. Launch the immersive web layout context over your app screen task stack
        twaIntent.launchTrustedWebActivity(activity)
    }
    //"{\"type\":\"PERSON_DATA\",\"name\":\"John Doe\",\"age\":28,\"isDeveloper\":true,\"location\":\"Houston, TX\"}"

    /**
     * Constructs a structured Person JSON object and pushes it to the webpage
     */
    fun sendPersonToWeb() {
        val session = customTabsSession
        if (session != null) {
            try {
                // 1. Create a structured native JSON container
                val personJson = JSONObject().apply {
                    put("type", "PERSON_DATA") // A type key helps your JavaScript identify the payload
                    put("name", "John Doe")
                    put("age", 28)
                    put("isDeveloper", true)
                    put("location", "Houston, TX")
                }

                // 2. Convert the object into a standardized string format
                val jsonString = personJson.toString()

                // 3. Dispatch across your working secure bridge channel
                val success = session.postMessage(jsonString, null)
                Log.d("CUSTOM_TAB_SEND", "JSON Person delivery status: $success")

            } catch (e: Exception) {
                Log.e("CUSTOM_TAB_SEND", "Failed to build or serialize Person JSON payload", e)
            }
        } else {
            Log.w("CUSTOM_TAB_SEND", "Abort: Bridge session not available.")
        }
    }


    fun onDestroy() {
        serviceConnection?.let { activity.unbindService(it) }
    }

    fun onBackPressed() {

        // Close the current profile web layout container cleanly
        activity.finish()
    }
}