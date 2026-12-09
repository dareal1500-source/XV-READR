package com.example.xvcinematiq.domain

import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

data class RegistrationForm(
    val fullLegalName: String,
    val streetAddress: String,
    val dateOfBirth: String, // MM/DD/YYYY
    val email: String,
    val acceptedTermsAndPrivacy: Boolean,
    val allowDataSale: Boolean = false, // "Do not sell or share my info" is the default
)

sealed interface RegistrationResult {
    data class Valid(val birthDate: LocalDate, val age: Int) : RegistrationResult
    data class Invalid(val errors: Map<String, String>) : RegistrationResult
}

object CustomerRegistration {
    const val MINIMUM_AGE = 18
    const val ANALYTICS_VAULT = "xv-cinematiq-analytics-vault"
    private val DOB_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/dd/uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validate(form: RegistrationForm, today: LocalDate = LocalDate.now()): RegistrationResult {
        val errors = linkedMapOf<String, String>()
        if (form.fullLegalName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size < 2) {
            errors["name"] = "Enter your full legal name (first and last)."
        }
        if (form.streetAddress.trim().length < 5 || form.streetAddress.none(Char::isDigit)) {
            errors["address"] = "Enter your full street address."
        }
        if (!EMAIL.matches(form.email.trim())) errors["email"] = "Enter a valid email address."
        if (!form.acceptedTermsAndPrivacy) errors["consent"] = "You must accept the Terms and Privacy Policy."

        var birth: LocalDate? = null
        var age = 0
        try {
            birth = LocalDate.parse(form.dateOfBirth.trim(), DOB_FORMAT)
            age = Period.between(birth, today).years
            when {
                birth.isAfter(today) -> errors["dob"] = "Date of birth can't be in the future."
                age < MINIMUM_AGE -> errors["dob"] = "You must be $MINIMUM_AGE or older to use XV Cinematiq."
            }
        } catch (e: DateTimeParseException) {
            errors["dob"] = "Use MM/DD/YYYY."
        }
        return if (errors.isEmpty()) RegistrationResult.Valid(birth!!, age) else RegistrationResult.Invalid(errors)
    }

    /**
     * Fields that may go to the analytics vault. Address and exact birth date never leave the device record;
     * only age band and region are used, and nothing is shared for ads unless the customer allowed it.
     */
    fun analyticsPayload(form: RegistrationForm, age: Int, region: String): Map<String, String> = buildMap {
        put("age_band", ageBand(age))
        put("region", region)
        put("data_sale_allowed", form.allowDataSale.toString())
        if (form.allowDataSale) put("email", form.email.trim().lowercase())
    }

    fun ageBand(age: Int): String = when {
        age < 25 -> "18-24"
        age < 35 -> "25-34"
        age < 45 -> "35-44"
        age < 55 -> "45-54"
        else -> "55+"
    }
}
