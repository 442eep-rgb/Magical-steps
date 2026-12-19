package org.stepaccess.app

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class PermissionsRationaleActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            TextView(this).apply {
                setPadding(32, 32, 32, 32)
                text = getString(R.string.health_permissions_rationale)
                textSize = 18f
            }
        )
    }
}
