package com.cortex.app

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/** Нативные настройки в палитре Cortex. Открываются долгим нажатием на «cortex» или статус. */
object SettingsDialog {
    private const val BG = "#171513"
    private const val FG = "#F0EBE1"
    private const val MUTED = "#9A9188"
    private const val ACCENT = "#CF6143"

    private val pool = Executors.newSingleThreadExecutor()

    fun show(activity: MainActivity, store: SettingsStore, llm: LlmClient, onSaved: () -> Unit, onClosed: () -> Unit) {
        val cur = store.load()
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(8))
            setBackgroundColor(Color.parseColor(BG))
        }

        fun label(t: String) = TextView(activity).apply {
            text = t
            setTextColor(Color.parseColor(MUTED))
            textSize = 12f
            setPadding(0, dp(12), 0, dp(2))
            col.addView(this)
        }

        fun field(value: String, hint: String, password: Boolean = false, number: Boolean = false): EditText =
            EditText(activity).apply {
                setText(value)
                this.hint = hint
                setTextColor(Color.parseColor(FG))
                setHintTextColor(Color.parseColor("#5E574F"))
                textSize = 14f
                setSingleLine(true)
                inputType = when {
                    password -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    number -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                    else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                }
                col.addView(this, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }

        val title = TextView(activity).apply {
            text = "Настройки Cortex"
            setTextColor(Color.parseColor(FG))
            textSize = 20f
            typeface = Typeface.SERIF
            col.addView(this)
        }
        title.gravity = Gravity.START

        label("Провайдер")
        val providers = arrayOf("GigaChat API", "Локальная модель 3B Q4 (OpenAI-совместимый сервер)")
        val spinner = Spinner(activity)
        spinner.adapter = object : ArrayAdapter<String>(activity, android.R.layout.simple_spinner_dropdown_item, providers) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.setTextColor(Color.parseColor(FG))
                return v
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setTextColor(Color.parseColor(FG))
                v.setBackgroundColor(Color.parseColor("#1E1B18"))
                return v
            }
        }
        spinner.setSelection(if (cur.isLocal) 1 else 0)
        col.addView(spinner)

        val gigaBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val localBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        col.addView(gigaBox)
        col.addView(localBox)

        fun boxLabel(box: LinearLayout, t: String) = TextView(activity).apply {
            text = t
            setTextColor(Color.parseColor(MUTED))
            textSize = 12f
            setPadding(0, dp(12), 0, dp(2))
            box.addView(this)
        }

        fun boxField(box: LinearLayout, value: String, hint: String, password: Boolean = false): EditText =
            EditText(activity).apply {
                setText(value)
                this.hint = hint
                setTextColor(Color.parseColor(FG))
                setHintTextColor(Color.parseColor("#5E574F"))
                textSize = 14f
                setSingleLine(true)
                inputType = if (password) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                box.addView(this, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }

        boxLabel(gigaBox, "Authorization key (Base64 из личного кабинета GigaChat)")
        val gKey = boxField(gigaBox, cur.gigaKey, "ключ авторизации", password = true)
        boxLabel(gigaBox, "Scope")
        val gScope = boxField(gigaBox, cur.gigaScope, "GIGACHAT_API_PERS")
        boxLabel(gigaBox, "Модель")
        val gModel = boxField(gigaBox, cur.gigaModel, "GigaChat")
        boxLabel(gigaBox, "Базовый URL API")
        val gBase = boxField(gigaBox, cur.gigaBaseUrl, "https://gigachat.devices.sberbank.ru/api/v1")
        boxLabel(gigaBox, "URL авторизации (OAuth)")
        val gAuth = boxField(gigaBox, cur.gigaAuthUrl, "https://ngw.devices.sberbank.ru:9443/api/v2/oauth")

        boxLabel(localBox, "Адрес сервера (llama.cpp / Ollama / LM Studio)")
        val lBase = boxField(localBox, cur.localBaseUrl, "http://127.0.0.1:8080/v1")
        boxLabel(localBox, "Имя модели (3B, 4-bit Q4)")
        val lModel = boxField(localBox, cur.localModel, "llama-3.2-3b-instruct-q4_k_m")
        boxLabel(localBox, "API-ключ (если нужен)")
        val lKey = boxField(localBox, cur.localKey, "необязательно", password = true)
        val vision = CheckBox(activity).apply {
            text = "Модель понимает изображения"
            setTextColor(Color.parseColor(FG))
            isChecked = cur.localVision
            localBox.addView(this)
        }

        label("Таймаут ожидания ответа, сек (10–170)")
        val tOut = field(cur.timeoutSec.toString(), "120", number = true)
        label("Температура")
        val temp = field(cur.temperature.toString(), "0.7", number = true)
        label("Максимум токенов в ответе")
        val maxTok = field(cur.maxTokens.toString(), "2048", number = true)

        fun syncVisibility() {
            val local = spinner.selectedItemPosition == 1
            gigaBox.visibility = if (local) View.GONE else View.VISIBLE
            localBox.visibility = if (local) View.VISIBLE else View.GONE
        }
        syncVisibility()
        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: android.widget.AdapterView<*>?, v: View?, pos: Int, id: Long) = syncVisibility()
            override fun onNothingSelected(p: android.widget.AdapterView<*>?) {}
        }

        fun collect(): CortexSettings = CortexSettings(
            provider = if (spinner.selectedItemPosition == 1) CortexSettings.PROVIDER_LOCAL else CortexSettings.PROVIDER_GIGA,
            gigaKey = gKey.text.toString().trim(),
            gigaScope = gScope.text.toString().trim().ifEmpty { "GIGACHAT_API_PERS" },
            gigaModel = gModel.text.toString().trim().ifEmpty { "GigaChat" },
            gigaBaseUrl = gBase.text.toString().trim().ifEmpty { "https://gigachat.devices.sberbank.ru/api/v1" },
            gigaAuthUrl = gAuth.text.toString().trim().ifEmpty { "https://ngw.devices.sberbank.ru:9443/api/v2/oauth" },
            localBaseUrl = lBase.text.toString().trim(),
            localModel = lModel.text.toString().trim(),
            localKey = lKey.text.toString().trim(),
            localVision = vision.isChecked,
            timeoutSec = (tOut.text.toString().toIntOrNull() ?: 120).coerceIn(10, 170),
            temperature = (temp.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.7).coerceIn(0.0, 2.0),
            maxTokens = (maxTok.text.toString().toIntOrNull() ?: 2048).coerceIn(64, 32768)
        )

        val scroll = ScrollView(activity).apply {
            setBackgroundColor(Color.parseColor(BG))
            addView(col)
        }

        val dialog = AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setView(scroll)
            .setPositiveButton("Сохранить", null)
            .setNeutralButton("Проверить", null)
            .setNegativeButton("Закрыть", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.parseColor(ACCENT))
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(Color.parseColor(FG))
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.parseColor(MUTED))
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val s = collect()
                store.save(s)
                llm.invalidateToken()
                Toast.makeText(activity, "Сохранено", Toast.LENGTH_SHORT).show()
                onSaved()
                dialog.dismiss()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val s = collect()
                Toast.makeText(activity, "Проверяю подключение…", Toast.LENGTH_SHORT).show()
                pool.execute {
                    val msg = try {
                        llm.ping(s)
                    } catch (e: LlmHttpException) {
                        "Ошибка HTTP " + e.code + ": " + e.body.replace(Regex("\\s+"), " ").take(160)
                    } catch (e: Exception) {
                        "Ошибка: " + (e.message ?: e.javaClass.simpleName)
                    }
                    activity.runOnUiThread { Toast.makeText(activity, msg, Toast.LENGTH_LONG).show() }
                }
            }
        }
        dialog.window?.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
        )
        dialog.setOnDismissListener { onClosed() }
        dialog.show()
    }
}
