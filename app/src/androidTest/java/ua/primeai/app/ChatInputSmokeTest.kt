package ua.primeai.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatInputSmokeTest {
    @Test
    fun chatInputAcceptsTypedCharacters() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        assertNotNull("PRIME AI launch activity was not found", launchIntent)
        launchIntent!!.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(launchIntent)

        val device = UiDevice.getInstance(instrumentation)
        val input = device.wait(Until.findObject(By.desc("Поле повідомлення")), 15_000)
        assertNotNull("Chat message field is not visible", input)

        input!!.click()
        // Send characters through Android's input subsystem, not by calling EditText.setText().
        device.executeShellCommand("input text PRIME%stest%stext")
        device.wait(Until.hasObject(By.text("PRIME test text")), 3_000)

        assertEquals("Text typed through Android input must appear in the chat field",
            "PRIME test text", input.text)
    }
}
