package com.example.asdd

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class BackupsActivity : AppCompatActivity() {

    private lateinit var list: LinearLayout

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

        root.addView(Ui.label(this, "Резервные копии", 24f, Ui.AMBER, true))
        root.addView(
            Ui.label(
                this,
                "Копия плагинов и plugins.js хранится рядом с папкой игры. " +
                    "Копия создаётся автоматически перед установкой и удалением модов.",
                13f, Ui.MUTED
            )
        )
        root.addView(Ui.button(this, "Создать копию") {
            try {
                val d = GameStore.backup(this)
                toast(if (d == null) "Сначала выберите папку игры в менеджере модов" else "Копия создана")
            } catch (e: Exception) {
                toast("Ошибка: ${e.message}")
            }
            refresh()
        })
        list = LinearLayout(this)
        list.orientation = LinearLayout.VERTICAL
        root.addView(list)
    }

    override fun onResume() {
        super.onResume()
        if (GameStore.ensureStorage(this)) refresh()
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun refresh() {
        list.removeAllViews()
        val dirs = GameStore.backupRoot(this)?.listFiles()
            ?.filter { it.isDirectory }?.sortedByDescending { it.name } ?: emptyList()
        if (dirs.isEmpty()) {
            list.addView(Ui.label(this, "Копий пока нет", 14f, Ui.WHITE))
            return
        }
        for (d in dirs) {
            val card = Ui.card(this)
            card.addView(Ui.label(this, d.name, 15f, Ui.WHITE, true))
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.addView(Ui.button(this, "Восстановить") { confirmRestore(d) })
            row.addView(Ui.button(this, "Удалить") {
                d.deleteRecursively()
                refresh()
            })
            card.addView(row)
            list.addView(card)
        }
    }

    private fun confirmRestore(d: File) {
        AlertDialog.Builder(this)
            .setTitle("Восстановить?")
            .setMessage("Текущие плагины будут заменены копией ${d.name}. Перед этим создастся новая копия.")
            .setPositiveButton("Да") { _, _ ->
                Thread {
                    try {
                        GameStore.backup(this)
                        GameStore.restore(this, d)
                        runOnUiThread { toast("Восстановлено"); refresh() }
                    } catch (e: Exception) {
                        runOnUiThread { toast("Ошибка: ${e.message}") }
                    }
                }.start()
            }
            .setNegativeButton("Нет", null)
            .show()
    }
}
