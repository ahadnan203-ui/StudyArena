package com.adnan.studyarena

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.*

class MainActivity : Activity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val web = WebView(this).apply {
            setBackgroundColor(0xFFF1F5F9.toInt())
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            addJavascriptInterface(ArenaBridge(this@MainActivity, this), "ArenaBridge")
            loadUrl("file:///android_asset/index.html")
        }
        setContentView(web)
    }
}

class ArenaBridge(private val act: Activity, private val web: WebView) {
    private val prefs = act.getSharedPreferences("study_arena_prefs", Context.MODE_PRIVATE)

    @JavascriptInterface fun saveData(json: String) { prefs.edit().putString("arena_data", json).apply() }
    @JavascriptInterface fun loadData(): String = prefs.getString("arena_data", "") ?: ""

    @JavascriptInterface fun printResult() {
        web.post {
            val pm = act.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val adapter = web.createPrintDocumentAdapter("Study_Arena_Result")
            pm.print("Study arena Result Sheet", adapter, PrintAttributes.Builder().build())
        }
    }
}
