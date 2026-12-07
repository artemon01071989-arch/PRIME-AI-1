package ua.primeai.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatInputVisibilityTest {
    @Test
    fun chatInputAcceptsAndDisplaysTypedText() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        instrumentation.startActivitySync(intent)

        val input = device.wait(Until.findObject(By.desc("Поле повідомлення")), 10_000)
        assertNotNull("Chat input must be present", input)
        assertTrue("Chat input must be visible", input!!.visibleBounds.height() > 0)

        input.click()
        input.setText("Перевірка введення PRIME AI")
        instrumentation.waitForIdleSync()

        assertEquals("Перевірка введення PRIME AI", input.text)
    }
}
