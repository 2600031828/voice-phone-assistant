package com.example.voiceassistant

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.speech.RecognizerIntent
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private val speechRequestCode = 1001

    // Replace with your deployed backend URL (or laptop IP on the same Wi-Fi)
    private val host = "10" + "." + "17" + "." + "248" + "." + "228"
    private val port = "8000"
    private val route = "/command"
    private val backendUrl = "http://" + host + ":" + port + route

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        statusText = TextView(this).apply {
            text = "Tap the button and speak a command"
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 48)
        }

        val speakButton = Button(this).apply {
            text = "Speak Command"
            setOnClickListener { startVoiceInput() }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(statusText)
            addView(speakButton)
        }

        setContentView(layout)
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say something like: Set alarm for 7 AM")
        }
        startActivityForResult(intent, speechRequestCode)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == speechRequestCode && resultCode == RESULT_OK) {
            val spoken = data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull() ?: return
            statusText.text = "You said: \"$spoken\"\nProcessing..."
            sendToBackend(spoken)
        }
    }

    private fun sendToBackend(text: String) {
        thread {
            try {
                val conn = (URL(backendUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                }

                val payload = JSONObject().put("text", text).toString()
                OutputStreamWriter(conn.outputStream).use { it.write(payload) }

                val body = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(body)

                runOnUiThread { handleAction(json) }
            } catch (e: Exception) {
                runOnUiThread {
                    statusText.text = "Could not reach backend: ${e.message}"
                }
            }
        }
    }

    private fun handleAction(json: JSONObject) {
        val action = json.optString("action")
        val reply = json.optString("spoken_reply", "Done")
        statusText.text = reply

        when (action) {
            "set_alarm" -> {
                val hour = json.optInt("hour", 7)
                val minute = json.optInt("minute", 0)
                val alarmIntent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, minute)
                    putExtra(AlarmClock.EXTRA_MESSAGE, "Voice Assistant Alarm")
                }
                startActivity(alarmIntent)
            }
            "send_text" -> {
                val message = json.optString("message", "")
                val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
                    putExtra("sms_body", message)
                }
                startActivity(smsIntent)
            }
        }
    }
}
