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

        // Instrumentation targetContext is not an Activity; NEW_TASK is required.
        launchIntent!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        instrumentation.runOnMainSync {
            context.startActivity(launchIntent)
        }

        val device = UiDevice.getInstance(instrumentation)
        val input = device.wait(Until.findObject(By.clazz("android.widget.EditText")), 20_000)
        assertNotNull("Chat message field is not visible", input)

        input!!.click()
        device.executeShellCommand("input text PRIME%stest%stext")
        val textAppeared = device.wait(Until.hasObject(By.text("PRIME test text")), 5_000)
        assertEquals("Typed text must become visible in the chat field", true, textAppeared)
        assertEquals("Text typed through Android input must appear in the chat field",
            "PRIME test text", input.text)
    }
}
