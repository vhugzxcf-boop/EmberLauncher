package com.example.asdd

import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class ModsActivity : AppCompatActivity() {

    private val modsUrl =
        "https://raw.githubusercontent.com/vhugzxcf-boop/EmberLauncher/main/mods.json"

    private lateinit var list: LinearLayout
    private lateinit var pathText: TextView
    private var modsCache: JSONArray? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        val p = Ui.dp(this, 16)
        root.setPadding(p, p, p, p)
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.BG)
        scroll.addView(root)
        setContentView(scroll)

        root.addView(Ui.label(this, "Менеджер модов", 24f, Ui.AMBER, true))
        pathText = Ui.label(this, "", 13f, Ui.MUTED)
        root.addView(pathText)
        root.addView(Ui.button(this, "Папка игры") { chooseFolder() })
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        root.addView(list)
    }

    override fun onResume() {
        super.onResume()
        if (GameStore.ensureStorage(this)) refresh()
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun chooseFolder() {
        val input = EditText(this)
        input.setText(GameStore.getPath(this).ifEmpty { "/storage/emulated/0/JoiPlay/games/" })
        AlertDialog.Builder(this)
            .setTitle("Папка игры")
            .setMessage("Путь к папке игры (внутри должна быть папка js или www)")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                GameStore.setPath(this, input.text.toString())
                refresh()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun refresh() {
        val path = GameStore.getPath(this)
        pathText.text = if (path.isEmpty()) "Папка игры не выбрана" else path
        list.removeAllViews()
        if (GameStore.pluginsDir(this) == null) {
            list.addView(
                Ui.label(this, "Укажите папку игры (где лежит js или www).", 14f, Ui.WHITE)
            )
            return
        }
        modsCache?.let { render(it); return }
        list.addView(Ui.label(this, "Загрузка списка...", 14f, Ui.WHITE))
        Thread {
            try {
                val conn = URL(modsUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                val arr = JSONObject(conn.inputStream.bufferedReader().readText())
                    .getJSONArray("mods")
                runOnUiThread { modsCache = arr; render(arr) }
            } catch (e: Exception) {
                runOnUiThread {
                    list.removeAllViews()
                    list.addView(Ui.label(this, "Не удалось загрузить список модов", 14f, Ui.WHITE))
                }
            }
        }.start()
    }

    private fun render(mods: JSONArray) {
        list.removeAllViews()
        val dir = GameStore.pluginsDir(this) ?: return
        val plugins = GameStore.readPlugins(this) ?: JSONArray()
        for (i in 0 until mods.length()) {
            val m = mods.getJSONObject(i)
            val file = m.getString("file")
            val name = file.removeSuffix(".js")
            val installed = File(dir, file).exists()
            val idx = GameStore.indexOf(plugins, name)
            val enabled = idx >= 0 && plugins.getJSONObject(idx).optBoolean("status")

            val card = Ui.card(this)
            card.addView(Ui.label(this, m.optString("name", name), 16f, Ui.WHITE, true))
            card.addView(
                Ui.label(
                    this,
                    "Версия ${m.optString("version")}\n${m.optString("description")}",
                    13f, Ui.MUTED
                )
            )
            val status = when {
                !installed -> "Не установлен"
                enabled -> "Включён"
                else -> "Выключен"
            }
            card.addView(Ui.label(this, status, 13f, Ui.AMBER))

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            if (!installed) {
                row.addView(Ui.button(this, "Установить") { install(m) })
            } else {
                row.addView(Ui.button(this, if (enabled) "Выключить" else "Включить") {
                    GameStore.setEnabled(this, name, !enabled)
                    refresh()
                })
                row.addView(Ui.button(this, "Удалить") { remove(file) })
            }
            card.addView(row)
            list.addView(card)
        }
    }

    private fun install(m: JSONObject) {
        val dir = GameStore.pluginsDir(this) ?: return
        toast("Установка...")
        Thread {
            try {
                GameStore.backup(this)
                val file = m.getString("file")
                val conn = URL(m.getString("url")).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                conn.inputStream.use { i ->
                    File(dir, file).outputStream().use { o -> i.copyTo(o) }
                }
                GameStore.setEnabled(this, file.removeSuffix(".js"), true)
                runOnUiThread { toast("Установлено"); refresh() }
            } catch (e: Exception) {
                runOnUiThread { toast("Ошибка: ${e.message}") }
            }
        }.start()
    }

    private fun remove(file: String) {
        val dir = GameStore.pluginsDir(this) ?: return
        try {
            GameStore.backup(this)
            File(dir, file).delete()
            GameStore.removeEntry(this, file.removeSuffix(".js"))
        } catch (e: Exception) {
            toast("Ошибка: ${e.message}")
        }
        refresh()
    }
}
