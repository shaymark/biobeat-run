package com.biobeat.run.domain

object AuthValidation {
    const val CORPORATE_DOMAIN = "bio-beat.com"
    const val OTP_LENGTH = 6
    const val RESEND_COOLDOWN_SEC = 30

    fun normalizeEmail(raw: String): String = raw.trim().lowercase()

    fun isCorporateEmail(raw: String): Boolean {
        val email = normalizeEmail(raw)
        if (email.isEmpty() || email.any { it.isWhitespace() }) return false
        val at = email.indexOf('@')
        if (at <= 0 || at != email.lastIndexOf('@') || at == email.lastIndex) return false
        val local = email.substring(0, at)
        val domain = email.substring(at + 1)
        if (domain != CORPORATE_DOMAIN) return false
        if (local.startsWith('.') || local.endsWith('.') || ".." in local) return false
        return local.all { it.isLetterOrDigit() || it in "._%+-" }
    }

    fun emailErrorHe(raw: String): String? = emailError(raw, hebrew = true)

    fun emailError(raw: String, hebrew: Boolean): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return if (hebrew) "נא להזין כתובת אימייל" else "Please enter an email address"
        }
        if (!isCorporateEmail(trimmed)) {
            return if (hebrew) {
                "הכניסה מותרת רק עם כתובת תקינה שמסתיימת ב-@bio-beat.com"
            } else {
                "Access is allowed only with a valid address ending in @bio-beat.com"
            }
        }
        return null
    }

    fun normalizeOtp(raw: String): String = raw.filter { it.isDigit() }.take(OTP_LENGTH)

    fun isOtpCode(raw: String): Boolean {
        val code = raw.trim()
        return code.length == OTP_LENGTH && code.all { it.isDigit() }
    }

    fun otpErrorHe(raw: String): String? = otpError(raw, hebrew = true)

    fun otpError(raw: String, hebrew: Boolean): String? =
        if (isOtpCode(raw)) {
            null
        } else if (hebrew) {
            "נא להזין קוד אימות בן 6 ספרות"
        } else {
            "Please enter the 6-digit verification code"
        }
}
