package ua.primeai.app.osint

import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.util.Locale

data class PhoneOsintSummary(
    val input: String, val normalizedE164: String?, val internationalFormat: String?,
    val nationalFormat: String?, val region: String?, val numberType: String?,
    val possible: Boolean, val validByNumberingPlan: Boolean, val notes: List<String>
)

/** Offline numbering-plan analysis only; it does not identify a subscriber or carrier. */
class PhoneOsintHelper {
    private val util = PhoneNumberUtil.getInstance()
    fun analyze(input: String, defaultRegion: String = "UA"): PhoneOsintSummary {
        val parsed = runCatching { util.parse(input.trim(), defaultRegion.uppercase(Locale.ROOT)) }.getOrNull()
        if (parsed == null) return PhoneOsintSummary(input, null, null, null, null, null, false, false, listOf("Номер не вдалося розібрати."))
        return PhoneOsintSummary(
            input, runCatching { util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164) }.getOrNull(),
            runCatching { util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL) }.getOrNull(),
            runCatching { util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.NATIONAL) }.getOrNull(),
            runCatching { util.getRegionCodeForNumber(parsed) }.getOrNull(),
            runCatching { util.getNumberType(parsed).name }.getOrNull(),
            util.isPossibleNumber(parsed), util.isValidNumber(parsed),
            listOf("Перевірка плану нумерації не підтверджує активність номера, власника або поточного оператора.")
        )
    }
}
