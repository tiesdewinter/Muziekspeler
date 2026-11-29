package nl.muziekslot

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.*

class SettingsActivity : Activity() {
    private lateinit var col: LinearLayout
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(48), dp(24), dp(32)) }
        setContentView(ScrollView(this).apply { addView(col) })
        build()
    }

    private fun build() {
        col.removeAllViews()
        text("Instellingen", 28f, Color.WHITE)
        button("Voorbeeld tonen") { startActivity(Intent(this, LockActivity::class.java).putExtra("demo", true)) }

        section("Klok en datum")
        switch("Klok tonen", "clockOn", 1)
        radio("Uursindeling", "hours", listOf("Zoals systeem", "12 uur", "24 uur"), 0)
        switch("Datumregel tonen", "date", 1)
        slider("Klokgrootte", "clockSize", 48, 120, 80, " sp")

        section("Layout")
        radio("Hoes", "artMode", listOf("Vierkant", "Vullend"), 0)
        slider("Hoekafronding hoes", "radius", 0, 40, 24, " dp")
        switch("Vervaagde hoes als achtergrond", "blur", 1)

        section("Normaal scherm")
        slider("Extra dimmen", "dimNormal", 0, 70, 0, "%")

        section("Always-on modus")
        slider("Start na", "aodDelay", 10, 120, 30, " sec")
        slider("Helderheid", "aodBright", 0, 30, 1, "%")
        slider("Extra dimmen", "aodDim", 0, 70, 0, "%")

        button("Standaardinstellingen herstellen") { Prefs.reset(this); build() }
    }

    private fun text(t: String, size: Float, color: Int) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color); setPadding(0, dp(4), 0, dp(4))
    }.also { col.addView(it) }

    private fun section(t: String) { text(t, 14f, 0xFFA8C7FA.toInt()).setPadding(0, dp(28), 0, dp(4)) }

    private fun button(t: String, a: () -> Unit) {
        col.addView(Button(this).apply { text = t; setOnClickListener { a() } })
    }

    private fun switch(t: String, key: String, def: Int) {
        col.addView(Switch(this).apply {
            text = t; textSize = 16f; setTextColor(Color.WHITE); setPadding(0, dp(8), 0, dp(8))
            isChecked = Prefs.get(this@SettingsActivity, key, def) == 1
            setOnCheckedChangeListener { _, c -> Prefs.put(this@SettingsActivity, key, if (c) 1 else 0) }
        })
    }

    private fun radio(t: String, key: String, opts: List<String>, def: Int) {
        text(t, 16f, Color.WHITE).setPadding(0, dp(12), 0, 0)
        val g = RadioGroup(this)
        opts.forEachIndexed { i, o -> g.addView(RadioButton(this).apply { id = i + 1; text = o; setTextColor(Color.WHITE) }) }
        g.check(Prefs.get(this, key, def) + 1)
        g.setOnCheckedChangeListener { _, id -> Prefs.put(this, key, id - 1) }
        col.addView(g)
    }

    private fun slider(t: String, key: String, min: Int, max: Int, def: Int, unit: String) {
        val v = Prefs.get(this, key, def).coerceIn(min, max)
        val lbl = text("$t: $v$unit", 16f, Color.WHITE)
        lbl.setPadding(0, dp(12), 0, 0)
        col.addView(SeekBar(this).apply {
            this.max = max; this.min = min; progress = v
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    lbl.text = "$t: $p$unit"; Prefs.put(this@SettingsActivity, key, p)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
    }
}
