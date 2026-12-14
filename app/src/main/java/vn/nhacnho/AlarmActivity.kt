package vn.nhacnho

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Màn hình toàn màn hình khi báo thức kêu (kể cả lúc khoá máy). */
class AlarmActivity : ComponentActivity() {
    private var itemId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        itemId = intent.getIntExtra(EXTRA_ID, -1)
        val label = Repo.get(this).find(itemId)?.title ?: tr("Báo thức", "Alarm")
        val now = Notifications.hm(System.currentTimeMillis())

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(now, fontSize = 80.sp, fontWeight = FontWeight.Light)
                        Spacer(Modifier.height(8.dp))
                        Text(label, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(64.dp))
                        Button(
                            onClick = { dismiss() },
                            modifier = Modifier.fillMaxWidth().height(64.dp),
                        ) { Text(tr("Tắt", "Dismiss"), fontSize = 22.sp) }
                        Spacer(Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = { snooze() },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                        ) { Text(tr("Báo lại sau $SNOOZE_MINUTES phút", "Snooze $SNOOZE_MINUTES min"), fontSize = 18.sp) }
                    }
                }
            }
        }
    }

    private fun dismiss() {
        Notifications.cancel(this, itemId)
        finish()
    }

    private fun snooze() {
        Notifications.cancel(this, itemId)
        AlarmScheduler.snooze(this, itemId)
        Toast.makeText(this, tr("Báo lại sau $SNOOZE_MINUTES phút", "Snoozed for $SNOOZE_MINUTES min"), Toast.LENGTH_SHORT).show()
        finish()
    }
}
