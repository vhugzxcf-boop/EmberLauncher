package com.example.asdd

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object GameStore {
    private const val PREFS = "launcher"
    private const val KEY_PATH = "gamePath"

    fun getPath(c: Context): String =
        c.getSharedPreferences(PREFS, 0).getString(KEY_PATH, "") ?: ""

    fun setPath(c: Context, p: String) {
        c.getSharedPreferences(PREFS, 0).edit().putString(KEY_PATH, p.trim()).apply()
    }

    fun jsDir(c: Context): File? {
        val p = getPath(c)
        if (p.isEmpty()) return null
        val root = File(p)
        val www = File(root, "www/js")
        val js = File(root, "js")
        return when {
            www.isDirectory -> www
            js.isDirectory -> js
            else -> null
        }
    }

    fun pluginsDir(c: Context): File? = jsDir(c)?.let { File(it, "plugins") }
    fun pluginsFile(c: Context): File? = jsDir(c)?.let { File(it, "plugins.js") }

    fun backupRoot(c: Context): File? {
        val p = getPath(c)
        if (p.isEmpty()) return null
        val root = File(p)
        return File(root.parentFile ?: root, "LauncherBackups/${root.name}")
    }

    fun readPlugins(c: Context): JSONArray? = try {
        val text = pluginsFile(c)!!.readText()
        JSONArray(text.substring(text.indexOf('['), text.lastIndexOf(']') + 1))
    } catch (e: Exception) {
        null
    }

    private fun writePlugins(c: Context, arr: JSONArray) {
        pluginsFile(c)!!.writeText("var \$plugins =\n" + arr.toString() + ";\n")
    }

    fun indexOf(arr: JSONArray, name: String): Int {
        for (i in 0 until arr.length()) {
            if (arr.getJSONObject(i).optString("name") == name) return i
        }
        return -1
    }

    fun setEnabled(c: Context, name: String, on: Boolean) {
        val arr = readPlugins(c) ?: JSONArray()
        val idx = indexOf(arr, name)
        if (idx >= 0) {
            arr.getJSONObject(idx).put("status", on)
        } else {
            arr.put(
                JSONObject().put("name", name).put("status", on)
                    .put("description", "").put("parameters", JSONObject())
            )
        }
        writePlugins(c, arr)
    }

    fun removeEntry(c: Context, name: String) {
        val arr = readPlugins(c) ?: return
        val idx = indexOf(arr, name)
        if (idx < 0) return
        val out = JSONArray()
        for (i in 0 until arr.length()) if (i != idx) out.put(arr.get(i))
        writePlugins(c, out)
    }

    fun backup(c: Context): File? {
        val root = backupRoot(c) ?: return null
        val pDir = pluginsDir(c) ?: return null
        val pFile = pluginsFile(c) ?: return null
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        val dest = File(root, stamp)
        dest.mkdirs()
        pDir.copyRecursively(File(dest, "plugins"), true)
        pFile.copyTo(File(dest, "plugins.js"), true)
        return dest
    }

    fun restore(c: Context, backup: File) {
        val pDir = pluginsDir(c) ?: return
        val pFile = pluginsFile(c) ?: return
        pDir.deleteRecursively()
        File(backup, "plugins").copyRecursively(pDir, true)
        File(backup, "plugins.js").copyTo(pFile, true)
    }

    fun ensureStorage(a: Activity): Boolean {
        if (Build.VERSION.SDK_INT >= 30) {
            if (!Environment.isExternalStorageManager()) {
                Toast.makeText(a, "Разрешите доступ ко всем файлам", Toast.LENGTH_LONG).show()
                a.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:${a.packageName}")
                    )
                )
                return false
            }
        } else if (ContextCompat.checkSelfPermission(a, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                a,
                arrayOf(
                    Manifest.permission.WRITE_EXTERNAL_STORAGE,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ),
                1
            )
            return false
        }
        return true
    }
}

object Ui {
    const val BG = 0xFF1A0510.toInt()
    const val CARD = 0xFF2E0A1C.toInt()
    const val BTN = 0xFF3A1226.toInt()
    const val AMBER = 0xFFFFB300.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
    const val MUTED = 0xFFC9A58A.toInt()

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun label(c: Context, t: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val tv = TextView(c)
        tv.text = t
        tv.textSize = size
        tv.setTextColor(color)
        if (bold) tv.setTypeface(tv.typeface, Typeface.BOLD)
        return tv
    }

    fun button(c: Context, t: String, onClick: () -> Unit): Button {
        val b = Button(c)
        b.text = t
        b.isAllCaps = false
        b.setTextColor(AMBER)
        b.setBackgroundColor(BTN)
        b.setOnClickListener { onClick() }
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(c, 6)
        lp.marginEnd = dp(c, 6)
        b.layoutParams = lp
        return b
    }

    fun card(c: Context): LinearLayout {
        val l = LinearLayout(c)
        l.orientation = LinearLayout.VERTICAL
        l.setBackgroundColor(CARD)
        val p = dp(c, 12)
        l.setPadding(p, p, p, p)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(c, 8)
        l.layoutParams = lp
        return l
    }
}
