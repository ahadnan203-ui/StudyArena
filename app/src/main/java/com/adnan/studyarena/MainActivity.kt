package com.adnan.studyarena

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.*
import org.json.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var web: WebView
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this).apply {
            setBackgroundColor(0xFFF1F5F9.toInt())
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true
            addJavascriptInterface(ArenaBridge(this@MainActivity, this), "ArenaBridge")
            loadUrl("file:///android_asset/index.html")
        }
        setContentView(web)
    }
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 888 && resultCode == RESULT_OK && data?.data != null) {
            val txt = runCatching { contentResolver.openInputStream(data.data!!)?.bufferedReader()?.use { it.readText() } ?: "" }.getOrDefault("")
            web.post { web.evaluateJavascript("window.onFileLoaded(${JSONObject.quote(txt.take(15000))})", null) }
        }
    }
}

class ArenaBridge(private val act: Activity, private val web: WebView) {
    private val prefs = act.getSharedPreferences("study_arena_prefs", Context.MODE_PRIVATE)
    private val exec = Executors.newSingleThreadExecutor()

    @JavascriptInterface fun saveData(json: String) { prefs.edit().putString("arena_data", json).apply() }
    @JavascriptInterface fun loadData(): String = prefs.getString("arena_data", "") ?: ""
    @JavascriptInterface fun pickTextFile() {
        act.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "text/*" }, 888)
    }

    private fun findBestModel(key: String): String {
        return runCatching {
            val c = (URL("https://generativelanguage.googleapis.com/v1beta/models?key=$key").openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000; readTimeout = 8000
            }
            val body = (if (c.responseCode in 200..299) c.inputStream else c.errorStream).bufferedReader().readText()
            c.disconnect()
            val models = JSONObject(body).optJSONArray("models") ?: return "models/gemini-2.0-flash"
            var fallback = ""
            for (i in 0 until models.length()) {
                val m = models.getJSONObject(i)
                val name = m.optString("name", "")
                val methods = m.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
                if (methods.contains("generateContent") && name.contains("gemini") && !name.contains("tts") && !name.contains("image") && !name.contains("audio") && !name.contains("robotics")) {
                    if (name.contains("2.0-flash") || name.contains("flash-lite")) return name; if (name.contains("flash") && fallback.isEmpty()) fallback = name
                    if (fallback.isEmpty()) fallback = name
                }
            }
            fallback.ifEmpty { "models/gemini-2.0-flash" }
        }.getOrDefault("models/gemini-2.0-flash")
    }

    @JavascriptInterface fun generateMcqs(apiKey: String, sourceText: String, topic: String, count: Int) {
        exec.execute {
            try {
                val key = apiKey.trim()
                val model = findBestModel(key)
                val prompt = "Create $count Bengali HSC-level multiple choice questions from the following text. Topic: '$topic'. Return ONLY a JSON array where each object has: q (question string), opts (array of 4 option strings), ans (integer 0-3), topic (string), exp (short Bengali explanation). Text:\n" + sourceText.take(12000)
                val body = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                    put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
                }
                val url = URL("https://generativelanguage.googleapis.com/v1beta/$model:generateContent?key=$key")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; doOutput = true; connectTimeout = 20000; readTimeout = 90000
                    setRequestProperty("Content-Type", "application/json")
                }
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val resp = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().readText()
                conn.disconnect()
                if (code !in 200..299) {
                    val errMsg = runCatching { JSONObject(resp).getJSONObject("error").getString("message") }.getOrDefault("Error $code")
                    web.post { web.evaluateJavascript("window.onAiError(${JSONObject.quote(errMsg)})", null) }
                    return@execute
                }
                val text = JSONObject(resp).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
                val clean = text.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                val arr = JSONArray(clean)
                web.post { web.evaluateJavascript("window.onAiMcqs($arr)", null) }
            } catch (e: Exception) {
                web.post { web.evaluateJavascript("window.onAiError(${JSONObject.quote("Error: ${e.message ?: "Failed"}")})", null) }
            }
        }
    }

    @JavascriptInterface fun printResult() {
        web.post {
            val pm = act.getSystemService(Context.PRINT_SERVICE) as PrintManager
            pm.print("Study arena Result Sheet", web.createPrintDocumentAdapter("Study_Arena_Result"), PrintAttributes.Builder().build())
        }
    }
}
